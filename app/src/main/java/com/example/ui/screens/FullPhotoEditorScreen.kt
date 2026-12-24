package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.io.PhotoExportOptions
import com.example.data.preview.LutPreviewEngine
import com.example.data.repository.ReferencePhoto
import com.example.domain.editor.BlemishSpot
import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.ExtendedEditProcessor
import com.example.domain.editor.FullPhotoEditState
import com.example.domain.editor.LutAnalysisReport
import com.example.domain.editor.MaskType
import com.example.domain.editor.OverlayLayer
import com.example.domain.editor.OverlayLayerType
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.editor.SkinToneProtector
import com.example.domain.editor.SmartLutAnalyzer
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.ui.components.CropToolPanel
import com.example.ui.components.DetailToolPanel
import com.example.ui.components.EffectsToolPanel
import com.example.ui.components.ElementsToolPanel
import com.example.ui.components.GlassSurface
import com.example.ui.components.GradingToolPanel
import com.example.ui.components.LightToolPanel
import com.example.ui.components.LutToolPanel
import com.example.ui.components.MaskingToolPanel
import com.example.ui.components.MoreToolPanel
import com.example.ui.components.MultiLutCompareDialog
import com.example.ui.components.PhotoEditNavigationBar
import com.example.ui.components.PhotoEditTab
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.ReferenceGalleryDialog
import com.example.ui.components.RetouchToolPanel
import com.example.ui.components.SaveCustomLutDialog
import com.example.ui.components.SmartColorMatchDialog
import com.example.ui.components.SmartLutAnalyzerSheet
import com.example.ui.components.ColorToolPanel
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Full non-destructive Photo Editor driven by the 2-row PhotoEditNavigationBar (11 tabs).
 * Keeps preview completely untinted, processes all grading/effects/crop/layers off main thread,
 * and adapts seamlessly to portrait phones, foldables, and landscape/tablet side-pane layouts.
 */
