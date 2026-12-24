package com.example.data.io

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class PhotoExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPG", ".jpg", "image/jpeg"),
    PNG("PNG", ".png", "image/png"),
    WEBP("WebP", ".webp", "image/webp")
}

enum class PhotoExportResolution(val labelId: String, val labelEn: String, val maxLongEdgePx: Int) {
    ORIGINAL("Asli", "Original", 4096),
    HD_1080P("1080p", "1080p", 1920),
    UHD_4K("4K", "4K", 3840);

    fun label(isIndonesian: Boolean): String = if (isIndonesian) labelId else labelEn
}

data class PhotoExportOptions(
    val format: PhotoExportFormat = PhotoExportFormat.JPEG,
    val quality: Int = 92,
    val resolution: PhotoExportResolution = PhotoExportResolution.ORIGINAL,
    val includeWatermark: Boolean = false
)

/**
 * OOM-safe image decoding (bounds check + inSampleSize + EXIF rotation) and multi-format
 * JPG / PNG / WebP export to MediaStore Pictures/LutStudio/ or Android Share Sheet.
 */
object PhotoExportManager {

    suspend fun decodeSafeBitmap(
        context: Context,
        uri: Uri,
        maxLongEdge: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val safeCap = maxLongEdge.coerceIn(256, 4096)
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > safeCap * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@runCatching null

            // Respect EXIF orientation without loading extra full copy unless rotated
            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val rotated = applyExifOrientation(raw, orientation)
            if (rotated !== raw) raw.recycle()

            val longEdge = maxOf(rotated.width, rotated.height)
            if (longEdge <= safeCap) {
                rotated
            } else {
                val scale = safeCap.toFloat() / longEdge.toFloat()
                val nw = (rotated.width * scale).toInt().coerceAtLeast(1)
                val nh = (rotated.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rotated, nw, nh, true).also {
                    if (it !== rotated) rotated.recycle()
                }
            }
        }.getOrNull()
    }

    suspend fun saveExportToGallery(
        context: Context,
        baseName: String,
        bitmap: Bitmap,
        options: PhotoExportOptions
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = SafeFileManager.sanitizeFileName(baseName, options.format.extension)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, options.format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LutStudio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal menyimpan foto ke Galeri.")

            resolver.openOutputStream(uri)?.use { out ->
                compressBitmap(bitmap, options.format, options.quality, out)
            } ?: throw IllegalStateException("Gagal membuka file hasil ekspor.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    suspend fun shareExportViaSheet(
        context: Context,
        baseName: String,
        bitmap: Bitmap,
        options: PhotoExportOptions,
        chooserTitle: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = SafeFileManager.sanitizeFileName(baseName, options.format.extension)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, fileName)
            file.outputStream().use { out ->
                compressBitmap(bitmap, options.format, options.quality, out)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = options.format.mimeType
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            Unit
        }
    }

    private fun compressBitmap(
        bitmap: Bitmap,
        format: PhotoExportFormat,
        quality: Int,
        out: java.io.OutputStream
    ) {
        val q = quality.coerceIn(50, 100)
        val compressFormat = when (format) {
            PhotoExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            PhotoExportFormat.PNG -> Bitmap.CompressFormat.PNG
            PhotoExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        bitmap.compress(compressFormat, q, out)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }
}
