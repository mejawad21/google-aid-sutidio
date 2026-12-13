package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object PhotoStorageManager {
    private const val MAX_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 88

    fun createCameraCaptureTarget(context: Context, slot: String): Pair<Uri, File> {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val tempFile = File(cameraDir, "capture_${slot}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    suspend fun persistFromUri(context: Context, sourceUri: Uri, slot: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeScaledBitmap(context, sourceUri) ?: return@withContext null
                saveBitmapToObservationsDir(context, bitmap, slot)
            }.getOrNull()
        }

    suspend fun persistFromCameraFile(context: Context, tempFile: File, slot: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!tempFile.exists() || tempFile.length() == 0L) return@withContext null
                val uri = Uri.fromFile(tempFile)
                val bitmap = decodeScaledBitmap(context, uri) ?: return@withContext null
                val savedPath = saveBitmapToObservationsDir(context, bitmap, slot)
                tempFile.delete()
                savedPath
            }.getOrNull()
        }

    fun deletePhotoFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    private fun saveBitmapToObservationsDir(context: Context, bitmap: Bitmap, slot: String): String {
        val obsDir = File(context.filesDir, "observations").apply { mkdirs() }
        val fileName = "${slot}_${UUID.randomUUID().toString().take(8)}.jpg"
        val destFile = File(obsDir, fileName)
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
        return destFile.absolutePath
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val largest = max(width, height)
                if (largest > MAX_DIMENSION_PX) {
                    val scale = MAX_DIMENSION_PX.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        }
        val origWidth = boundsOpts.outWidth
        val origHeight = boundsOpts.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        var sampleSize = 1
        while ((origWidth / sampleSize) > MAX_DIMENSION_PX * 2 ||
            (origHeight / sampleSize) > MAX_DIMENSION_PX * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotated = applyExifRotation(rawBitmap, orientation)
        val largest = max(rotated.width, rotated.height)
        if (largest <= MAX_DIMENSION_PX) return rotated

        val scale = MAX_DIMENSION_PX.toFloat() / largest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * scale).roundToInt().coerceAtLeast(1),
            (rotated.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        if (scaled != rotated) {
            rotated.recycle()
        }
        return scaled
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed != bitmap) {
            bitmap.recycle()
        }
        return transformed
    }
}
