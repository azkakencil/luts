package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "luts")
data class LutEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val categoryName: String,
    val tagsCsv: String,
    val author: String,
    val license: String,
    val gridSize: Int,
    val fileSizeBytes: Long,
    val formatName: String,
    val inputProfileName: String,
    val recommendedIntensity: Int,
    val addedAtMillis: Long,
    val version: Int,
    val sha256: String,
    val previewSampleName: String,
    val isBuiltIn: Boolean,
    val isFavorite: Boolean,
    val isHidden: Boolean,
    val isImported: Boolean,
    val isCloud: Boolean,
    val popularityScore: Int,
    val lastViewedAtMillis: Long,
    val downloadStatusName: String,
    val downloadProgress: Int,
    val downloadedUri: String?,
    val customCubePath: String?,
    val customPreviewUri: String?,
    val cloudDownloadUrl: String?
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtMillis: Long
)

@Entity(tableName = "folder_lut_cross_ref", primaryKeys = ["folderId", "lutId"])
data class FolderLutCrossRef(
    val folderId: String,
    val lutId: String
)

/**
 * Saved non-destructive photo grading project + serialized edit history (v2.5).
 */
@Entity(tableName = "edit_projects")
data class EditProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val photoUri: String?,
    val sampleSceneName: String,
    val lutId: String?,
    val lutIntensity: Float,
    val adjustmentsJson: String,
    val historyJson: String,
    val updatedAtMillis: Long
)

@Dao
interface LutDao {
    @Query("SELECT * FROM luts ORDER BY addedAtMillis DESC")
    fun observeAllLuts(): Flow<List<LutEntity>>

    @Query("SELECT * FROM luts WHERE id = :id LIMIT 1")
    suspend fun getLutById(id: String): LutEntity?

    @Query("SELECT id FROM luts WHERE isCloud = 1")
    suspend fun getCloudLutIds(): List<String>

    @Query("SELECT COUNT(*) FROM luts")
    suspend fun countLuts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLuts(items: List<LutEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLut(item: LutEntity)

    @Query("UPDATE luts SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE luts SET lastViewedAtMillis = :timestamp WHERE id = :id")
    suspend fun setLastViewed(id: String, timestamp: Long)

    @Query("UPDATE luts SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Query("UPDATE luts SET downloadStatusName = :status, downloadProgress = :progress, downloadedUri = :uri WHERE id = :id")
    suspend fun updateDownloadState(id: String, status: String, progress: Int, uri: String?)

    @Query("DELETE FROM luts WHERE id = :id")
    suspend fun deleteLut(id: String)

    @Query("SELECT * FROM folders ORDER BY createdAtMillis DESC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folder_lut_cross_ref")
    fun observeFolderRefs(): Flow<List<FolderLutCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: String)

    @Query("DELETE FROM folder_lut_cross_ref WHERE folderId = :folderId")
    suspend fun deleteFolderRefs(folderId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addLutToFolder(ref: FolderLutCrossRef)

    @Query("DELETE FROM folder_lut_cross_ref WHERE folderId = :folderId AND lutId = :lutId")
    suspend fun removeLutFromFolder(folderId: String, lutId: String)
}

@Dao
interface EditProjectDao {
    @Query("SELECT * FROM edit_projects ORDER BY updatedAtMillis DESC")
    fun observeAllProjects(): Flow<List<EditProjectEntity>>

    @Query("SELECT * FROM edit_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EditProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: EditProjectEntity)

    @Query("UPDATE edit_projects SET name = :name, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun renameProject(id: String, name: String, updatedAt: Long)

    @Query("DELETE FROM edit_projects WHERE id = :id")
    suspend fun deleteProject(id: String)
}

/**
 * Saved reference photo + extracted 5-color dominant palette for Reference Gallery & Color Match (3.6).
 */
@Entity(tableName = "reference_photos")
data class ReferencePhotoEntity(
    @PrimaryKey val id: String,
    val name: String,
    val filePath: String,
    val album: String,
    val tagsCsv: String,
    val paletteHexCsv: String,
    val createdAtMillis: Long
)

@Dao
interface ReferencePhotoDao {
    @Query("SELECT * FROM reference_photos ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<ReferencePhotoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ReferencePhotoEntity)

    @Query("UPDATE reference_photos SET album = :album, tagsCsv = :tagsCsv WHERE id = :id")
    suspend fun updateMetadata(id: String, album: String, tagsCsv: String)

    @Query("DELETE FROM reference_photos WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [
        LutEntity::class,
        FolderEntity::class,
        FolderLutCrossRef::class,
        EditProjectEntity::class,
        ReferencePhotoEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LutDatabase : RoomDatabase() {
    abstract fun lutDao(): LutDao
    abstract fun editProjectDao(): EditProjectDao
    abstract fun referencePhotoDao(): ReferencePhotoDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS edit_projects (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        photoUri TEXT,
                        sampleSceneName TEXT NOT NULL,
                        lutId TEXT,
                        lutIntensity REAL NOT NULL,
                        adjustmentsJson TEXT NOT NULL,
                        historyJson TEXT NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reference_photos (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        filePath TEXT NOT NULL,
                        album TEXT NOT NULL,
                        tagsCsv TEXT NOT NULL,
                        paletteHexCsv TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: LutDatabase? = null

        fun getInstance(context: Context): LutDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LutDatabase::class.java,
                    "lutstudio.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
