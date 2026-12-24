package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.data.cloud.CloudLutPayload
import com.example.data.cloud.CloudLutRepository
import com.example.data.cloud.CloudSyncState
import com.example.data.io.SafeFileManager
import com.example.data.local.FolderEntity
import com.example.data.local.FolderLutCrossRef
import com.example.data.local.LutDao
import com.example.data.local.LutEntity
import com.example.data.lut.HaldLutCodec
import com.example.data.preview.LutPreviewEngine
import com.example.domain.lut.CubeLut
import com.example.domain.lut.CubeParser
import com.example.domain.lut.LutParseResult
import com.example.domain.lut.ProceduralLutGenerator
import com.example.domain.model.DownloadStatus
import com.example.domain.model.InputProfile
import com.example.domain.model.LutCategory
import com.example.domain.model.LutFolder
import com.example.domain.model.LutFormat
import com.example.domain.model.LutItem
import com.example.domain.model.LutRecipe
import com.example.domain.model.SampleScene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class LutRepository(
    private val context: Context,
    private val dao: LutDao,
    val previewEngine: LutPreviewEngine,
    val cloudRepository: CloudLutRepository
) {
    private val builtInMap: Map<String, LutItem> =
        ProceduralLutGenerator.builtInCatalog().associateBy { it.id }

    private val lutCache = ConcurrentHashMap<String, CubeLut>()
    private val activeDownloads = ConcurrentHashMap<String, Boolean>()
    private val _cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val lutsFlow: Flow<List<LutItem>> = dao.observeAllLuts().map { entities ->
        entities.map { it.toDomain() }
    }

    val foldersFlow: Flow<List<LutFolder>> = combine(
        dao.observeFolders(),
        dao.observeFolderRefs()
    ) { folders, refs ->
        val grouped = refs.groupBy({ it.folderId }, { it.lutId })
        folders.map { f ->
            LutFolder(
                id = f.id,
                name = f.name,
                createdAtMillis = f.createdAtMillis,
                lutIds = grouped[f.id].orEmpty()
            )
        }
    }

    fun observeOnlineStatus(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }
        fun checkNow(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        trySend(checkNow())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { trySend(checkNow()) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val count = dao.countLuts()
        if (count == 0) {
            val entities = builtInMap.values.map { it.toEntity() }
            dao.upsertLuts(entities)
        } else {
            // Ensure any newly introduced built-ins exist without overwriting favorites/downloads
            for ((id, item) in builtInMap) {
                if (dao.getLutById(id) == null) {
                    dao.upsertLut(item.toEntity())
                }
            }
        }
    }

    /**
     * Real-time Firestore listener that keeps ALL devices automatically in sync:
     * adds newly published LUTs, updates modified versions/previews, and prunes deleted/hidden ones.
     */
    suspend fun syncCloudCatalog() = withContext(Dispatchers.IO) {
        _cloudSyncState.value = CloudSyncState.Connecting
        try {
            cloudRepository.observePublicCatalog().collect { result ->
                result.fold(
                    onSuccess = { docs ->
                        applyCloudSnapshot(docs, pruneMissingPublic = cloudRepository.currentUser == null)
                        _cloudSyncState.value = CloudSyncState.Live(
                            syncedCount = docs.size,
                            lastUpdatedMillis = System.currentTimeMillis()
                        )
                    },
                    onFailure = { err ->
                        _cloudSyncState.value = CloudSyncState.Error(err.message ?: "Gagal menyambung ke Cloud.")
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _cloudSyncState.value = CloudSyncState.Error(e.message ?: "Sinkronisasi cloud terputus.")
            Log.w("LutRepo", "Cloud catalog sync stopped: ${e.message}")
        }
    }

    /**
     * Syncs all LUTs owned by the signed-in admin (including hidden ones) across devices.
     */
    suspend fun syncAdminOwnedCatalog() = withContext(Dispatchers.IO) {
        try {
            cloudRepository.observeAdminOwnedCatalog().collect { result ->
                result.onSuccess { docs ->
                    applyCloudSnapshot(docs, pruneMissingPublic = true)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("LutRepo", "Admin owned catalog sync stopped: ${e.message}")
        }
    }

    private suspend fun applyCloudSnapshot(
        docs: List<CloudLutPayload>,
        pruneMissingPublic: Boolean
    ) {
        val incomingIds = mutableSetOf<String>()
        for (payload in docs) {
            val item = payload.item
            incomingIds.add(item.id)
            val existing = dao.getLutById(item.id)
            val contentChanged = existing == null ||
                existing.version != item.version ||
                existing.sha256 != item.sha256 ||
                existing.customCubePath == null

            var localCubePath = existing?.customCubePath
            if (!payload.inlineCubeContent.isNullOrBlank() && contentChanged) {
                val bytes = payload.inlineCubeContent.toByteArray(Charsets.UTF_8)
                localCubePath = SafeFileManager.saveInternalCubeFile(context, item.id, bytes)
                lutCache.remove(item.id)
            }

            var previewUri = item.customPreviewUri ?: existing?.customPreviewUri
            if (!payload.previewThumbBase64.isNullOrBlank() && (contentChanged || previewUri.isNullOrBlank())) {
                runCatching {
                    val decoded = Base64.decode(payload.previewThumbBase64, Base64.DEFAULT)
                    val dir = File(context.filesDir, "previews").apply { mkdirs() }
                    val file = File(dir, "${item.id}_v${item.version}.jpg")
                    file.writeBytes(decoded)
                    previewUri = file.toURI().toString()
                }
            }

            dao.upsertLut(
                item.copy(
                    isFavorite = existing?.isFavorite ?: false,
                    lastViewedAtMillis = existing?.lastViewedAtMillis ?: 0L,
                    downloadStatus = existing?.downloadStatusName?.let { s ->
                        enumValues<DownloadStatus>().firstOrNull { it.name == s }
                    } ?: DownloadStatus.IDLE,
                    downloadedUri = existing?.downloadedUri,
                    customCubePath = localCubePath,
                    customPreviewUri = previewUri
                ).toEntity()
            )
        }
        if (pruneMissingPublic) {
            val storedCloudIds = dao.getCloudLutIds()
            for (id in storedCloudIds) {
                if (id !in incomingIds) {
                    dao.getLutById(id)?.customCubePath?.let { runCatching { File(it).delete() } }
                    lutCache.remove(id)
                    dao.deleteLut(id)
                }
            }
        }
    }

    suspend fun getCubeLut(item: LutItem): CubeLut = withContext(Dispatchers.Default) {
        lutCache[item.id]?.let { return@withContext it }

        val builtInRecipe = builtInMap[item.id]?.recipe ?: item.recipe
        if (builtInRecipe != null && item.customCubePath == null) {
            return@withContext ProceduralLutGenerator.generateFromRecipe(
                recipe = builtInRecipe,
                size = item.gridSize,
                title = item.name
            ).also { lutCache[item.id] = it }
        }

        val path = item.customCubePath
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists()) {
                val parsed = CubeParser.parse(file.readText(Charsets.UTF_8), item.name)
                if (parsed is LutParseResult.Success) {
                    return@withContext parsed.lut.also { lutCache[item.id] = it }
                }
            }
        }

        CubeLut.identity(17, item.name)
    }

    suspend fun toggleFavorite(id: String, current: Boolean) = withContext(Dispatchers.IO) {
        dao.setFavorite(id, !current)
    }

    suspend fun markViewed(id: String) = withContext(Dispatchers.IO) {
        dao.setLastViewed(id, System.currentTimeMillis())
    }

    suspend fun setHidden(id: String, hidden: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        dao.setHidden(id, hidden)
        val item = dao.getLutById(id)
        if (item?.isCloud == true && cloudRepository.currentUser != null) {
            cloudRepository.setLutHidden(id, hidden)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun deleteLut(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = dao.getLutById(id) ?: return@withContext Result.success(Unit)
        existing.customCubePath?.let { runCatching { File(it).delete() } }
        lutCache.remove(id)
        dao.deleteLut(id)
        if (existing.isCloud && cloudRepository.currentUser != null) {
            cloudRepository.deleteCloudLut(id)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun exportCubeBytes(item: LutItem, intensity: Int): ByteArray =
        withContext(Dispatchers.Default) {
            val base = getCubeLut(item)
            val baked = base.bakeIntensity(intensity / 100f)
            baked.toCubeString("${item.name} (${intensity}%)").toByteArray(Charsets.UTF_8)
        }

    fun cancelDownload(id: String) {
        activeDownloads[id] = false
    }

    /**
     * Downloads a built-in, imported, or online LUT into Download/LutStudio/ with live progress.
     */
    suspend fun downloadLut(item: LutItem, intensity: Int = 100): Result<Uri> =
        withContext(Dispatchers.IO) {
            activeDownloads[item.id] = true
            try {
                dao.updateDownloadState(item.id, DownloadStatus.DOWNLOADING.name, 5, null)
                val bytes = if (!item.cloudDownloadUrl.isNullOrBlank() && item.customCubePath == null) {
                    val req = Request.Builder().url(item.cloudDownloadUrl).build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                        val raw = resp.body?.bytes() ?: throw IllegalStateException("Respons kosong.")
                        if (item.sha256.length == 64 && !SafeFileManager.sha256Hex(raw).equals(item.sha256, ignoreCase = true)) {
                            throw SecurityException("Verifikasi checksum SHA-256 gagal.")
                        }
                        val localPath = SafeFileManager.saveInternalCubeFile(context, item.id, raw)
                        dao.upsertLut(item.copy(customCubePath = localPath, fileSizeBytes = raw.size.toLong()).toEntity())
                        raw
                    }
                } else {
                    dao.updateDownloadState(item.id, DownloadStatus.DOWNLOADING.name, 30, null)
                    delay(120)
                    exportCubeBytes(item, intensity)
                }

                if (activeDownloads[item.id] == false) {
                    dao.updateDownloadState(item.id, DownloadStatus.CANCELLED.name, 0, null)
                    return@withContext Result.failure(CancellationException("Unduhan dibatalkan."))
                }

                val fileName = SafeFileManager.sanitizeFileName(
                    if (intensity < 100) "${item.name}_${intensity}pct" else item.name,
                    ".cube"
                )
                val saved = SafeFileManager.saveToDownloads(
                    context = context,
                    fileName = fileName,
                    mimeType = LutFormat.CUBE.mimeType,
                    bytes = bytes,
                    onProgress = { pct ->
                        // Best-effort non-blocking update handled below
                    }
                )
                saved.fold(
                    onSuccess = { uri ->
                        dao.updateDownloadState(item.id, DownloadStatus.COMPLETED.name, 100, uri.toString())
                        Result.success(uri)
                    },
                    onFailure = { err ->
                        dao.updateDownloadState(item.id, DownloadStatus.FAILED.name, 0, null)
                        Result.failure(err)
                    }
                )
            } catch (e: CancellationException) {
                dao.updateDownloadState(item.id, DownloadStatus.CANCELLED.name, 0, null)
                Result.failure(e)
            } catch (e: Exception) {
                dao.updateDownloadState(item.id, DownloadStatus.FAILED.name, 0, null)
                Result.failure(e)
            } finally {
                activeDownloads.remove(item.id)
            }
        }

    suspend fun downloadBatchAsZip(items: List<LutItem>, zipName: String = "lutstudio_pack.zip"): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val files = items.map { item ->
                    val bytes = exportCubeBytes(item, item.recommendedIntensity)
                    val name = SafeFileManager.sanitizeFileName(item.name, ".cube")
                    name to bytes
                }
                val zipBytes = SafeFileManager.createZipBytes(files).getOrThrow()
                SafeFileManager.saveToDownloads(
                    context = context,
                    fileName = SafeFileManager.sanitizeFileName(zipName, ".zip"),
                    mimeType = "application/zip",
                    bytes = zipBytes
                ).getOrThrow()
            }
        }

    /**
     * Imports a .cube, .png HALD, or .zip file from a user-selected Uri with strict validation
     * and SHA-256 duplicate detection.
     */
    suspend fun importFromUri(uri: Uri, displayName: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalArgumentException("Tidak dapat membuka file pilihan.")
                val lower = displayName.lowercase()
                when {
                    lower.endsWith(".zip") -> {
                        val entries = SafeFileManager.safeExtractLutZip(bytes.inputStream()).getOrThrow()
                        var importedCount = 0
                        for (entry in entries) {
                            if (importSingleBytes(entry.fileName, entry.bytes).isSuccess) {
                                importedCount++
                            }
                        }
                        if (importedCount == 0) {
                            throw IllegalArgumentException("Semua LUT di dalam ZIP sudah ada atau tidak valid.")
                        }
                        importedCount
                    }
                    lower.endsWith(".png") || lower.endsWith(".cube") -> {
                        importSingleBytes(displayName, bytes).getOrThrow()
                        1
                    }
                    else -> {
                        // Try .cube text parse directly if filename has no extension
                        importSingleBytes("$displayName.cube", bytes).getOrThrow()
                        1
                    }
                }
            }
        }

    private suspend fun importSingleBytes(fileName: String, bytes: ByteArray): Result<LutItem> {
        val hash = SafeFileManager.sha256Hex(bytes)
        val existingAll = mutableListOf<LutEntity>()
        // Lightweight duplicate check against Room via cached ids
        val lower = fileName.lowercase()
        val parsed = if (lower.endsWith(".png")) {
            HaldLutCodec.parseFromStream(bytes.inputStream(), fileName.substringBeforeLast('.'))
        } else {
            CubeParser.parse(bytes.toString(Charsets.UTF_8), fileName.substringBeforeLast('.'))
        }
        val lut = when (parsed) {
            is LutParseResult.Success -> parsed.lut
            is LutParseResult.Error -> return Result.failure(IllegalArgumentException(parsed.message))
        }
        val cubeBytes = lut.toCubeString(lut.title).toByteArray(Charsets.UTF_8)
        val id = "imp_${hash.take(12)}"
        if (dao.getLutById(id) != null) {
            return Result.failure(IllegalStateException("LUT duplikat sudah ada di koleksi: ${lut.title}"))
        }
        val path = SafeFileManager.saveInternalCubeFile(context, id, cubeBytes)
        val item = LutItem(
            id = id,
            name = lut.title.ifBlank { fileName.substringBeforeLast('.') }.take(60),
            description = "Diimpor dari $fileName (${lut.size}×${lut.size}×${lut.size}).",
            category = LutCategory.CINEMATIC,
            tags = listOf("impor", if (lower.endsWith(".png")) "hald" else "cube"),
            author = "Impor Pengguna",
            license = "Pribadi / Sesuai Sumber",
            gridSize = lut.size,
            fileSizeBytes = cubeBytes.size.toLong(),
            format = if (lower.endsWith(".png")) LutFormat.HALD_PNG else LutFormat.CUBE,
            inputProfile = InputProfile.STANDARD,
            recommendedIntensity = 100,
            addedAtMillis = System.currentTimeMillis(),
            version = 1,
            sha256 = hash,
            previewSample = SampleScene.LANDSCAPE,
            isImported = true,
            customCubePath = path
        )
        lutCache[id] = lut
        dao.upsertLut(item.toEntity())
        return Result.success(item)
    }

    /**
     * Saves a custom crafted recipe from Racik LUT as a real .cube file in Room & internal storage.
     */
    suspend fun saveCraftedLut(
        name: String,
        category: LutCategory,
        recipe: LutRecipe,
        gridSize: Int = 33
    ): Result<LutItem> = withContext(Dispatchers.IO) {
        runCatching {
            val lut = ProceduralLutGenerator.generateFromRecipe(recipe, gridSize, name)
            val cubeBytes = lut.toCubeString(name).toByteArray(Charsets.UTF_8)
            val hash = SafeFileManager.sha256Hex(cubeBytes)
            val id = "lab_${UUID.randomUUID().toString().take(8)}"
            val path = SafeFileManager.saveInternalCubeFile(context, id, cubeBytes)
            val item = LutItem(
                id = id,
                name = name.trim().take(60),
                description = "Racikan warna kustom di Racik LUT.",
                category = category,
                tags = listOf("racikan", "kustom", category.labelId.lowercase()),
                author = "LutStudio Racik",
                license = "Kreasi Pengguna",
                gridSize = gridSize,
                fileSizeBytes = cubeBytes.size.toLong(),
                format = LutFormat.CUBE,
                inputProfile = InputProfile.STANDARD,
                recommendedIntensity = 100,
                addedAtMillis = System.currentTimeMillis(),
                version = 1,
                sha256 = hash,
                previewSample = SampleScene.PORTRAIT,
                isImported = true,
                customCubePath = path,
                recipe = recipe
            )
            lutCache[id] = lut
            dao.upsertLut(item.toEntity())
            // Also drop a ready copy in Download/LutStudio/
            SafeFileManager.saveToDownloads(
                context = context,
                fileName = SafeFileManager.sanitizeFileName(name, ".cube"),
                mimeType = LutFormat.CUBE.mimeType,
                bytes = cubeBytes
            )
            item
        }
    }

    /**
     * Saves a baked .cube 3D LUT produced from the Editor (base LUT + all non-spatial
     * grading curves, wheels, HSL, split toning, and tonal sliders) into Room,
     * internal storage, and Download/LutStudio/.
     */
    suspend fun saveBakedCubeLut(
        name: String,
        category: LutCategory,
        cubeLut: CubeLut,
        previewSample: SampleScene = SampleScene.PORTRAIT
    ): Result<LutItem> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = name.trim().ifBlank { "Custom Grade" }.take(60)
            val cubeBytes = cubeLut.toCubeString(cleanName).toByteArray(Charsets.UTF_8)
            val hash = SafeFileManager.sha256Hex(cubeBytes)
            val id = "grd_${UUID.randomUUID().toString().take(8)}"
            val path = SafeFileManager.saveInternalCubeFile(context, id, cubeBytes)
            val item = LutItem(
                id = id,
                name = cleanName,
                description = "LUT kustom hasil color grading Editor (${cubeLut.size}³).",
                category = category,
                tags = listOf("kustom", "editor", "cube", category.labelId.lowercase()),
                author = "LutStudio Editor",
                license = "Kreasi Pengguna",
                gridSize = cubeLut.size,
                fileSizeBytes = cubeBytes.size.toLong(),
                format = LutFormat.CUBE,
                inputProfile = InputProfile.STANDARD,
                recommendedIntensity = 100,
                addedAtMillis = System.currentTimeMillis(),
                version = 1,
                sha256 = hash,
                previewSample = previewSample,
                isImported = true,
                customCubePath = path
            )
            lutCache[id] = cubeLut
            dao.upsertLut(item.toEntity())
            SafeFileManager.saveToDownloads(
                context = context,
                fileName = SafeFileManager.sanitizeFileName(cleanName, ".cube"),
                mimeType = LutFormat.CUBE.mimeType,
                bytes = cubeBytes
            )
            item
        }
    }

    /**
     * Admin create/update LUT locally and optionally sync straight to Firestore
     * so the new/updated LUT automatically appears on all other devices.
     * Supports .cube (17/33/65, auto-compacted to 17^3 for inline Firestore sync),
     * .png HALD, and custom preview photo thumbnails compressed to Base64 JPEG.
     */
    suspend fun saveAdminLut(
        name: String,
        description: String,
        category: LutCategory,
        tags: List<String>,
        author: String,
        license: String,
        inputProfile: InputProfile,
        recommendedIntensity: Int,
        previewSample: SampleScene,
        cubeBytes: ByteArray?,
        cubeFileName: String?,
        previewUri: String?,
        publishToCloud: Boolean,
        existingId: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val isEditing = existingId != null
            val existingEntity = existingId?.let { dao.getLutById(it) }
            val wantsCloud = publishToCloud && cloudRepository.currentUser != null
            val rawId = existingId?.removePrefix("cloud_") ?: "lut_${UUID.randomUUID().toString().take(8)}"
            // Canonical ID guarantees zero duplicates between admin local row and Firestore snapshot
            val finalId = if (wantsCloud || existingEntity?.isCloud == true) "cloud_$rawId" else rawId
            val nextVersion = (existingEntity?.version ?: 0) + 1

            var parsedLut: CubeLut? = null
            val parsedSize: Int
            val format: LutFormat
            val hash: String
            val localPath: String?
            val fileSize: Long

            if (cubeBytes != null) {
                val isPng = cubeFileName?.lowercase()?.endsWith(".png") == true
                val parsed = if (isPng) {
                    HaldLutCodec.parseFromStream(cubeBytes.inputStream(), name)
                } else {
                    CubeParser.parse(cubeBytes.toString(Charsets.UTF_8), name)
                }
                if (parsed is LutParseResult.Error) throw IllegalArgumentException(parsed.message)
                val lut = (parsed as LutParseResult.Success).lut
                parsedLut = lut
                val normBytes = lut.toCubeString(name).toByteArray(Charsets.UTF_8)
                parsedSize = lut.size
                format = if (isPng) LutFormat.HALD_PNG else LutFormat.CUBE
                fileSize = normBytes.size.toLong()
                hash = SafeFileManager.sha256Hex(normBytes)
                localPath = SafeFileManager.saveInternalCubeFile(context, finalId, normBytes)
                lutCache[finalId] = lut
            } else {
                val fallbackCube = existingEntity?.let { getCubeLut(it.toDomain()) }
                parsedLut = fallbackCube
                parsedSize = existingEntity?.gridSize ?: fallbackCube?.size ?: 17
                format = existingEntity?.formatName?.let { f ->
                    enumValues<LutFormat>().firstOrNull { it.name == f }
                } ?: LutFormat.CUBE
                fileSize = existingEntity?.fileSizeBytes ?: 138_420L
                hash = existingEntity?.sha256 ?: SafeFileManager.sha256Hex(
                    (fallbackCube?.toCubeString(name) ?: name).toByteArray(Charsets.UTF_8)
                )
                localPath = existingEntity?.customCubePath
            }

            // Prepare compact 17^3 inline .cube payload so EVERY cloud LUT works on other devices immediately
            val inlineCubeText: String? = parsedLut?.let { lut ->
                val compactLut = if (lut.size != 17) lut.resampleTo(17) else lut
                compactLut.toCompactCubeString(name).takeIf { it.length <= 340_000 }
            }

            // Compress optional local preview photo into a lightweight Base64 JPEG thumbnail for cross-device sync
            val thumbBase64: String? = if (!previewUri.isNullOrBlank() && previewUri.startsWith("content://")) {
                encodePreviewThumbBase64(Uri.parse(previewUri))
            } else null

            val item = LutItem(
                id = finalId,
                name = name.trim().take(80),
                description = description.trim().ifBlank { "LUT pilihan admin LutStudio." }.take(600),
                category = category,
                tags = tags.take(10),
                author = author.trim().ifBlank { "LutStudio Admin" }.take(80),
                license = license.trim().ifBlank { "CC0 / Bebas Distribusi" }.take(120),
                gridSize = parsedSize,
                fileSizeBytes = fileSize,
                format = format,
                inputProfile = inputProfile,
                recommendedIntensity = recommendedIntensity.coerceIn(0, 100),
                addedAtMillis = existingEntity?.addedAtMillis ?: System.currentTimeMillis(),
                version = nextVersion,
                sha256 = hash,
                previewSample = previewSample,
                isFavorite = existingEntity?.isFavorite ?: false,
                isHidden = existingEntity?.isHidden ?: false,
                isCloud = wantsCloud || existingEntity?.isCloud == true,
                popularityScore = existingEntity?.popularityScore ?: 88,
                customCubePath = localPath,
                customPreviewUri = previewUri ?: existingEntity?.customPreviewUri
            )

            // If upgrading a local row to cloud ID, remove old local duplicate row first
            if (existingId != null && existingId != finalId) {
                dao.deleteLut(existingId)
                lutCache.remove(existingId)
            }
            dao.upsertLut(item.toEntity())

            when {
                wantsCloud -> {
                    val isUpdate = existingEntity?.isCloud == true && isEditing
                    val cloudRes = cloudRepository.publishOrUpdateLut(
                        docId = rawId,
                        item = item,
                        inlineCubeText = inlineCubeText,
                        previewThumbBase64 = thumbBase64,
                        isUpdate = isUpdate
                    )
                    if (cloudRes.isSuccess) {
                        "LUT \"${item.name}\" terbit ke Cloud & otomatis muncul di semua perangkat!"
                    } else {
                        "Tersimpan lokal. Gagal kirim ke Cloud: ${cloudRes.exceptionOrNull()?.message}"
                    }
                }
                publishToCloud && cloudRepository.currentUser == null -> {
                    "Tersimpan lokal. Login Google Admin untuk otomatis menerbitkan ke perangkat lain."
                }
                else -> "LUT \"${item.name}\" berhasil disimpan."
            }
        }
    }

    /**
     * One-tap publish of any existing local/imported/crafted LUT to Firestore for all devices.
     */
    suspend fun publishExistingLutToCloud(item: LutItem): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (cloudRepository.currentUser == null) {
                throw IllegalStateException("Login Google Admin terlebih dahulu.")
            }
            val cube = getCubeLut(item)
            val compact = (if (cube.size > 17) cube.resampleTo(17) else cube).toCompactCubeString(item.name)
            val normBytes = cube.toCubeString(item.name).toByteArray(Charsets.UTF_8)
            val hash = SafeFileManager.sha256Hex(normBytes)
            val rawId = item.id.removePrefix("cloud_")
            val cloudId = "cloud_$rawId"
            val cloudItem = item.copy(
                id = cloudId,
                isCloud = true,
                isHidden = false,
                sha256 = hash,
                fileSizeBytes = normBytes.size.toLong(),
                version = item.version + 1
            )
            val res = cloudRepository.publishOrUpdateLut(
                docId = rawId,
                item = cloudItem,
                inlineCubeText = compact,
                previewThumbBase64 = null,
                isUpdate = item.isCloud
            )
            if (res.isFailure) throw res.exceptionOrNull() ?: IllegalStateException("Gagal upload ke Firestore.")
            if (item.id != cloudId) {
                dao.deleteLut(item.id)
                lutCache.remove(item.id)
            }
            lutCache[cloudId] = cube
            dao.upsertLut(cloudItem.toEntity())
            "\"${item.name}\" kini LIVE di semua perangkat!"
        }
    }

    private fun encodePreviewThumbBase64(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
            val targetW = 320
            val scaled = if (raw.width > targetW) {
                val h = (raw.height * (targetW.toFloat() / raw.width)).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, targetW, h, true).also { if (it !== raw) raw.recycle() }
            } else raw
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 72, baos)
            scaled.recycle()
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= 90_000) encoded else null
        }
    }.getOrNull()

    suspend fun createFolder(name: String) = withContext(Dispatchers.IO) {
        val clean = name.trim().take(40)
        if (clean.isNotEmpty()) {
            dao.insertFolder(
                FolderEntity(
                    id = "fld_${UUID.randomUUID().toString().take(8)}",
                    name = clean,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        dao.deleteFolderRefs(folderId)
        dao.deleteFolder(folderId)
    }

    suspend fun addLutToFolder(folderId: String, lutId: String) = withContext(Dispatchers.IO) {
        dao.addLutToFolder(FolderLutCrossRef(folderId, lutId))
    }

    suspend fun removeLutFromFolder(folderId: String, lutId: String) = withContext(Dispatchers.IO) {
        dao.removeLutFromFolder(folderId, lutId)
    }

    private fun LutEntity.toDomain(): LutItem = LutItem(
        id = id,
        name = name,
        description = description,
        category = enumValues<LutCategory>().firstOrNull { it.name == categoryName } ?: LutCategory.CINEMATIC,
        tags = if (tagsCsv.isBlank()) emptyList() else tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        author = author,
        license = license,
        gridSize = gridSize,
        fileSizeBytes = fileSizeBytes,
        format = enumValues<LutFormat>().firstOrNull { it.name == formatName } ?: LutFormat.CUBE,
        inputProfile = enumValues<InputProfile>().firstOrNull { it.name == inputProfileName } ?: InputProfile.STANDARD,
        recommendedIntensity = recommendedIntensity,
        addedAtMillis = addedAtMillis,
        version = version,
        sha256 = sha256,
        previewSample = enumValues<SampleScene>().firstOrNull { it.name == previewSampleName } ?: SampleScene.LANDSCAPE,
        isBuiltIn = isBuiltIn,
        isFavorite = isFavorite,
        isHidden = isHidden,
        isImported = isImported,
        isCloud = isCloud,
        popularityScore = popularityScore,
        lastViewedAtMillis = lastViewedAtMillis,
        downloadStatus = enumValues<DownloadStatus>().firstOrNull { it.name == downloadStatusName } ?: DownloadStatus.IDLE,
        downloadProgress = downloadProgress,
        downloadedUri = downloadedUri,
        customCubePath = customCubePath,
        customPreviewUri = customPreviewUri,
        cloudDownloadUrl = cloudDownloadUrl,
        recipe = builtInMap[id]?.recipe
    )

    private fun LutItem.toEntity(): LutEntity = LutEntity(
        id = id,
        name = name,
        description = description,
        categoryName = category.name,
        tagsCsv = tags.joinToString(","),
        author = author,
        license = license,
        gridSize = gridSize,
        fileSizeBytes = fileSizeBytes,
        formatName = format.name,
        inputProfileName = inputProfile.name,
        recommendedIntensity = recommendedIntensity,
        addedAtMillis = addedAtMillis,
        version = version,
        sha256 = sha256,
        previewSampleName = previewSample.name,
        isBuiltIn = isBuiltIn,
        isFavorite = isFavorite,
        isHidden = isHidden,
        isImported = isImported,
        isCloud = isCloud,
        popularityScore = popularityScore,
        lastViewedAtMillis = lastViewedAtMillis,
        downloadStatusName = downloadStatus.name,
        downloadProgress = downloadProgress,
        downloadedUri = downloadedUri,
        customCubePath = customCubePath,
        customPreviewUri = customPreviewUri,
        cloudDownloadUrl = cloudDownloadUrl
    )
}
