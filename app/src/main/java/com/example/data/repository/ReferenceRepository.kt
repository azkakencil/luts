package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.io.PhotoExportManager
import com.example.data.local.ReferencePhotoDao
import com.example.data.local.ReferencePhotoEntity
import com.example.domain.editor.DominantColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ReferencePhoto(
    val id: String,
    val name: String,
    val filePath: String,
    val album: String,
    val tags: List<String>,
    val paletteHex: List<String>,
    val createdAtMillis: Long
)

/**
 * Section 3.6 — Persistent Reference Gallery repository.
 * Copies imported reference photos into app-private storage (filesDir/references/) so they remain
 * accessible without broad storage permissions, and persists extracted 5-color palettes in Room.
 */
class ReferenceRepository(
    private val context: Context,
    private val dao: ReferencePhotoDao
) {
    private val refDir = File(context.filesDir, "references").apply { mkdirs() }

    val referencesFlow: Flow<List<ReferencePhoto>> = dao.observeAll().map { rows ->
        rows.map { e ->
            ReferencePhoto(
                id = e.id,
                name = e.name,
                filePath = e.filePath,
                album = e.album,
                tags = e.tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                paletteHex = e.paletteHexCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                createdAtMillis = e.createdAtMillis
            )
        }
    }

    suspend fun importReference(
        uri: Uri,
        name: String,
        album: String = "Umum",
        tags: List<String> = emptyList()
    ): Result<ReferencePhoto> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = PhotoExportManager.decodeSafeBitmap(context, uri, maxLongEdge = 1024)
                ?: throw IllegalStateException("Gagal membaca foto referensi.")
            val palette = DominantColorExtractor.extractFiveHexColors(bmp)
            val id = "ref_${UUID.randomUUID().toString().take(8)}"
            val dest = File(refDir, "$id.jpg")
            FileOutputStream(dest).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bmp.recycle()

            val entity = ReferencePhotoEntity(
                id = id,
                name = name.ifBlank { "Referensi" },
                filePath = dest.absolutePath,
                album = album.ifBlank { "Umum" },
                tagsCsv = tags.joinToString(","),
                paletteHexCsv = palette.joinToString(","),
                createdAtMillis = System.currentTimeMillis()
            )
            dao.upsert(entity)
            ReferencePhoto(
                id = id,
                name = entity.name,
                filePath = entity.filePath,
                album = entity.album,
                tags = tags,
                paletteHex = palette,
                createdAtMillis = entity.createdAtMillis
            )
        }
    }

    suspend fun updateMetadata(id: String, album: String, tags: List<String>) {
        withContext(Dispatchers.IO) {
            dao.updateMetadata(id, album.ifBlank { "Umum" }, tags.joinToString(","))
        }
    }

    suspend fun deleteReference(item: ReferencePhoto) {
        withContext(Dispatchers.IO) {
            runCatching { File(item.filePath).delete() }
            dao.delete(item.id)
        }
    }

    suspend fun loadReferenceBitmap(item: ReferencePhoto, maxEdge: Int = 720): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(item.filePath)
            if (!file.exists()) return@withContext null
            PhotoExportManager.decodeSafeBitmap(context, Uri.fromFile(file), maxEdge)
        }
}