@Composable
fun FullPhotoEditorScreen(
    allLuts: List<LutItem>,
    selectedLutIds: List<String>,
    intensity: Float,
    pickedPhotoUri: Uri?,
    references: List<ReferencePhoto>,
    isIndonesian: Boolean,
    isExporting: Boolean,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    loadUserBitmap: suspend (Uri, Int) -> Bitmap?,
    loadReferenceBitmap: suspend (ReferencePhoto) -> Bitmap?,
    onPhotoPicked: (Uri) -> Unit,
    onImportLutUri: (Uri) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onApplyLutItem: (LutItem) -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onOpenLutDetail: (String) -> Unit,
    onSyncAdjustmentsToVm: (PhotoAdjustments) -> Unit,
    onSaveGeneratedLut: (String, LutCategory, CubeLut) -> Unit,
    onImportReference: (Uri, String, String, List<String>) -> Unit,
    onDeleteReference: (ReferencePhoto) -> Unit,
    onSaveCollage: (Bitmap, List<String>) -> Unit,
    onExportPhoto: (PhotoExportOptions, Boolean, LutItem?) -> Unit,
    onCancelExport: () -> Unit,
    onSaveCustomLut: (String, LutCategory, Int, LutItem?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkMode.current

    var editState by remember { mutableStateOf(FullPhotoEditState()) }
    var undoStack by remember { mutableStateOf<List<FullPhotoEditState>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<FullPhotoEditState>>(emptyList()) }

    var activeTabName by rememberSaveable { mutableStateOf(PhotoEditTab.CAHAYA.name) }
    val activeTab = remember(activeTabName) { PhotoEditTab.valueOf(activeTabName) }
    var activeToolId by rememberSaveable { mutableStateOf<String?>("exposure") }
    var selectedCategory by remember { mutableStateOf<LutCategory?>(null) }
    var selectedLayerId by remember { mutableStateOf<String?>(null) }
    var showOriginal by remember { mutableStateOf(false) }

    // Modals
    var showExportSheet by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var showRefGallery by remember { mutableStateOf(false) }
    var showColorMatch by remember { mutableStateOf(false) }
    var showSaveLutDialog by remember { mutableStateOf(false) }
    var activeColorMatchRef by remember { mutableStateOf<ReferencePhoto?>(null) }
    var activeColorMatchRefBmp by remember { mutableStateOf<Bitmap?>(null) }
    var analyzerReport by remember { mutableStateOf<LutAnalysisReport?>(null) }

    val elementBitmaps = remember { mutableStateMapOf<String, Bitmap>() }

    val updateEdit: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit = { transform ->
        val next = transform(editState)
        if (next != editState) {
            undoStack = (undoStack + editState).takeLast(24)
            redoStack = emptyList()
            editState = next
            onSyncAdjustmentsToVm(next.adjustments)
        }
    }

    val activeLut = remember(allLuts, selectedLutIds) {
        selectedLutIds.firstOrNull()?.let { id -> allLuts.find { it.id == id } }
    }

    // Load proxy source bitmap (picked photo or crisp built-in portrait sample)
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }

    LaunchedEffect(pickedPhotoUri) {
        baseBitmap = withContext(Dispatchers.IO) {
            if (pickedPhotoUri != null) {
                runCatching { loadUserBitmap(pickedPhotoUri, 1080) }.getOrNull()
            } else {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_portrait, opts)
                }.getOrNull()
            }
        }
    }

    // Re-render non-destructive pipeline off main thread whenever state/LUT/intensity changes
    LaunchedEffect(baseBitmap, editState, activeLut?.id, intensity, elementBitmaps.size) {
        val src = baseBitmap ?: return@LaunchedEffect
        isRendering = true
        delay(24)
        val result = withContext(Dispatchers.Default) {
            runCatching {
                val cropped = ExtendedEditProcessor.applyTransformCrop(src, editState.crop)
                val activeCube = if (activeLut != null && intensity > 0.5f) lutProvider(activeLut) else null
                val graded = ColorAdjustmentEngine.renderPhoto(
                    source = cropped,
                    lut = activeCube,
                    lutIntensity = intensity / 100f,
                    adjustments = editState.adjustments,
                    applyWatermark = false
                )
                val protected = if (editState.skinGuardEnabled || editState.showSkinMask) {
                    SkinToneProtector.applyProtection(
                        original = cropped,
                        graded = graded,
                        strength = editState.skinGuardStrength,
                        showMask = editState.showSkinMask
                    )
                } else graded
                val detailed = ExtendedEditProcessor.applyDetailEffectsRetouchMask(
                    protected,
                    editState.detail,
                    editState.retouch,
                    editState.mask
                )
                ExtendedEditProcessor.applyOverlaysAndFrame(
                    detailed,
                    editState.frameStyle,
                    editState.layers,
                    editState.showWatermark,
                    elementBitmaps.toMap()
                )
            }.getOrDefault(src)
        }
        renderedBitmap = result
        isRendering = false
    }

    // Pickers (zero-permission Android Photo Picker + SAF for .cube / HALD .png)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhotoPicked(uri)
    }
    val elementPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { runCatching { loadUserBitmap(uri, 720) }.getOrNull() }
                if (bmp != null) {
                    val id = UUID.randomUUID().toString()
                    elementBitmaps[id] = bmp
                    val layer = OverlayLayer(
                        id = id,
                        type = OverlayLayerType.IMAGE_ELEMENT,
                        label = "PNG Element",
                        imageUri = uri,
                        x = 0.5f,
                        y = 0.5f
                    )
                    updateEdit { it.copy(layers = it.layers + layer) }
                    selectedLayerId = id
                }
            }
        }
    }
    val lutImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportLutUri(uri)
    }

    val toolPanelContent: @Composable () -> Unit = {
        when (activeTab) {
            PhotoEditTab.POTONG -> CropToolPanel(editState, isIndonesian, updateEdit)
            PhotoEditTab.CAHAYA -> LightToolPanel(
                state = editState,
                selectedToolId = activeToolId,
                isIndonesian = isIndonesian,
                onAutoEnhance = {
                    val src = baseBitmap ?: return@LightToolPanel
                    scope.launch {
                        val enhanced = withContext(Dispatchers.Default) {
                            ExtendedEditProcessor.computeAutoEnhance(src, editState.adjustments)
                        }
                        updateEdit { it.copy(adjustments = enhanced) }
                    }
                },
                onUpdate = updateEdit
            )
            PhotoEditTab.WARNA -> ColorToolPanel(editState, activeToolId, isIndonesian, updateEdit)
            PhotoEditTab.GRADING -> GradingToolPanel(editState, activeToolId, isIndonesian, updateEdit)
            PhotoEditTab.DETAIL -> DetailToolPanel(editState, activeToolId, updateEdit)
            PhotoEditTab.EFEK -> EffectsToolPanel(editState, activeToolId, updateEdit)
            PhotoEditTab.LUT -> LutToolPanel(
                sourceBitmap = baseBitmap,
                sourceKey = pickedPhotoUri?.toString() ?: "sample_portrait",
                allLuts = allLuts,
                selectedLutIds = selectedLutIds,
                selectedCategory = selectedCategory,
                intensity = intensity,
                state = editState,
                selectedToolId = activeToolId,
                isIndonesian = isIndonesian,
                lutProvider = lutProvider,
                onCategorySelect = { selectedCategory = it },
                onApplyLut = onApplyLutItem,
                onInspectLut = { onOpenLutDetail(it.id) },
                onIntensityChange = onIntensityChange,
                onImportLut = { lutImporter.launch(arrayOf("*/*")) },
                onUpdate = updateEdit
            )
            PhotoEditTab.RETOUCH -> RetouchToolPanel(editState, isIndonesian, updateEdit)
            PhotoEditTab.MASKING -> MaskingToolPanel(editState, isIndonesian, updateEdit)
            PhotoEditTab.ELEMEN -> ElementsToolPanel(
                state = editState,
                selectedLayerId = selectedLayerId,
                isIndonesian = isIndonesian,
                onImportPngElement = {
                    elementPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onSelectLayer = { selectedLayerId = it },
                onUpdate = updateEdit
            )
            PhotoEditTab.LAINNYA -> MoreToolPanel(
                state = editState,
                isIndonesian = isIndonesian,
                onOpenAnalyzer = {
                    val src = baseBitmap ?: return@MoreToolPanel
                    val targetLut = activeLut ?: allLuts.firstOrNull { !it.isHidden } ?: return@MoreToolPanel
                    scope.launch {
                        analyzerReport = withContext(Dispatchers.Default) {
                            val cube = lutProvider(targetLut)
                            val gradedBmp = previewEngine.applyLutToBitmap(src, cube, intensity / 100f)
                            val alternatives = allLuts.filter { it.id != targetLut.id && !it.isHidden }.take(3)
                            SmartLutAnalyzer.analyze(
                                source = src,
                                graded = gradedBmp,
                                targetLut = targetLut,
                                candidateAlternatives = alternatives
                            )
                        }
                    }
                },
                onOpenCompare = { showCompareDialog = true },
                onOpenColorMatch = {
                    if (references.isEmpty()) {
                        showRefGallery = true
                    } else {
                        val ref = references.first()
                        activeColorMatchRef = ref
                        scope.launch {
                            activeColorMatchRefBmp = loadReferenceBitmap(ref)
                            showColorMatch = true
                        }
                    }
                },
                onOpenSaveLut = { showSaveLutDialog = true },
                onUpdate = updateEdit
            )
        }
    }

    val previewArea: @Composable (Modifier) -> Unit = { mod ->
        val displayBmp = if (showOriginal) baseBitmap else (renderedBitmap ?: baseBitmap)
        Box(
            modifier = mod
                .clip(RoundedCornerShape(24.dp))
                .background(if (isDark) Color(0xFF0E1117) else Color(0xFFEBEEF5))
                .pointerInput(activeTab, editState.retouch.blemishModeActive, editState.mask.type, selectedLayerId) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        when {
                            activeTab == PhotoEditTab.RETOUCH && editState.retouch.blemishModeActive -> {
                                updateEdit {
                                    it.copy(retouch = it.retouch.copy(spots = it.retouch.spots + BlemishSpot(nx, ny)))
                                }
                            }
                            activeTab == PhotoEditTab.MASKING && editState.mask.type != MaskType.NONE -> {
                                updateEdit {
                                    it.copy(mask = it.mask.copy(centerX = nx, centerY = ny))
                                }
                            }
                            activeTab == PhotoEditTab.ELEMEN && selectedLayerId != null -> {
                                updateEdit { st ->
                                    st.copy(layers = st.layers.map { if (it.id == selectedLayerId) it.copy(x = nx, y = ny) else it })
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (displayBmp != null) {
                Image(
                    bitmap = displayBmp.asImageBitmap(),
                    contentDescription = if (isIndonesian) "Pratinjau foto" else "Photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(color = LabBlue)
            }

            if (isRendering) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showOriginal,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.65f)) {
                    Text(
                        text = if (isIndonesian) "ASLI" else "ORIGINAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscapeSplit = maxWidth >= 600.dp && maxWidth > maxHeight

        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("photo_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            val prev = undoStack.lastOrNull() ?: return@IconButton
                            redoStack = (redoStack + editState).takeLast(24)
                            undoStack = undoStack.dropLast(1)
                            editState = prev
                            onSyncAdjustmentsToVm(prev.adjustments)
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            val next = redoStack.lastOrNull() ?: return@IconButton
                            undoStack = (undoStack + editState).takeLast(24)
                            redoStack = redoStack.dropLast(1)
                            editState = next
                            onSyncAdjustmentsToVm(next.adjustments)
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showOriginal = !showOriginal }) {
                        Icon(
                            Icons.Rounded.Compare,
                            contentDescription = "Before/After",
                            tint = if (showOriginal) LabBlue else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Pick Photo")
                    }
                    IconButton(
                        enabled = editState.hasAnyEdits,
                        onClick = {
                            undoStack = (undoStack + editState).takeLast(24)
                            editState = FullPhotoEditState()
                            onSyncAdjustmentsToVm(PhotoAdjustments())
                        }
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset")
                    }
                    IconButton(
                        onClick = { showExportSheet = true },
                        modifier = Modifier.testTag("photo_editor_export")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export", tint = LabBlue)
                    }
                }
            }

            if (isLandscapeSplit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    previewArea(Modifier.weight(1.15f).fillMaxHeight())
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                toolPanelContent()
                            }
                        }
                        PhotoEditNavigationBar(
                            selectedTab = activeTab,
                            selectedToolId = activeToolId,
                            isIndonesian = isIndonesian,
                            onSelectTab = {
                                activeTabName = it.name
                                activeToolId = it.tools.firstOrNull()?.id
                            },
                            onSelectTool = { activeToolId = it.id }
                        )
                    }
                }
            } else {
                previewArea(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(6.dp))

                // Contextual tool panel above the 2-row navigation bar
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .padding(horizontal = 10.dp),
                    shape = RoundedCornerShape(24.dp),
                    alpha = 0.88f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        toolPanelContent()
                    }
                }

                // 2-row Photo Edit Navigation bar (Potong -> Lainnya)
                PhotoEditNavigationBar(
                    selectedTab = activeTab,
                    selectedToolId = activeToolId,
                    isIndonesian = isIndonesian,
                    onSelectTab = {
                        activeTabName = it.name
                        activeToolId = it.tools.firstOrNull()?.id
                    },
                    onSelectTool = { activeToolId = it.id }
                )
            }
        }
    }

    // Sheets & Dialogs
    if (showExportSheet) {
        ExportPhotoSheet(
            isIndonesian = isIndonesian,
            isExporting = isExporting,
            lutName = activeLut?.name,
            onDismiss = { showExportSheet = false },
            onExport = { options, shareAfter ->
                onExportPhoto(options, shareAfter, activeLut)
                showExportSheet = false
            },
            onCancelExport = onCancelExport
        )
    }

    analyzerReport?.let { report ->
        SmartLutAnalyzerSheet(
            report = report,
            isIndonesian = isIndonesian,
            onApplySuggestedIntensity = { suggested ->
                onIntensityChange(suggested.toFloat())
                analyzerReport = null
            },
            onPickAlternative = { alt ->
                onApplyLutItem(alt)
                analyzerReport = null
            },
            onDismiss = { analyzerReport = null }
        )
    }

    if (showCompareDialog) {
        MultiLutCompareDialog(
            sourceBitmap = baseBitmap,
            allLuts = allLuts.filter { !it.isHidden },
            initialSelectedIds = selectedLutIds,
            intensity = intensity,
            isIndonesian = isIndonesian,
            lutProvider = lutProvider,
            onApplyLut = {
                onApplyLutItem(it)
                showCompareDialog = false
            },
            onToggleFavorite = onToggleFavorite,
            onSaveCollage = onSaveCollage,
            onDismiss = { showCompareDialog = false }
        )
    }

    if (showRefGallery) {
        ReferenceGalleryDialog(
            references = references,
            activeEditorBitmap = baseBitmap,
            isIndonesian = isIndonesian,
            onImportReference = onImportReference,
            onDeleteReference = onDeleteReference,
            onSendToColorMatch = { ref ->
                showRefGallery = false
                activeColorMatchRef = ref
                scope.launch {
                    activeColorMatchRefBmp = loadReferenceBitmap(ref)
                    showColorMatch = true
                }
            },
            loadRefBitmap = loadReferenceBitmap,
            onDismiss = { showRefGallery = false }
        )
    }

    if (showColorMatch) {
        SmartColorMatchDialog(
            sourceBitmap = baseBitmap,
            reference = activeColorMatchRef,
            referenceBitmap = activeColorMatchRefBmp,
            isIndonesian = isIndonesian,
            onSaveMatchLut = { name, cube ->
                onSaveGeneratedLut(name, LutCategory.CINEMATIC, cube)
                showColorMatch = false
            },
            onPickReference = {
                showColorMatch = false
                showRefGallery = true
            },
            onDismiss = { showColorMatch = false }
        )
    }

    if (showSaveLutDialog) {
        SaveCustomLutDialog(
            initialName = activeLut?.name?.let { "$it Custom" } ?: "My Grade LUT",
            isIndonesian = isIndonesian,
            onDismiss = { showSaveLutDialog = false },
            onConfirm = { name, cat, size ->
                onSaveCustomLut(name, cat, size, activeLut)
                showSaveLutDialog = false
            }
        )
    }
}
