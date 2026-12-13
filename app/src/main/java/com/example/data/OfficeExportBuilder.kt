package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object OfficeExportBuilder {
    private val dateFormatter = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())

    private data class PreparedImage(
        val bytes: ByteArray,
        val widthPx: Int,
        val heightPx: Int
    )

    suspend fun generateExcelUri(
        context: Context,
        observations: List<ObservationEntity>,
        fileNamePrefix: String
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "${fileNamePrefix}.xlsx")

            val mediaEntries = mutableListOf<Triple<String, PreparedImage, Pair<Int, Int>>>()
            // Triple(mediaPathInsideXl, PreparedImage, Pair(rowIndex1Based, colIndex0Based))
            observations.forEachIndexed { index, obs ->
                val row1Based = index + 2 // Row 1 is header
                prepareImage(obs.beforePhotoPath)?.let { img ->
                    val name = "media/before_${obs.id}_$index.jpg"
                    mediaEntries.add(Triple(name, img, row1Based to 7))
                }
                prepareImage(obs.afterPhotoPath)?.let { img ->
                    val name = "media/after_${obs.id}_$index.jpg"
                    mediaEntries.add(Triple(name, img, row1Based to 8))
                }
            }

            ZipOutputStream(FileOutputStream(outFile)).use { zip ->
                val hasDrawings = mediaEntries.isNotEmpty()

                val contentTypes = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                    append("""<Default Extension="xml" ContentType="application/xml"/>""")
                    append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
                    append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                    append("""<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
                    append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
                    if (hasDrawings) {
                        append("""<Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>""")
                    }
                    append("""</Types>""")
                }
                zip.writeTextEntry("[Content_Types].xml", contentTypes)

                zip.writeTextEntry(
                    "_rels/.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    |</Relationships>""".trimMargin()
                )

                zip.writeTextEntry(
                    "xl/workbook.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                    |<sheets><sheet name="Observations" sheetId="1" r:id="rId1"/></sheets>
                    |</workbook>""".trimMargin()
                )

                zip.writeTextEntry(
                    "xl/_rels/workbook.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                    |<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                    |</Relationships>""".trimMargin()
                )

                zip.writeTextEntry(
                    "xl/styles.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                    |<fonts count="2">
                    |<font><sz val="11"/><name val="Calibri"/></font>
                    |<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                    |</fonts>
                    |<fills count="3">
                    |<fill><patternFill patternType="none"/></fill>
                    |<fill><patternFill patternType="gray125"/></fill>
                    |<fill><patternFill patternType="solid"><fgColor rgb="FF141B29"/></patternFill></fill>
                    |</fills>
                    |<borders count="2">
                    |<border><left/><right/><top/><bottom/><diagonal/></border>
                    |<border><left style="thin"><color rgb="FFD5D2C8"/></left><right style="thin"><color rgb="FFD5D2C8"/></right><top style="thin"><color rgb="FFD5D2C8"/></top><bottom style="thin"><color rgb="FFD5D2C8"/></bottom><diagonal/></border>
                    |</borders>
                    |<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                    |<cellXfs count="3">
                    |<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                    |<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"><alignment vertical="center" horizontal="center"/></xf>
                    |<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
                    |</cellXfs>
                    |</styleSheet>""".trimMargin()
                )

                val sheetXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
                    append("""<cols>""")
                    append("""<col min="1" max="1" width="14" customWidth="1"/>""")
                    append("""<col min="2" max="2" width="32" customWidth="1"/>""")
                    append("""<col min="3" max="3" width="10" customWidth="1"/>""")
                    append("""<col min="4" max="4" width="14" customWidth="1"/>""")
                    append("""<col min="5" max="5" width="14" customWidth="1"/>""")
                    append("""<col min="6" max="6" width="26" customWidth="1"/>""")
                    append("""<col min="7" max="7" width="22" customWidth="1"/>""")
                    append("""<col min="8" max="8" width="28" customWidth="1"/>""")
                    append("""<col min="9" max="9" width="28" customWidth="1"/>""")
                    append("""</cols>""")
                    append("""<sheetData>""")

                    val headers = listOf(
                        "Case Code",
                        "Observation",
                        "Priority",
                        "Category",
                        "Status",
                        "Location",
                        "Updated",
                        "Before Photo",
                        "After Photo"
                    )
                    append("""<row r="1" ht="26" customHeight="1">""")
                    headers.forEachIndexed { colIdx, title ->
                        val ref = "${colLetter(colIdx)}1"
                        append("""<c r="$ref" s="1" t="inlineStr"><is><t>${escapeXml(title)}</t></is></c>""")
                    }
                    append("""</row>""")

                    observations.forEachIndexed { idx, obs ->
                        val rowNum = idx + 2
                        val hasPhotosInRow = !obs.beforePhotoPath.isNullOrBlank() || !obs.afterPhotoPath.isNullOrBlank()
                        val rowHeight = if (hasPhotosInRow) "140" else "28"
                        append("""<row r="$rowNum" ht="$rowHeight" customHeight="1">""")

                        val priority = ObservationPriority.fromRaw(obs.priority).label
                        val status = if (obs.isResolved) "Resolved" else "Open Issue"
                        val beforeText = if (obs.beforePhotoPath != null && File(obs.beforePhotoPath).exists()) "" else "No photo"
                        val afterText = if (obs.afterPhotoPath != null && File(obs.afterPhotoPath).exists()) "" else "Pending"

                        val values = listOf(
                            obs.caseCode,
                            obs.title.ifBlank { obs.caseCode },
                            priority,
                            obs.category,
                            status,
                            obs.location.ifBlank { "Not specified" },
                            dateFormatter.format(Date(obs.updatedAtMillis)),
                            beforeText,
                            afterText
                        )

                        values.forEachIndexed { colIdx, value ->
                            val ref = "${colLetter(colIdx)}$rowNum"
                            append("""<c r="$ref" s="2" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>""")
                        }
                        append("""</row>""")
                    }

                    append("""</sheetData>""")
                    if (hasDrawings) {
                        append("""<drawing r:id="rId1"/>""")
                    }
                    append("""</worksheet>""")
                }
                zip.writeTextEntry("xl/worksheets/sheet1.xml", sheetXml)

                if (hasDrawings) {
                    zip.writeTextEntry(
                        "xl/worksheets/_rels/sheet1.xml.rels",
                        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                        |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                        |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>
                        |</Relationships>""".trimMargin()
                    )

                    val drawingRels = buildString {
                        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                        mediaEntries.forEachIndexed { i, (mediaPath, _, _) ->
                            append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../$mediaPath"/>""")
                        }
                        append("""</Relationships>""")
                    }
                    zip.writeTextEntry("xl/drawings/_rels/drawing1.xml.rels", drawingRels)

                    val drawingXml = buildString {
                        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                        append("""<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
                        mediaEntries.forEachIndexed { i, (mediaPath, _, cell) ->
                            val (row1Based, col0Based) = cell
                            val row0Based = row1Based - 1
                            val rId = "rId${i + 1}"
                            val picName = escapeXml(mediaPath.substringAfterLast('/'))
                            append(
                                """<xdr:twoCellAnchor editAs="oneCell">
                                |<xdr:from><xdr:col>$col0Based</xdr:col><xdr:colOff>45720</xdr:colOff><xdr:row>$row0Based</xdr:row><xdr:rowOff>45720</xdr:rowOff></xdr:from>
                                |<xdr:to><xdr:col>${col0Based + 1}</xdr:col><xdr:colOff>-45720</xdr:colOff><xdr:row>${row0Based + 1}</xdr:row><xdr:rowOff>-45720</xdr:rowOff></xdr:to>
                                |<xdr:pic>
                                |<xdr:nvPicPr><xdr:cNvPr id="${i + 2}" name="$picName"/><xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr></xdr:nvPicPr>
                                |<xdr:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill>
                                |<xdr:spPr><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr>
                                |</xdr:pic>
                                |<xdr:clientData/>
                                |</xdr:twoCellAnchor>""".trimMargin()
                            )
                        }
                        append("""</xdr:wsDr>""")
                    }
                    zip.writeTextEntry("xl/drawings/drawing1.xml", drawingXml)

                    mediaEntries.forEach { (mediaPath, img, _) ->
                        zip.writeBytesEntry("xl/$mediaPath", img.bytes)
                    }
                }
            }

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    suspend fun generateWordUri(
        context: Context,
        observations: List<ObservationEntity>,
        fileNamePrefix: String
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "${fileNamePrefix}.docx")

            val rels = mutableListOf<Pair<String, String>>() // rId to media/xxx.jpg
            val mediaFiles = mutableListOf<Pair<String, PreparedImage>>()
            val docImageIds = mutableMapOf<Pair<Int, String>, Pair<String, PreparedImage>>()

            observations.forEachIndexed { idx, obs ->
                prepareImage(obs.beforePhotoPath)?.let { img ->
                    val rId = "rId${rels.size + 1}"
                    val name = "media/before_${obs.id}_$idx.jpg"
                    rels.add(rId to name)
                    mediaFiles.add("word/$name" to img)
                    docImageIds[idx to "before"] = rId to img
                }
                prepareImage(obs.afterPhotoPath)?.let { img ->
                    val rId = "rId${rels.size + 1}"
                    val name = "media/after_${obs.id}_$idx.jpg"
                    rels.add(rId to name)
                    mediaFiles.add("word/$name" to img)
                    docImageIds[idx to "after"] = rId to img
                }
            }

            ZipOutputStream(FileOutputStream(outFile)).use { zip ->
                zip.writeTextEntry(
                    "[Content_Types].xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                    |<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                    |<Default Extension="xml" ContentType="application/xml"/>
                    |<Default Extension="jpg" ContentType="image/jpeg"/>
                    |<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                    |</Types>""".trimMargin()
                )

                zip.writeTextEntry(
                    "_rels/.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
                    |</Relationships>""".trimMargin()
                )

                val docRelsXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    rels.forEach { (rId, target) ->
                        append("""<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="$target"/>""")
                    }
                    append("""</Relationships>""")
                }
                zip.writeTextEntry("word/_rels/document.xml.rels", docRelsXml)

                var docPrCounter = 1
                val documentXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
                    append("""<w:body>""")

                    observations.forEachIndexed { idx, obs ->
                        if (idx > 0) {
                            append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                        }
                        val priority = ObservationPriority.fromRaw(obs.priority).label
                        val status = if (obs.isResolved) "Resolved" else "Open Issue"
                        val title = obs.title.ifBlank { obs.caseCode }
                        val loc = obs.location.ifBlank { "No location specified." }
                        val updated = dateFormatter.format(Date(obs.updatedAtMillis))

                        // Header banner paragraph
                        append(
                            """<w:p>
                            |<w:pPr><w:shd w:val="clear" w:color="auto" w:fill="141B29"/><w:spacing w:before="120" w:after="120"/></w:pPr>
                            |<w:r><w:rPr><w:b/><w:color w:val="FFFFFF"/><w:sz w:val="32"/></w:rPr><w:t xml:space="preserve">  FixLog Report  •  ${escapeXml(obs.caseCode)}</w:t></w:r>
                            |</w:p>""".trimMargin()
                        )

                        // Metadata summary
                        append(wordLabelValueParagraph("Observation", title, titleSizeHalfPts = 28))
                        append(wordLabelValueParagraph("Status", "$status  |  Priority: $priority  |  Category: ${obs.category}"))
                        append(wordLabelValueParagraph("Location", loc))
                        append(wordLabelValueParagraph("Updated", updated))

                        // Before & After 2-column photo table
                        val beforeImg = docImageIds[idx to "before"]
                        val afterImg = docImageIds[idx to "after"]

                        append("""<w:tbl><w:tblPr><w:tblW w:w="9360" w:type="dxa"/><w:tblBorders><w:top w:val="single" w:sz="6" w:color="D5D2C8"/><w:bottom w:val="single" w:sz="6" w:color="D5D2C8"/><w:left w:val="single" w:sz="6" w:color="D5D2C8"/><w:right w:val="single" w:sz="6" w:color="D5D2C8"/><w:insideH w:val="single" w:sz="6" w:color="D5D2C8"/><w:insideV w:val="single" w:sz="6" w:color="D5D2C8"/></w:tblBorders></w:tblPr>""")
                        append("""<w:tblGrid><w:gridCol w:w="4680"/><w:gridCol w:w="4680"/></w:tblGrid>""")

                        // Table header row
                        append("""<w:tr>""")
                        append("""<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="D97706"/></w:tcPr><w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val="FFFFFF"/><w:sz w:val="22"/></w:rPr><w:t>BEFORE (Issue)</w:t></w:r></w:p></w:tc>""")
                        append("""<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="059669"/></w:tcPr><w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val="FFFFFF"/><w:sz w:val="22"/></w:rPr><w:t>AFTER (Correction)</w:t></w:r></w:p></w:tc>""")
                        append("""</w:tr>""")

                        // Table image row
                        append("""<w:tr>""")
                        append("""<w:tc><w:p><w:pPr><w:jc w:val="center"/></w:pPr>""")
                        if (beforeImg != null) {
                            append(wordDrawingRun(beforeImg.first, beforeImg.second, docPrCounter++))
                        } else {
                            append("""<w:r><w:rPr><w:color w:val="64748B"/><w:sz w:val="20"/></w:rPr><w:t>No Before Photo</w:t></w:r>""")
                        }
                        append("""</w:p></w:tc>""")

                        append("""<w:tc><w:p><w:pPr><w:jc w:val="center"/></w:pPr>""")
                        if (afterImg != null) {
                            append(wordDrawingRun(afterImg.first, afterImg.second, docPrCounter++))
                        } else {
                            append("""<w:r><w:rPr><w:color w:val="64748B"/><w:sz w:val="20"/></w:rPr><w:t>Pending After Photo</w:t></w:r>""")
                        }
                        append("""</w:p></w:tc>""")
                        append("""</w:tr>""")
                        append("""</w:tbl>""")
                    }

                    append("""<w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/></w:sectPr>""")
                    append("""</w:body></w:document>""")
                }
                zip.writeTextEntry("word/document.xml", documentXml)

                mediaFiles.forEach { (path, img) ->
                    zip.writeBytesEntry(path, img.bytes)
                }
            }

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    suspend fun generatePowerPointUri(
        context: Context,
        observations: List<ObservationEntity>,
        fileNamePrefix: String
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "${fileNamePrefix}.pptx")

            val slideCount = observations.size.coerceAtLeast(1)
            val mediaFiles = mutableListOf<Pair<String, PreparedImage>>()
            val slideImages = mutableMapOf<Int, Pair<Pair<String, PreparedImage>?, Pair<String, PreparedImage>?>>()

            observations.forEachIndexed { idx, obs ->
                val slideNum = idx + 1
                val beforePair = prepareImage(obs.beforePhotoPath)?.let { img ->
                    val fileName = "before_${obs.id}_$slideNum.jpg"
                    mediaFiles.add("ppt/media/$fileName" to img)
                    fileName to img
                }
                val afterPair = prepareImage(obs.afterPhotoPath)?.let { img ->
                    val fileName = "after_${obs.id}_$slideNum.jpg"
                    mediaFiles.add("ppt/media/$fileName" to img)
                    fileName to img
                }
                slideImages[slideNum] = beforePair to afterPair
            }

            ZipOutputStream(FileOutputStream(outFile)).use { zip ->
                val contentTypes = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                    append("""<Default Extension="xml" ContentType="application/xml"/>""")
                    append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
                    append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
                    append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
                    append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
                    append("""<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""")
                    for (s in 1..slideCount) {
                        append("""<Override PartName="/ppt/slides/slide$s.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
                    }
                    append("""</Types>""")
                }
                zip.writeTextEntry("[Content_Types].xml", contentTypes)

                zip.writeTextEntry(
                    "_rels/.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
                    |</Relationships>""".trimMargin()
                )

                val presRels = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
                    for (s in 1..slideCount) {
                        append("""<Relationship Id="rId${s + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$s.xml"/>""")
                    }
                    append("""</Relationships>""")
                }
                zip.writeTextEntry("ppt/_rels/presentation.xml.rels", presRels)

                val presXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
                    append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>""")
                    append("""<p:sldIdLst>""")
                    for (s in 1..slideCount) {
                        append("""<p:sldId id="${255 + s}" r:id="rId${s + 1}"/>""")
                    }
                    append("""</p:sldIdLst>""")
                    append("""<p:sldSz cx="12192000" cy="6858000"/>""")
                    append("""<p:notesSz cx="6858000" cy="9144000"/>""")
                    append("""</p:presentation>""")
                }
                zip.writeTextEntry("ppt/presentation.xml", presXml)

                zip.writeTextEntry(
                    "ppt/slideMasters/_rels/slideMaster1.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
                    |<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
                    |</Relationships>""".trimMargin()
                )

                zip.writeTextEntry(
                    "ppt/slideMasters/slideMaster1.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                    |<p:cSld><p:bg><p:bgRef idx="1001"><a:schemeClr val="bg1"/></p:bgRef></p:bg><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>
                    |<p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
                    |<p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
                    |</p:sldMaster>""".trimMargin()
                )

                zip.writeTextEntry(
                    "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
                    |</Relationships>""".trimMargin()
                )

                zip.writeTextEntry(
                    "ppt/slideLayouts/slideLayout1.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1">
                    |<p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>
                    |<p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
                    |</p:sldLayout>""".trimMargin()
                )

                zip.writeTextEntry(
                    "ppt/theme/theme1.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    |<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="FixLogTheme">
                    |<a:themeElements>
                    |<a:clrScheme name="FixLog">
                    |<a:dk1><a:srgbClr val="141B29"/></a:dk1><a:lt1><a:srgbClr val="F7F6F2"/></a:lt1>
                    |<a:dk2><a:srgbClr val="334155"/></a:dk2><a:lt2><a:srgbClr val="FFFFFF"/></a:lt2>
                    |<a:accent1><a:srgbClr val="1D4ED8"/></a:accent1><a:accent2><a:srgbClr val="D97706"/></a:accent2>
                    |<a:accent3><a:srgbClr val="059669"/></a:accent3><a:accent4><a:srgbClr val="DC2626"/></a:accent4>
                    |<a:accent5><a:srgbClr val="4B5565"/></a:accent5><a:accent6><a:srgbClr val="60A5FA"/></a:accent6>
                    |<a:hlink><a:srgbClr val="1D4ED8"/></a:hlink><a:folHlink><a:srgbClr val="1E3A8A"/></a:folHlink>
                    |</a:clrScheme>
                    |<a:fontScheme name="FixLogFonts"><a:majorFont><a:latin typeface="Calibri"/></a:majorFont><a:minorFont><a:latin typeface="Calibri"/></a:minorFont></a:fontScheme>
                    |<a:fmtScheme name="FixLogFmt"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
                    |</a:themeElements>
                    |</a:theme>""".trimMargin()
                )

                observations.forEachIndexed { idx, obs ->
                    val slideNum = idx + 1
                    val (beforePair, afterPair) = slideImages[slideNum] ?: (null to null)

                    val slideRels = buildString {
                        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                        append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>""")
                        var nextId = 2
                        var beforeRId: String? = null
                        var afterRId: String? = null
                        if (beforePair != null) {
                            beforeRId = "rId${nextId++}"
                            append("""<Relationship Id="$beforeRId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/${beforePair.first}"/>""")
                        }
                        if (afterPair != null) {
                            afterRId = "rId${nextId++}"
                            append("""<Relationship Id="$afterRId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/${afterPair.first}"/>""")
                        }
                        append("""</Relationships>""")
                    }
                    zip.writeTextEntry("ppt/slides/_rels/slide$slideNum.xml.rels", slideRels)

                    var nextRId = 2
                    val beforeRId = if (beforePair != null) "rId${nextRId++}" else null
                    val afterRId = if (afterPair != null) "rId${nextRId++}" else null

                    val priority = ObservationPriority.fromRaw(obs.priority).label
                    val status = if (obs.isResolved) "RESOLVED" else "OPEN ISSUE"
                    val statusFill = if (obs.isResolved) "059669" else "D97706"
                    val title = obs.title.ifBlank { obs.caseCode }
                    val loc = obs.location.ifBlank { "Location not specified" }
                    val metaLine = "${obs.caseCode}  •  ${obs.category}  •  $priority  •  ${dateFormatter.format(Date(obs.updatedAtMillis))}"

                    var spId = 2
                    val slideXml = buildString {
                        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                        append("""<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
                        append("""<p:cSld><p:bg><p:bgPr><a:solidFill><a:srgbClr val="F7F6F2"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>""")
                        append("""<p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>""")

                        // Header bar (0,0 -> 12192000 x 1143000)
                        append(pptRectShape(spId++, "HeaderBg", 0L, 0L, 12192000L, 1143000L, "141B29", null))
                        append(pptTextBox(spId++, "Title", 457200L, 150000L, 9000000L, 500000L, title, 2400, true, "FFFFFF"))
                        append(pptTextBox(spId++, "Meta", 457200L, 640000L, 9000000L, 360000L, metaLine, 1200, false, "CBD5E1"))
                        append(pptRectShape(spId++, "StatusPill", 9800000L, 340000L, 1930000L, 460000L, statusFill, status, textSize = 1300, bold = true, textColor = "FFFFFF"))

                        // Location bar
                        append(pptRectShape(spId++, "LocBox", 457200L, 1340000L, 11277600L, 520000L, "FFFFFF", "Location: $loc", textSize = 1400, bold = false, textColor = "141B29", borderHex = "D5D2C8"))

                        // Before & After badges
                        append(pptRectShape(spId++, "BeforeBadge", 457200L, 2060000L, 5400000L, 420000L, "D97706", "BEFORE  •  Issue Identified", textSize = 1300, bold = true, textColor = "FFFFFF"))
                        append(pptRectShape(spId++, "AfterBadge", 6334800L, 2060000L, 5400000L, 420000L, "059669", "AFTER  •  Correction Applied", textSize = 1300, bold = true, textColor = "FFFFFF"))

                        // Before image or placeholder (box: x=457200, y=2520000, w=5400000, h=3950000)
                        if (beforeRId != null && beforePair != null) {
                            append(pptFittedPicture(spId++, "BeforePhoto", beforeRId, 457200L, 2520000L, 5400000L, 3950000L, beforePair.second))
                        } else {
                            append(pptRectShape(spId++, "BeforeEmpty", 457200L, 2520000L, 5400000L, 3950000L, "ECEAE2", "No Before Photo", textSize = 1500, bold = false, textColor = "64748B", borderHex = "D5D2C8"))
                        }

                        // After image or placeholder (box: x=6334800, y=2520000, w=5400000, h=3950000)
                        if (afterRId != null && afterPair != null) {
                            append(pptFittedPicture(spId++, "AfterPhoto", afterRId, 6334800L, 2520000L, 5400000L, 3950000L, afterPair.second))
                        } else {
                            append(pptRectShape(spId++, "AfterEmpty", 6334800L, 2520000L, 5400000L, 3950000L, "ECEAE2", "Pending After Photo", textSize = 1500, bold = false, textColor = "64748B", borderHex = "D5D2C8"))
                        }

                        append("""</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>""")
                    }
                    zip.writeTextEntry("ppt/slides/slide$slideNum.xml", slideXml)
                }

                mediaFiles.forEach { (path, img) ->
                    zip.writeBytesEntry(path, img.bytes)
                }
            }

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    private fun prepareImage(path: String?): PreparedImage? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val maxDim = 960
        var sample = 1
        while ((boundsOpts.outWidth / sample) > maxDim * 2 || (boundsOpts.outHeight / sample) > maxDim * 2) {
            sample *= 2
        }
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null

        val largest = max(bmp.width, bmp.height)
        val finalBmp = if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).roundToInt().coerceAtLeast(1),
                (bmp.height * scale).roundToInt().coerceAtLeast(1),
                true
            ).also {
                if (it != bmp) bmp.recycle()
            }
        } else {
            bmp
        }

        val baos = ByteArrayOutputStream()
        finalBmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        val w = finalBmp.width
        val h = finalBmp.height
        finalBmp.recycle()
        return PreparedImage(baos.toByteArray(), w, h)
    }

    private fun wordLabelValueParagraph(
        label: String,
        value: String,
        titleSizeHalfPts: Int = 22
    ): String {
        return """<w:p><w:pPr><w:spacing w:before="80" w:after="80"/></w:pPr>
            |<w:r><w:rPr><w:b/><w:color w:val="4B5565"/><w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">${escapeXml(label.uppercase())}:  </w:t></w:r>
            |<w:r><w:rPr><w:color w:val="141B29"/><w:sz w:val="$titleSizeHalfPts"/></w:rPr><w:t>${escapeXml(value)}</w:t></w:r>
            |</w:p>""".trimMargin()
    }

    private fun wordDrawingRun(rId: String, img: PreparedImage, id: Int): String {
        val targetW = 2651760L // ~2.9 inches
        val targetH = ((targetW.toDouble() * img.heightPx) / img.widthPx).roundToInt().toLong().coerceAtLeast(914400L)
        return """<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0">
            |<wp:extent cx="$targetW" cy="$targetH"/>
            |<wp:docPr id="$id" name="Photo$id"/>
            |<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
            |<pic:pic><pic:nvPicPr><pic:cNvPr id="$id" name="Photo$id"/><pic:cNvPicPr/></pic:nvPicPr>
            |<pic:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>
            |<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$targetW" cy="$targetH"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>
            |</pic:pic></a:graphicData></a:graphic>
            |</wp:inline></w:drawing></w:r>""".trimMargin()
    }

    private fun pptRectShape(
        id: Int,
        name: String,
        x: Long,
        y: Long,
        cx: Long,
        cy: Long,
        fillHex: String,
        text: String?,
        textSize: Int = 1400,
        bold: Boolean = false,
        textColor: String = "FFFFFF",
        borderHex: String? = null
    ): String {
        val lnXml = if (borderHex != null) {
            """<a:ln w="12700"><a:solidFill><a:srgbClr val="$borderHex"/></a:solidFill></a:ln>"""
        } else {
            """<a:ln><a:noFill/></a:ln>"""
        }
        val txBody = if (text != null) {
            val bAttr = if (bold) """ b="1"""" else ""
            """<p:txBody><a:bodyPr anchor="ctr" lIns="137160" rIns="137160"/><a:lstStyle/><a:p><a:pPr algn="ctr"/><a:r><a:rPr lang="en-US" sz="$textSize"$bAttr><a:solidFill><a:srgbClr val="$textColor"/></a:solidFill></a:rPr><a:t>${escapeXml(text)}</a:t></a:r></a:p></p:txBody>"""
        } else {
            ""
        }
        return """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="$name"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
            |<p:spPr><a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:solidFill><a:srgbClr val="$fillHex"/></a:solidFill>$lnXml</p:spPr>
            |$txBody</p:sp>""".trimMargin()
    }

    private fun pptTextBox(
        id: Int,
        name: String,
        x: Long,
        y: Long,
        cx: Long,
        cy: Long,
        text: String,
        textSize: Int,
        bold: Boolean,
        textColor: String
    ): String {
        val bAttr = if (bold) """ b="1"""" else ""
        return """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="$name"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
            |<p:spPr><a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:noFill/></p:spPr>
            |<p:txBody><a:bodyPr wrap="square"/><a:lstStyle/><a:p><a:r><a:rPr lang="en-US" sz="$textSize"$bAttr><a:solidFill><a:srgbClr val="$textColor"/></a:solidFill></a:rPr><a:t>${escapeXml(text)}</a:t></a:r></a:p></p:txBody>
            |</p:sp>""".trimMargin()
    }

    private fun pptFittedPicture(
        id: Int,
        name: String,
        rId: String,
        boxX: Long,
        boxY: Long,
        boxW: Long,
        boxH: Long,
        img: PreparedImage
    ): String {
        val boxRatio = boxW.toDouble() / boxH.toDouble()
        val imgRatio = img.widthPx.toDouble() / img.heightPx.toDouble()
        val (fitW, fitH) = if (imgRatio > boxRatio) {
            boxW to (boxW.toDouble() / imgRatio).roundToInt().toLong()
        } else {
            (boxH.toDouble() * imgRatio).roundToInt().toLong() to boxH
        }
        val fitX = boxX + (boxW - fitW) / 2L
        val fitY = boxY + (boxH - fitH) / 2L
        return """<p:pic><p:nvPicPr><p:cNvPr id="$id" name="$name"/><p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>
            |<p:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
            |<p:spPr><a:xfrm><a:off x="$fitX" y="$fitY"/><a:ext cx="$fitW" cy="$fitH"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
            |</p:pic>""".trimMargin()
    }

    private fun colLetter(index0: Int): String = ('A' + index0).toString()

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun ZipOutputStream.writeTextEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun ZipOutputStream.writeBytesEntry(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }
}
