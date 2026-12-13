package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(
    val mimeType: String,
    val chooserTitle: String
) {
    PDF("application/pdf", "Export PDF Report"),
    EXCEL("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Export Excel Workbook"),
    WORD("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Export Word Document"),
    PPT("application/vnd.openxmlformats-officedocument.presentationml.presentation", "Export PowerPoint Deck")
}

object ReportExporter {
    private val dateFormatter = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())

    suspend fun shareComparisonCard(context: Context, observation: ObservationEntity): Boolean {
        val uri = generateComparisonCardUri(context, observation) ?: return false
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "${observation.caseCode}: ${observation.title}"
            )
            putExtra(
                Intent.EXTRA_TEXT,
                buildSummaryText(observation)
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share Before & After Card")
        )
        return true
    }

    suspend fun shareObservation(
        context: Context,
        observation: ObservationEntity,
        format: ExportFormat
    ): Boolean = shareObservations(
        context = context,
        observations = listOf(observation),
        format = format,
        fileNamePrefix = "${observation.caseCode}_report",
        subject = "FixLog Observation Report - ${observation.caseCode}",
        text = buildSummaryText(observation)
    )

    suspend fun shareObservations(
        context: Context,
        observations: List<ObservationEntity>,
        format: ExportFormat,
        fileNamePrefix: String = "FixLog_Observations_${System.currentTimeMillis()}",
        subject: String = "FixLog Observations Report (${observations.size})",
        text: String = "Attached ${observations.size} field observation(s) from FixLog."
    ): Boolean {
        if (observations.isEmpty()) return false
        val uri = when (format) {
            ExportFormat.PDF -> generatePdfReportUri(context, observations, fileNamePrefix)
            ExportFormat.EXCEL -> OfficeExportBuilder.generateExcelUri(context, observations, fileNamePrefix)
            ExportFormat.WORD -> OfficeExportBuilder.generateWordUri(context, observations, fileNamePrefix)
            ExportFormat.PPT -> OfficeExportBuilder.generatePowerPointUri(context, observations, fileNamePrefix)
        } ?: return false

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, format.chooserTitle)
        )
        return true
    }

    private fun buildSummaryText(observation: ObservationEntity): String {
        val status = if (observation.isResolved) "Resolved" else "Open Issue"
        val loc = observation.location.ifBlank { "Not specified" }
        return buildString {
            appendLine("${observation.caseCode} • ${observation.title} [$status]")
            append("Location: $loc")
        }
    }

    private suspend fun generateComparisonCardUri(
        context: Context,
        observation: ObservationEntity
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1440
            val pad = 56f
            val headerHeight = 148f
            val photoCardWidth = (width - pad * 2f - 28f) / 2f
            val photoHeight = 520f

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141B29")
                textSize = 44f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 30f
            }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val contentWidth = (width - pad * 2f).toInt()
            val titleLayout = StaticLayout.Builder.obtain(
                observation.title.ifBlank { observation.caseCode },
                0,
                observation.title.ifBlank { observation.caseCode }.length,
                titlePaint,
                contentWidth
            ).build()

            val locationText = observation.location.ifBlank { "Location not specified" }
            val locationLayout = StaticLayout.Builder.obtain(
                locationText,
                0,
                locationText.length,
                bodyPaint,
                contentWidth
            ).build()

            val totalHeight = (
                headerHeight +
                    44f + photoHeight +
                    48f + titleLayout.height +
                    36f + 32f + locationLayout.height +
                    72f
                ).toInt().coerceAtLeast(980)

            val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F7F6F2"))

            // Header bar
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141B29")
            }
            canvas.drawRect(0f, 0f, width.toFloat(), headerHeight, headerPaint)

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 40f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("FixLog  •  ${observation.caseCode}", pad, 68f, brandPaint)

            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 25f
            }
            val priorityLabel = ObservationPriority.fromRaw(observation.priority).label
            canvas.drawText(
                "${observation.category}  •  $priorityLabel  •  ${dateFormatter.format(Date(observation.updatedAtMillis))}",
                pad,
                112f,
                datePaint
            )

            // Status pill in header
            val pillColor = if (observation.isResolved) Color.parseColor("#059669") else Color.parseColor("#D97706")
            val pillText = if (observation.isResolved) "RESOLVED" else "OPEN ISSUE"
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillColor }
            val pillRect = RectF(width - pad - 240f, 44f, width - pad, 104f)
            canvas.drawRoundRect(pillRect, 30f, 30f, pillPaint)
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(pillText, pillRect.centerX(), pillRect.centerY() + 9f, pillTextPaint)

            // Photos row
            val photoTop = headerHeight + 44f
            val beforeRect = RectF(pad, photoTop, pad + photoCardWidth, photoTop + photoHeight)
            val afterLeft = pad + photoCardWidth + 28f
            val afterRect = RectF(afterLeft, photoTop, afterLeft + photoCardWidth, photoTop + photoHeight)

            drawPhotoSlot(
                canvas = canvas,
                rect = beforeRect,
                photoPath = observation.beforePhotoPath,
                badgeText = "BEFORE",
                badgeColor = Color.parseColor("#D97706"),
                emptyText = "No Before Photo"
            )
            drawPhotoSlot(
                canvas = canvas,
                rect = afterRect,
                photoPath = observation.afterPhotoPath,
                badgeText = "AFTER",
                badgeColor = Color.parseColor("#059669"),
                emptyText = "Pending After Photo"
            )

            // Text sections
            var cursorY = photoTop + photoHeight + 48f
            canvas.save()
            canvas.translate(pad, cursorY)
            titleLayout.draw(canvas)
            canvas.restore()
            cursorY += titleLayout.height + 36f

            canvas.drawText("LOCATION", pad, cursorY, labelPaint)
            cursorY += 16f
            canvas.save()
            canvas.translate(pad, cursorY)
            locationLayout.draw(canvas)
            canvas.restore()

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "${observation.caseCode}_comparison.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    private suspend fun generatePdfReportUri(
        context: Context,
        observations: List<ObservationEntity>,
        fileNamePrefix: String
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val pageWidth = 595
            val pageHeight = 842
            val pad = 36f
            val pdfDoc = PdfDocument()

            observations.forEachIndexed { idx, observation ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = pdfDoc.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawColor(Color.WHITE)

                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#141B29")
                }
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerPaint)

                val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 18f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("FixLog Observation Report  •  ${observation.caseCode}", pad, 34f, headerTitle)

                val headerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    textSize = 11f
                }
                val statusStr = if (observation.isResolved) "Resolved" else "Open Issue"
                val priorityLabel = ObservationPriority.fromRaw(observation.priority).label
                canvas.drawText(
                    "${observation.category}  |  $priorityLabel  |  $statusStr  |  ${dateFormatter.format(Date(observation.updatedAtMillis))}",
                    pad,
                    56f,
                    headerSub
                )

                val photoTop = 98f
                val photoWidth = (pageWidth - pad * 2f - 16f) / 2f
                val photoHeight = 230f
                drawPhotoSlot(
                    canvas = canvas,
                    rect = RectF(pad, photoTop, pad + photoWidth, photoTop + photoHeight),
                    photoPath = observation.beforePhotoPath,
                    badgeText = "BEFORE",
                    badgeColor = Color.parseColor("#D97706"),
                    emptyText = "No Before Photo",
                    badgeTextSize = 11f
                )
                drawPhotoSlot(
                    canvas = canvas,
                    rect = RectF(pad + photoWidth + 16f, photoTop, pad + photoWidth * 2f + 16f, photoTop + photoHeight),
                    photoPath = observation.afterPhotoPath,
                    badgeText = "AFTER",
                    badgeColor = Color.parseColor("#059669"),
                    emptyText = "Pending After Photo",
                    badgeTextSize = 11f
                )

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#141B29")
                    textSize = 17f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#64748B")
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E293B")
                    textSize = 12f
                }
                val textWidth = (pageWidth - pad * 2f).toInt()

                var y = photoTop + photoHeight + 28f
                canvas.drawText("OBSERVATION", pad, y, sectionPaint)
                y += 8f
                val titleLayout = StaticLayout.Builder.obtain(
                    observation.title.ifBlank { observation.caseCode },
                    0,
                    observation.title.ifBlank { observation.caseCode }.length,
                    titlePaint,
                    textWidth
                ).build()
                canvas.save()
                canvas.translate(pad, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 20f

                canvas.drawText("LOCATION", pad, y, sectionPaint)
                y += 8f
                val locText = observation.location.ifBlank { "No location specified." }
                val locLayout = StaticLayout.Builder.obtain(
                    locText,
                    0,
                    locText.length,
                    bodyPaint,
                    textWidth
                ).build()
                canvas.save()
                canvas.translate(pad, y)
                locLayout.draw(canvas)
                canvas.restore()

                pdfDoc.finishPage(page)
            }

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "${fileNamePrefix}.pdf")
            FileOutputStream(outFile).use { out ->
                pdfDoc.writeTo(out)
            }
            pdfDoc.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    private fun drawPhotoSlot(
        canvas: Canvas,
        rect: RectF,
        photoPath: String?,
        badgeText: String,
        badgeColor: Int,
        emptyText: String,
        badgeTextSize: Float = 22f
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
        }
        val radius = if (badgeTextSize < 15f) 10f else 24f
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val bmp = photoPath?.takeIf { File(it).exists() }?.let { path ->
            BitmapFactory.decodeFile(path)
        }
        if (bmp != null) {
            val saveCount = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            // Center crop
            val srcRatio = bmp.width.toFloat() / bmp.height.toFloat()
            val dstRatio = rect.width() / rect.height()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (bmp.height * dstRatio).toInt()
                val left = (bmp.width - cropW) / 2
                Rect(left, 0, left + cropW, bmp.height)
            } else {
                val cropH = (bmp.width / dstRatio).toInt()
                val top = (bmp.height - cropH) / 2
                Rect(0, top, bmp.width, top + cropH)
            }
            canvas.drawBitmap(bmp, srcRect, rect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(saveCount)
            bmp.recycle()
        } else {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = badgeTextSize
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(emptyText, rect.centerX(), rect.centerY() + badgeTextSize / 3f, emptyPaint)
        }

        // Badge pill top-left
        val pad = if (badgeTextSize < 15f) 8f else 18f
        val bWidth = if (badgeTextSize < 15f) 58f else 132f
        val bHeight = if (badgeTextSize < 15f) 20f else 44f
        val badgeRect = RectF(rect.left + pad, rect.top + pad, rect.left + pad + bWidth, rect.top + pad + bHeight)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeColor }
        canvas.drawRoundRect(badgeRect, bHeight / 2f, bHeight / 2f, badgePaint)
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = badgeTextSize * 0.85f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            badgeText,
            badgeRect.centerX(),
            badgeRect.centerY() + badgeTextSize * 0.28f,
            badgeTextPaint
        )
    }
}
