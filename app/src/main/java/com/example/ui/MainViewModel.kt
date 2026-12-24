package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.AppContainer
import com.example.data.cloud.CloudSyncState
import com.example.data.io.PhotoExportManager
import com.example.data.io.PhotoExportOptions
import com.example.data.io.SafeFileManager
import com.example.data.local.AppThemeMode
import com.example.data.local.UserPreferences
import com.example.data.repository.EditHistoryEntry
import com.example.data.repository.EditProject
import com.example.data.repository.ReferencePhoto
import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.lut.CubeLut
import com.example.domain.lut.ProceduralLutGenerator
import com.example.domain.model.DownloadStatus
import com.example.domain.model.InputProfile
import com.example.domain.model.LutCategory
import com.example.domain.model.LutFolder
import com.example.domain.model.LutFormat
import com.example.domain.model.LutItem
import com.example.domain.model.LutRecipe
import com.example.domain.model.LutSortOrder
import com.example.domain.model.SampleScene
import com.example.ui.strings.AppLanguage
import com.example.ui.theme.GlassEffectMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExploreFilterState(
    val query: String = "",
    val selectedCategory: LutCategory? = null,
    val selectedProfile: InputProfile? = null,
    val sortOrder: LutSortOrder = LutSortOrder.POPULAR
)

data class AdminSessionState(
    val isUnlocked: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val errorText: String? = null,
    val cloudUserEmail: String? = null
)

data class CreatorState(
    val recipe: LutRecipe = LutRecipe(),
    val undoStack: List<LutRecipe> = emptyList(),
    val redoStack: List<LutRecipe> = emptyList(),
    val sampleScene: SampleScene = SampleScene.PORTRAIT,
    val lutName: String = "Racikan Senja",
    val category: LutCategory = LutCategory.CINEMATIC,
    val isSaving: Boolean = false
)

data class EditorAdjustState(
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val undoStack: List<PhotoAdjustments> = emptyList(),
    val redoStack: List<PhotoAdjustments> = emptyList(),
    val history: List<EditHistoryEntry> = emptyList(),
    val activeProjectId: String? = null,
    val activeProjectName: String? = null,
    val isExporting: Boolean = false,
    val isSavingLut: Boolean = false
)

