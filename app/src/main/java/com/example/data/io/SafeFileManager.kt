package com.example.data.io

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExtractedLutEntry(
    val fileName: String,
    val bytes: ByteArray
)

/**
 * Handles secure LUT file downloads (MediaStore Download/LutStudio/), SAF exports,
 * FileProvider Share Sheet for SmoothCam, safe ZIP extraction (anti Zip Slip), and SHA-256 verification.
 */
object SafeFileManager {
    private const val MAX_SINGLE_ENTRY_BYTES = 20L * 1024L * 1024L
    private const val MAX_TOTAL_ZIP_BYTES = 60L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 64

    fun sanitizeFileName(raw: String, extension: String): String {
        val cleaned = raw
            .lowercase()
            .replace(Regex("[^a-z0-9_\\-]+"), "_")
            .trim('_')
            .take(54)
            .ifBlank { "lutstudio_lut" }
        val ext = if (extension.startsWith(".")) extension else ".$extension"
        return if (cleaned.endsWith(ext, ignoreCase = true)) cleaned else "$cleaned$ext"
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Safely extracts .cube and .png entries from a ZIP input stream while preventing
     * path traversal (Zip Slip) and zip-bomb resource exhaustion.
     */
    suspend fun safeExtractLutZip(inputStream: InputStream): Result<List<ExtractedLutEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val results = mutableListOf<ExtractedLutEntry>()
                var totalBytes = 0L
                var entryCount = 0
                val buffer = ByteArray(8192)
                ZipInputStream(inputStream).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            throw IllegalArgumentException("Arsip ZIP melebihi batas $MAX_ZIP_ENTRIES file.")
                        }
                        val name = entry.name
                        // Strict anti path-traversal check
                        if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                            throw SecurityException("Nama file tidak aman terdeteksi dalam ZIP: $name")
                        }
                        val baseName = name.substringAfterLast('/').substringAfterLast('\\')
                        val lower = baseName.lowercase()
                        if (!lower.endsWith(".cube") && !lower.endsWith(".png")) {
                            zis.closeEntry()
                            continue
                        }
                        val baos = ByteArrayOutputStream()
                        var entryBytes = 0L
                        while (true) {
                            val read = zis.read(buffer)
                            if (read <= 0) break
                            entryBytes += read
                            totalBytes += read
                            if (entryBytes > MAX_SINGLE_ENTRY_BYTES || totalBytes > MAX_TOTAL_ZIP_BYTES) {
                                throw IllegalArgumentException("Ukuran file dalam ZIP melebihi batas aman.")
                            }
                            baos.write(buffer, 0, read)
                        }
                        results.add(ExtractedLutEntry(baseName, baos.toByteArray()))
                        zis.closeEntry()
                    }
                }
                if (results.isEmpty()) {
                    throw IllegalArgumentException("Tidak ada file .cube atau .png ditemukan dalam arsip ZIP.")
                }
                results
            }
        }

    /**
     * Saves LUT bytes to Download/LutStudio/ via MediaStore (zero broad storage permissions).
     */
    suspend fun saveToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        onProgress: (Int) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(15)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LutStudio")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Gagal membuat file di Download/LutStudio/")
                resolver.openOutputStream(uri)?.use { out ->
                    val chunkSize = (bytes.size / 6).coerceAtLeast(4096)
                    var written = 0
                    while (written < bytes.size) {
                        val toWrite = minOf(chunkSize, bytes.size - written)
                        out.write(bytes, written, toWrite)
                        written += toWrite
                        onProgress(15 + ((written.toFloat() / bytes.size) * 80f).toInt())
                    }
                } ?: throw IllegalStateException("Tidak dapat membuka aliran penulisan file.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                onProgress(100)
                uri
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "LutStudio")
                dir.mkdirs()
                val file = File(dir, fileName)
                file.writeBytes(bytes)
                onProgress(100)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
    }

    /**
     * Saves graded photo Bitmap to Pictures/LutStudio/ via MediaStore.
     */
    suspend fun savePhotoToPictures(
        context: Context,
        fileName: String,
        bitmap: Bitmap
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LutStudio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal menyimpan foto ke Galeri.")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
            } ?: throw IllegalStateException("Gagal membuka file foto.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    /**
     * Writes bytes to a user-selected Storage Access Framework document URI.
     */
    suspend fun writeToSafUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Tidak dapat menulis ke folder pilihan.")
                Unit
            }
        }

    /**
     * Bundles multiple LUT files into a single ZIP byte array.
     */
    suspend fun createZipBytes(files: List<Pair<String, ByteArray>>): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baos = ByteArrayOutputStream()
                ZipOutputStream(baos).use { zos ->
                    val seen = mutableSetOf<String>()
                    for ((rawName, content) in files) {
                        var safeName = rawName.substringAfterLast('/').substringAfterLast('\\')
                        if (!seen.add(safeName)) {
                            safeName = "${seen.size}_$safeName"
                        }
                        zos.putNextEntry(ZipEntry(safeName))
                        zos.write(content)
                        zos.closeEntry()
                    }
                }
                baos.toByteArray()
            }
        }

    /**
     * Saves a temporary export copy in cache/exports/ and launches Android Share Sheet.
     */
    suspend fun shareFileViaSheet(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, fileName)
            file.writeBytes(bytes)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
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

    /**
     * Persists a custom or imported .cube file internally inside filesDir/luts/.
     */
    suspend fun saveInternalCubeFile(context: Context, lutId: String, bytes: ByteArray): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "luts").apply { mkdirs() }
            val file = File(dir, sanitizeFileName(lutId, ".cube"))
            file.writeBytes(bytes)
            file.absolutePath
        }
}
