package com.example.data.repository

import androidx.compose.runtime.Immutable
import com.example.data.local.EditProjectDao
import com.example.data.local.EditProjectEntity
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.model.SampleScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Immutable
data class EditHistoryEntry(
    val label: String,
    val timestampMillis: Long,
    val adjustments: PhotoAdjustments
)

@Immutable
data class EditProject(
    val id: String,
    val name: String,
    val photoUri: String?,
    val sampleScene: SampleScene,
    val lutId: String?,
    val lutIntensity: Float,
    val adjustments: PhotoAdjustments,
    val history: List<EditHistoryEntry>,
    val updatedAtMillis: Long
)

/**
 * Local Room persistence for non-destructive Editor projects & edit history (v2.5).
 */
class ProjectRepository(
    private val dao: EditProjectDao
) {
    val projectsFlow: Flow<List<EditProject>> = dao.observeAllProjects().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun saveProject(
        existingId: String?,
        name: String,
        photoUri: String?,
        sampleScene: SampleScene,
        lutId: String?,
        lutIntensity: Float,
        adjustments: PhotoAdjustments,
        history: List<EditHistoryEntry>
    ): EditProject = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = existingId ?: "prj_${UUID.randomUUID().toString().take(8)}"
        val cleanName = name.trim().ifBlank { "Proyek Grading" }.take(60)
        val mergedHistory = (history + EditHistoryEntry(
            label = if (existingId == null) "Simpan awal" else "Simpan revisi",
            timestampMillis = now,
            adjustments = adjustments
        )).takeLast(20)
        val entity = EditProjectEntity(
            id = id,
            name = cleanName,
            photoUri = photoUri,
            sampleSceneName = sampleScene.name,
            lutId = lutId,
            lutIntensity = lutIntensity.coerceIn(0f, 100f),
            adjustmentsJson = adjustments.toJson(),
            historyJson = historyToJson(mergedHistory),
            updatedAtMillis = now
        )
        dao.upsertProject(entity)
        entity.toDomain()
    }

    suspend fun renameProject(id: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim().take(60)
        if (clean.isNotEmpty()) {
            dao.renameProject(id, clean, System.currentTimeMillis())
        }
    }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        dao.deleteProject(id)
    }

    private fun EditProjectEntity.toDomain(): EditProject = EditProject(
        id = id,
        name = name,
        photoUri = photoUri,
        sampleScene = enumValues<SampleScene>().firstOrNull { it.name == sampleSceneName } ?: SampleScene.LANDSCAPE,
        lutId = lutId,
        lutIntensity = lutIntensity.coerceIn(0f, 100f),
        adjustments = PhotoAdjustments.fromJson(adjustmentsJson),
        history = historyFromJson(historyJson),
        updatedAtMillis = updatedAtMillis
    )

    private fun historyToJson(entries: List<EditHistoryEntry>): String {
        val arr = JSONArray()
        entries.takeLast(20).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("label", e.label)
                    put("ts", e.timestampMillis)
                    put("adj", e.adjustments.toJson())
                }
            )
        }
        return arr.toString()
    }

    private fun historyFromJson(raw: String): List<EditHistoryEntry> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            EditHistoryEntry(
                label = o.optString("label", "Langkah ${i + 1}"),
                timestampMillis = o.optLong("ts", 0L),
                adjustments = PhotoAdjustments.fromJson(o.optString("adj", "{}"))
            )
        }
    }.getOrDefault(emptyList())
}