class MainViewModel(
    private val container: AppContainer,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {
    val repository = container.lutRepository
    val projectRepository = container.projectRepository
    val referenceRepository = container.referenceRepository
    val previewEngine = container.previewEngine
    val prefsManager = container.preferencesManager
    val cloudRepository = container.cloudLutRepository

    val allLuts: StateFlow<List<LutItem>> = repository.lutsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<EditProject>> = projectRepository.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val references: StateFlow<List<ReferencePhoto>> = referenceRepository.referencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<LutFolder>> = repository.foldersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> = prefsManager.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _hasLoadedPrefs = MutableStateFlow(false)
    val hasLoadedPrefs: StateFlow<Boolean> = _hasLoadedPrefs.asStateFlow()

    val isOnline: StateFlow<Boolean> = repository.observeOnlineStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val cloudSyncState: StateFlow<CloudSyncState> = repository.cloudSyncState

    private val _isLoadingSeed = MutableStateFlow(true)
    val isLoadingSeed: StateFlow<Boolean> = _isLoadingSeed.asStateFlow()

    private val _exploreFilter = MutableStateFlow(ExploreFilterState())
    val exploreFilter: StateFlow<ExploreFilterState> = _exploreFilter.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _studioSelectedLutIds = MutableStateFlow<List<String>>(
        savedStateHandle.get<ArrayList<String>>(KEY_STUDIO_LUTS)?.toList().orEmpty()
    )
    val studioSelectedLutIds: StateFlow<List<String>> = _studioSelectedLutIds.asStateFlow()

    private val _studioIntensity = MutableStateFlow(
        savedStateHandle.get<Float>(KEY_STUDIO_INTENSITY) ?: 80f
    )
    val studioIntensity: StateFlow<Float> = _studioIntensity.asStateFlow()

    private val _studioSampleScene = MutableStateFlow(
        runCatching {
            savedStateHandle.get<String>(KEY_STUDIO_SCENE)?.let { SampleScene.valueOf(it) }
        }.getOrNull() ?: SampleScene.LANDSCAPE
    )
    val studioSampleScene: StateFlow<SampleScene> = _studioSampleScene.asStateFlow()

    private val _studioPhotoUri = MutableStateFlow<Uri?>(
        savedStateHandle.get<String>(KEY_STUDIO_PHOTO_URI)?.let { runCatching { Uri.parse(it) }.getOrNull() }
    )
    val studioPhotoUri: StateFlow<Uri?> = _studioPhotoUri.asStateFlow()

    private val _studioVideoUri = MutableStateFlow<Uri?>(
        savedStateHandle.get<String>(KEY_STUDIO_VIDEO_URI)?.let { runCatching { Uri.parse(it) }.getOrNull() }
    )
    val studioVideoUri: StateFlow<Uri?> = _studioVideoUri.asStateFlow()

    private val _pendingColorMatchRef = MutableStateFlow<ReferencePhoto?>(null)
    val pendingColorMatchRef: StateFlow<ReferencePhoto?> = _pendingColorMatchRef.asStateFlow()

    private val _creatorState = MutableStateFlow(CreatorState())
    val creatorState: StateFlow<CreatorState> = _creatorState.asStateFlow()

    private val _editorAdjustState = MutableStateFlow(EditorAdjustState())
    val editorAdjustState: StateFlow<EditorAdjustState> = _editorAdjustState.asStateFlow()

    private val _adminSession = MutableStateFlow(
        AdminSessionState(cloudUserEmail = cloudRepository.currentUser?.email)
    )
    val adminSession: StateFlow<AdminSessionState> = _adminSession.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val downloadJobs = mutableMapOf<String, Job>()
    private var cloudSyncJob: Job? = null
    private var adminSyncJob: Job? = null
    private var exportJob: Job? = null

    init {
        viewModelScope.launch {
            prefsManager.preferences.collect {
                if (!_hasLoadedPrefs.value) _hasLoadedPrefs.value = true
            }
        }
        viewModelScope.launch {
            repository.ensureSeeded()
            _isLoadingSeed.value = false
            _cacheSizeBytes.value = previewEngine.getCacheSizeBytes()
        }
        startCloudListeners()
    }

    private fun startCloudListeners() {
        cloudSyncJob?.cancel()
        cloudSyncJob = viewModelScope.launch {
            repository.syncCloudCatalog()
        }
        adminSyncJob?.cancel()
        if (cloudRepository.currentUser != null) {
            adminSyncJob = viewModelScope.launch {
                repository.syncAdminOwnedCatalog()
            }
        }
    }

    fun refreshCloudSync(notify: Boolean = false) {
        startCloudListeners()
        if (notify) {
            postMessage("Menyegarkan sinkronisasi Cloud...")
        }
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    // Explore filters
    fun updateSearchQuery(q: String) {
        _exploreFilter.update { it.copy(query = q) }
    }

    fun selectCategory(cat: LutCategory?) {
        _exploreFilter.update { it.copy(selectedCategory = cat) }
    }

    fun selectProfile(profile: InputProfile?) {
        _exploreFilter.update { it.copy(selectedProfile = profile) }
    }

    fun selectSortOrder(order: LutSortOrder) {
        _exploreFilter.update { it.copy(sortOrder = order) }
    }

    fun clearFilters() {
        _exploreFilter.value = ExploreFilterState()
    }

    // Favorites & history
    fun toggleFavorite(item: LutItem) {
        viewModelScope.launch { repository.toggleFavorite(item.id, item.isFavorite) }
    }

    fun markViewed(id: String) {
        viewModelScope.launch { repository.markViewed(id) }
    }

    // Downloads
    fun downloadLut(item: LutItem, intensity: Int = 100) {
        if (downloadJobs[item.id]?.isActive == true) return
        downloadJobs[item.id] = viewModelScope.launch {
            val res = repository.downloadLut(item, intensity)
            res.fold(
                onSuccess = { postMessage("Berhasil diunduh ke Download/LutStudio/") },
                onFailure = { err ->
                    postMessage(err.message ?: "Gagal mengunduh LUT.")
                }
            )
            downloadJobs.remove(item.id)
        }
    }

    fun cancelDownload(id: String) {
        repository.cancelDownload(id)
        downloadJobs[id]?.cancel()
        downloadJobs.remove(id)
    }

    fun downloadBatchZip(items: List<LutItem>, zipName: String = "lutstudio_koleksi.zip") {
        if (items.isEmpty()) {
            postMessage("Tidak ada LUT untuk diunduh.")
            return
        }
        viewModelScope.launch {
            val res = repository.downloadBatchAsZip(items, zipName)
            res.fold(
                onSuccess = { postMessage("${items.size} LUT disimpan ke Download/LutStudio/$zipName") },
                onFailure = { postMessage("Gagal membuat ZIP: ${it.message}") }
            )
        }
    }

    fun shareToSmoothCam(context: Context, item: LutItem, intensity: Int, chooserTitle: String) {
        viewModelScope.launch {
            val bytes = repository.exportCubeBytes(item, intensity)
            val fileName = SafeFileManager.sanitizeFileName(
                if (intensity < 100) "${item.name}_${intensity}pct" else item.name,
                ".cube"
            )
            val res = SafeFileManager.shareFileViaSheet(
                context = context,
                fileName = fileName,
                mimeType = LutFormat.CUBE.mimeType,
                bytes = bytes,
                chooserTitle = chooserTitle
            )
            if (res.isFailure) {
                postMessage("Gagal membuka Share Sheet: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun exportLutToSaf(context: Context, uri: Uri, item: LutItem, intensity: Int) {
        viewModelScope.launch {
            val bytes = repository.exportCubeBytes(item, intensity)
            val res = SafeFileManager.writeToSafUri(context, uri, bytes)
            res.fold(
                onSuccess = { postMessage("LUT berhasil diekspor ke folder pilihan.") },
                onFailure = { postMessage("Gagal ekspor: ${it.message}") }
            )
        }
    }

    fun importLutFromUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val res = repository.importFromUri(uri, displayName)
            res.fold(
                onSuccess = { count -> postMessage("Berhasil mengimpor $count LUT baru.") },
                onFailure = { err -> postMessage(err.message ?: "File LUT tidak valid.") }
            )
        }
    }

    // Folders
    fun createFolder(name: String) {
        viewModelScope.launch { repository.createFolder(name) }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch { repository.deleteFolder(folderId) }
    }

    fun toggleLutInFolder(folder: LutFolder, lutId: String) {
        viewModelScope.launch {
            if (lutId in folder.lutIds) repository.removeLutFromFolder(folder.id, lutId)
            else repository.addLutToFolder(folder.id, lutId)
        }
    }

    // Studio state (mirrored to SavedStateHandle so rotation/fold/process kill preserve work)
    fun toggleStudioCompareLut(lutId: String) {
        _studioSelectedLutIds.update { current ->
            val next = when {
                lutId in current && current.size > 1 -> current - lutId
                lutId in current -> current
                current.size < 6 -> current + lutId
                else -> current.drop(1) + lutId
            }
            savedStateHandle[KEY_STUDIO_LUTS] = ArrayList(next)
            next
        }
    }

    fun openLutInStudio(lutId: String) {
        val next = listOf(lutId)
        _studioSelectedLutIds.value = next
        savedStateHandle[KEY_STUDIO_LUTS] = ArrayList(next)
    }

    fun setStudioIntensity(value: Float) {
        val clamped = value.coerceIn(0f, 100f)
        _studioIntensity.value = clamped
        savedStateHandle[KEY_STUDIO_INTENSITY] = clamped
    }

    fun setStudioSampleScene(scene: SampleScene) {
        _studioSampleScene.value = scene
        _studioPhotoUri.value = null
        _studioVideoUri.value = null
        savedStateHandle[KEY_STUDIO_SCENE] = scene.name
        savedStateHandle[KEY_STUDIO_PHOTO_URI] = null
        savedStateHandle[KEY_STUDIO_VIDEO_URI] = null
    }

    fun setStudioPhoto(uri: Uri) {
        _studioPhotoUri.value = uri
        _studioVideoUri.value = null
        savedStateHandle[KEY_STUDIO_PHOTO_URI] = uri.toString()
        savedStateHandle[KEY_STUDIO_VIDEO_URI] = null
    }

    fun setStudioVideo(uri: Uri) {
        _studioVideoUri.value = uri
        _studioPhotoUri.value = null
        savedStateHandle[KEY_STUDIO_VIDEO_URI] = uri.toString()
        savedStateHandle[KEY_STUDIO_PHOTO_URI] = null
    }

    fun updateEditorAdjustments(transform: (PhotoAdjustments) -> PhotoAdjustments) {
        _editorAdjustState.update { state ->
            val next = transform(state.adjustments)
            if (next == state.adjustments) state
            else state.copy(
                adjustments = next,
                undoStack = (state.undoStack + state.adjustments).takeLast(30),
                redoStack = emptyList()
            )
        }
    }

    fun editorUndo() {
        _editorAdjustState.update { state ->
            val prev = state.undoStack.lastOrNull() ?: return@update state
            state.copy(
                adjustments = prev,
                undoStack = state.undoStack.dropLast(1),
                redoStack = state.redoStack + state.adjustments
            )
        }
    }

    fun editorRedo() {
        _editorAdjustState.update { state ->
            val next = state.redoStack.lastOrNull() ?: return@update state
            state.copy(
                adjustments = next,
                undoStack = state.undoStack + state.adjustments,
                redoStack = state.redoStack.dropLast(1)
            )
        }
    }

    fun editorResetAdjustments() {
        updateEditorAdjustments { PhotoAdjustments() }
    }

    fun restoreHistoryEntry(entry: EditHistoryEntry) {
        _editorAdjustState.update { state ->
            state.copy(
                adjustments = entry.adjustments,
                undoStack = (state.undoStack + state.adjustments).takeLast(30),
                redoStack = emptyList()
            )
        }
        postMessage("Riwayat dipulihkan: ${entry.label}")
    }

    fun saveCurrentProject(name: String, primaryLutId: String?) {
        val st = _editorAdjustState.value
        val photoUriStr = _studioPhotoUri.value?.toString()
        val scene = _studioSampleScene.value
        val intensity = _studioIntensity.value
        viewModelScope.launch {
            runCatching {
                projectRepository.saveProject(
                    existingId = st.activeProjectId,
                    name = name,
                    photoUri = photoUriStr,
                    sampleScene = scene,
                    lutId = primaryLutId,
                    lutIntensity = intensity,
                    adjustments = st.adjustments,
                    history = st.history
                )
            }.fold(
                onSuccess = { saved ->
                    _editorAdjustState.update {
                        it.copy(
                            activeProjectId = saved.id,
                            activeProjectName = saved.name,
                            history = saved.history
                        )
                    }
                    postMessage("Proyek \"${saved.name}\" tersimpan.")
                },
                onFailure = { err ->
                    postMessage("Gagal menyimpan proyek: ${err.message}")
                }
            )
        }
    }

    fun openProject(project: EditProject) {
        _studioSampleScene.value = project.sampleScene
        _studioPhotoUri.value = project.photoUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        _studioVideoUri.value = null
        _studioIntensity.value = project.lutIntensity
        if (!project.lutId.isNullOrBlank()) {
            _studioSelectedLutIds.value = listOf(project.lutId)
        }
        _editorAdjustState.value = EditorAdjustState(
            adjustments = project.adjustments,
            history = project.history,
            activeProjectId = project.id,
            activeProjectName = project.name
        )
    }

    fun renameProject(id: String, newName: String) {
        viewModelScope.launch {
            projectRepository.renameProject(id, newName)
            _editorAdjustState.update { st ->
                if (st.activeProjectId == id) st.copy(activeProjectName = newName.trim()) else st
            }
            postMessage("Nama proyek diperbarui.")
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(id)
            _editorAdjustState.update { st ->
                if (st.activeProjectId == id) st.copy(activeProjectId = null, activeProjectName = null) else st
            }
            postMessage("Proyek dihapus.")
        }
    }

    fun saveEditorAsCubeLut(
        name: String,
        category: LutCategory,
        gridSize: Int,
        baseLutItem: LutItem?,
        intensity: Float
    ) {
        viewModelScope.launch {
            _editorAdjustState.update { it.copy(isSavingLut = true) }
            runCatching {
                val baseCube = baseLutItem?.let { repository.getCubeLut(it) }
                val baked = ColorAdjustmentEngine.bakeToCubeLut(
                    baseLut = baseCube,
                    baseIntensity = intensity / 100f,
                    adjustments = _editorAdjustState.value.adjustments,
                    gridSize = gridSize,
                    title = name
                )
                repository.saveBakedCubeLut(
                    name = name,
                    category = category,
                    cubeLut = baked,
                    previewSample = _studioSampleScene.value
                ).getOrThrow()
            }.fold(
                onSuccess = { saved ->
                    postMessage("LUT \"${saved.name}\" (${saved.gridSize}³) disimpan ke Koleksi & Download/LutStudio/")
                },
                onFailure = { err ->
                    postMessage("Gagal membuat .cube: ${err.message}")
                }
            )
            _editorAdjustState.update { it.copy(isSavingLut = false) }
        }
    }

    fun saveMultiLutCollage(context: Context, collage: Bitmap, lutNames: List<String>) {
        viewModelScope.launch {
            val baseName = "LutStudio_Compare_${lutNames.size}"
            val res = PhotoExportManager.saveExportToGallery(
                context = context,
                baseName = baseName,
                bitmap = collage,
                options = PhotoExportOptions(
                    format = com.example.data.io.PhotoExportFormat.JPEG,
                    quality = 94
                )
            )
            collage.recycle()
            res.fold(
                onSuccess = {
                    postMessage("Kolase perbandingan (${lutNames.size} LUT) disimpan ke Pictures/LutStudio/")
                },
                onFailure = { err ->
                    postMessage("Gagal menyimpan kolase: ${err.message}")
                }
            )
        }
    }

    // Reference Gallery (3.6)
    fun importReferencePhoto(uri: Uri, name: String, album: String, tags: List<String>) {
        viewModelScope.launch {
            referenceRepository.importReference(uri, name, album, tags).fold(
                onSuccess = { ref -> postMessage("Referensi \"${ref.name}\" disimpan dengan 5 warna dominan.") },
                onFailure = { err -> postMessage("Gagal impor referensi: ${err.message}") }
            )
        }
    }

    fun deleteReferencePhoto(item: ReferencePhoto) {
        viewModelScope.launch {
            referenceRepository.deleteReference(item)
            postMessage("Referensi \"${item.name}\" dihapus.")
        }
    }

    suspend fun loadReferenceBitmap(item: ReferencePhoto, maxEdge: Int = 720): Bitmap? =
        referenceRepository.loadReferenceBitmap(item, maxEdge)

    fun openColorMatchWithReference(item: ReferencePhoto) {
        _studioVideoUri.value = null
        _pendingColorMatchRef.value = item
    }

    fun consumePendingColorMatchRef() {
        _pendingColorMatchRef.value = null
    }

    // Save generated CubeLut from Preset Remix (3.7) or Smart Color Match (3.8)
    fun saveGeneratedCubeLut(
        name: String,
        category: LutCategory,
        cube: CubeLut,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.saveBakedCubeLut(
                name = name,
                category = category,
                cubeLut = cube,
                previewSample = _studioSampleScene.value
            ).fold(
                onSuccess = { saved ->
                    val suffix = if (note.isNotBlank()) " · $note" else ""
                    postMessage("LUT \"${saved.name}\" (${saved.gridSize}³) disimpan$suffix")
                },
                onFailure = { err ->
                    postMessage("Gagal menyimpan .cube: ${err.message}")
                }
            )
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _editorAdjustState.update { it.copy(isExporting = false) }
        postMessage("Ekspor dibatalkan.")
    }

    fun exportEditorPhoto(
        context: Context,
        photoUri: Uri?,
        sampleScene: SampleScene,
        item: LutItem?,
        intensity: Int,
        options: PhotoExportOptions,
        shareAfter: Boolean,
        chooserTitle: String,
        onFinished: () -> Unit = {}
    ) {
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _editorAdjustState.update { it.copy(isExporting = true) }
            var decoded: Bitmap? = null
            var rendered: Bitmap? = null
            try {
                val maxEdge = options.resolution.maxLongEdgePx
                decoded = if (photoUri != null) {
                    PhotoExportManager.decodeSafeBitmap(context, photoUri, maxEdge)
                } else {
                    previewEngine.loadSampleBitmap(sampleScene, maxWidth = minOf(maxEdge, 1920))
                }
                val src = decoded ?: throw IllegalStateException("Gagal memuat foto sumber.")
                val cube = item?.let { repository.getCubeLut(it) }
                rendered = ColorAdjustmentEngine.renderPhoto(
                    source = src,
                    lut = cube,
                    lutIntensity = intensity / 100f,
                    adjustments = _editorAdjustState.value.adjustments,
                    applyWatermark = options.includeWatermark
                )
                val baseName = "${item?.name ?: "lutstudio_edit"}_${options.resolution.labelEn}"
                if (shareAfter) {
                    val res = PhotoExportManager.shareExportViaSheet(
                        context = context,
                        baseName = baseName,
                        bitmap = rendered,
                        options = options,
                        chooserTitle = chooserTitle
                    )
                    if (res.isFailure) {
                        postMessage("Gagal membagikan foto: ${res.exceptionOrNull()?.message}")
                    }
                } else {
                    val res = PhotoExportManager.saveExportToGallery(
                        context = context,
                        baseName = baseName,
                        bitmap = rendered,
                        options = options
                    )
                    res.fold(
                        onSuccess = {
                            postMessage("Foto ${options.format.label} (${rendered.width}×${rendered.height}) disimpan ke Pictures/LutStudio/")
                        },
                        onFailure = { err ->
                            postMessage("Gagal ekspor foto: ${err.message}")
                        }
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                postMessage("Gagal ekspor: ${e.message}")
            } finally {
                // Recycle temporary high-res bitmaps cleanly to prevent OOM
                if (rendered != null && rendered !== decoded && !rendered.isRecycled) rendered.recycle()
                if (decoded != null && photoUri != null && !decoded.isRecycled) decoded.recycle()
                _editorAdjustState.update { it.copy(isExporting = false) }
                exportJob = null
                onFinished()
            }
        }
    }

    fun exportStudioPhoto(context: Context, sourceBitmap: Bitmap, item: LutItem, intensity: Int) {
        viewModelScope.launch {
            val cube = repository.getCubeLut(item)
            val graded = previewEngine.applyLutToBitmap(sourceBitmap, cube, intensity / 100f)
            val fileName = SafeFileManager.sanitizeFileName("${item.name}_graded", ".jpg")
            val res = SafeFileManager.savePhotoToPictures(context, fileName, graded)
            res.fold(
                onSuccess = { postMessage("Foto hasil grading disimpan ke Pictures/LutStudio/") },
                onFailure = { postMessage("Gagal menyimpan foto: ${it.message}") }
            )
        }
    }

    suspend fun loadUserBitmap(context: Context, uri: Uri, maxWidth: Int = 1080): Bitmap? =
        PhotoExportManager.decodeSafeBitmap(context, uri, maxWidth)

    // Racik LUT (Creator) with Undo / Redo
    fun updateCreatorRecipe(transform: (LutRecipe) -> LutRecipe) {
        _creatorState.update { state ->
            val next = transform(state.recipe)
            if (next == state.recipe) state
            else state.copy(
                recipe = next,
                undoStack = (state.undoStack + state.recipe).takeLast(30),
                redoStack = emptyList()
            )
        }
    }

    fun creatorUndo() {
        _creatorState.update { state ->
            val prev = state.undoStack.lastOrNull() ?: return@update state
            state.copy(
                recipe = prev,
                undoStack = state.undoStack.dropLast(1),
                redoStack = state.redoStack + state.recipe
            )
        }
    }

    fun creatorRedo() {
        _creatorState.update { state ->
            val next = state.redoStack.lastOrNull() ?: return@update state
            state.copy(
                recipe = next,
                undoStack = state.undoStack + state.recipe,
                redoStack = state.redoStack.dropLast(1)
            )
        }
    }

    fun creatorReset() {
        updateCreatorRecipe { LutRecipe() }
    }

    fun setCreatorName(name: String) {
        _creatorState.update { it.copy(lutName = name) }
    }

    fun setCreatorCategory(cat: LutCategory) {
        _creatorState.update { it.copy(category = cat) }
    }

    fun setCreatorSampleScene(scene: SampleScene) {
        _creatorState.update { it.copy(sampleScene = scene) }
    }

    fun saveCreatorLut() {
        val st = _creatorState.value
        val name = st.lutName.trim()
        if (name.isEmpty()) {
            postMessage("Masukkan nama LUT terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _creatorState.update { it.copy(isSaving = true) }
            val res = repository.saveCraftedLut(name, st.category, st.recipe, gridSize = 33)
            _creatorState.update { it.copy(isSaving = false) }
            res.fold(
                onSuccess = { postMessage("LUT \"$name\" disimpan (.cube 33³) & masuk ke Koleksi.") },
                onFailure = { postMessage("Gagal menyimpan racikan: ${it.message}") }
            )
        }
    }

    // Preferences
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun toggleThemeMode() {
        val next = if (preferences.value.themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
        setThemeMode(next)
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsManager.setLanguage(lang) }
    }

    fun setGlassMode(mode: GlassEffectMode) {
        viewModelScope.launch { prefsManager.setGlassMode(mode) }
    }

    fun setReduceMotion(reduce: Boolean) {
        viewModelScope.launch { prefsManager.setReduceMotion(reduce) }
    }

    fun setHighQualityPreview(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setHighQualityPreview(enabled) }
    }

    fun setExportFolder(uri: String?, label: String) {
        viewModelScope.launch { prefsManager.setExportFolder(uri, label) }
    }

    fun setOnboardingDone() {
        viewModelScope.launch { prefsManager.setOnboardingDone(true) }
    }

    fun markSplashIntroSeen() {
        viewModelScope.launch { prefsManager.setSplashIntroSeen(true) }
    }

    fun clearPreviewCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = previewEngine.clearDiskAndMemoryCache()
            _cacheSizeBytes.value = previewEngine.getCacheSizeBytes()
            val kb = (freed / 1024L).coerceAtLeast(0L)
            postMessage("Cache dibersihkan (${kb} KB).")
        }
    }

    // Admin panel (volatile in-memory session + throttling + optional Google Auth cloud sync)
    fun verifyAdminCode(input: String): Boolean {
        val now = System.currentTimeMillis()
        val current = _adminSession.value
        if (now < current.lockoutUntilMillis) {
            val waitSec = ((current.lockoutUntilMillis - now) / 1000L).coerceAtLeast(1L)
            _adminSession.update { it.copy(errorText = "Terlalu banyak percobaan. Tunggu $waitSec detik.") }
            return false
        }
        return if (input.trim() == "S") {
            _adminSession.update {
                it.copy(
                    isUnlocked = true,
                    failedAttempts = 0,
                    errorText = null,
                    cloudUserEmail = cloudRepository.currentUser?.email
                )
            }
            true
        } else {
            val attempts = current.failedAttempts + 1
            val lockUntil = if (attempts >= 5) now + 30_000L else 0L
            _adminSession.update {
                it.copy(
                    failedAttempts = attempts,
                    lockoutUntilMillis = lockUntil,
                    errorText = if (lockUntil > 0) "Batas 5 percobaan tercapai. Tunggu 30 detik."
                    else "Kode admin salah ($attempts/5)."
                )
            }
            false
        }
    }

    fun clearAdminError() {
        _adminSession.update { it.copy(errorText = null) }
    }

    fun lockAdminSession() {
        _adminSession.update { it.copy(isUnlocked = false, errorText = null) }
    }

    fun adminSaveLut(draft: com.example.ui.screens.AdminLutDraft) {
        viewModelScope.launch {
            val tags = draft.tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val res = repository.saveAdminLut(
                name = draft.name,
                description = draft.description,
                category = draft.category,
                tags = tags,
                author = draft.author,
                license = draft.license,
                inputProfile = draft.inputProfile,
                recommendedIntensity = draft.recommendedIntensity,
                previewSample = draft.sample,
                cubeBytes = draft.cubeBytes,
                cubeFileName = draft.cubeFileName,
                previewUri = draft.previewUri,
                publishToCloud = draft.publishToCloud,
                existingId = draft.existingId
            )
            res.fold(
                onSuccess = { msg -> postMessage(msg) },
                onFailure = { err -> postMessage("Gagal menyimpan LUT: ${err.message}") }
            )
        }
    }

    fun adminPublishToCloud(item: LutItem) {
        viewModelScope.launch {
            val res = repository.publishExistingLutToCloud(item)
            res.fold(
                onSuccess = { msg -> postMessage(msg) },
                onFailure = { err -> postMessage("Gagal menerbitkan ke Cloud: ${err.message}") }
            )
        }
    }

    fun adminToggleHidden(item: LutItem) {
        viewModelScope.launch {
            val targetHidden = !item.isHidden
            val res = repository.setHidden(item.id, targetHidden)
            res.fold(
                onSuccess = {
                    postMessage(
                        if (targetHidden) "${item.name} disembunyikan."
                        else "${item.name} ditampilkan kembali."
                    )
                },
                onFailure = { err ->
                    postMessage("Status lokal diubah, namun gagal sinkron ke Cloud: ${err.message}")
                }
            )
        }
    }

    fun adminDeleteLut(item: LutItem) {
        viewModelScope.launch {
            val res = repository.deleteLut(item.id)
            res.fold(
                onSuccess = { postMessage("${item.name} dihapus.") },
                onFailure = { err -> postMessage("Dihapus lokal, gagal hapus di Cloud: ${err.message}") }
            )
        }
    }

    fun signInAdminGoogle(uiContext: Context) {
        cloudRepository.launchGoogleSignIn(
            uiContext = uiContext,
            scope = viewModelScope,
            onSuccess = { user ->
                _adminSession.update { it.copy(cloudUserEmail = user.email) }
                postMessage("Login Google Admin berhasil: ${user.email}")
                startCloudListeners()
            },
            onError = { err -> postMessage(err) },
            onCancelled = { postMessage("Login Google dibatalkan.") }
        )
    }

    fun signOutAdminGoogle(uiContext: Context) {
        cloudRepository.signOut(uiContext, viewModelScope) {
            _adminSession.update { it.copy(cloudUserEmail = null) }
            postMessage("Keluar dari akun Google Admin.")
            adminSyncJob?.cancel()
            startCloudListeners()
        }
    }

    suspend fun loadCubeLut(item: LutItem): CubeLut = repository.getCubeLut(item)

    fun refreshCacheSize() {
        _cacheSizeBytes.value = previewEngine.getCacheSizeBytes()
    }

    companion object {
        private const val KEY_STUDIO_LUTS = "studio_luts"
        private const val KEY_STUDIO_INTENSITY = "studio_intensity"
        private const val KEY_STUDIO_SCENE = "studio_scene"
        private const val KEY_STUDIO_PHOTO_URI = "studio_photo_uri"
        private const val KEY_STUDIO_VIDEO_URI = "studio_video_uri"

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                    extras: CreationExtras
                ): T {
                    return MainViewModel(container, extras.createSavedStateHandle()) as T
                }
            }
    }
}
