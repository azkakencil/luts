package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.io.PhotoExportOptions
import com.example.data.preview.HistogramData
import com.example.data.preview.LutPreviewEngine
import com.example.data.repository.EditHistoryEntry
import com.example.data.repository.ReferencePhoto
import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.LutAnalysisReport
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.editor.SkinToneProtector
import com.example.domain.editor.SmartLutAnalyzer
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.domain.model.SampleScene
import com.example.ui.EditorAdjustState
import com.example.ui.adaptive.LocalLutWindowInfo
import com.example.ui.components.BeforeAfterImageView
import com.example.ui.components.ColorWheelPad
import com.example.ui.components.EditHistorySheet
import com.example.ui.components.FilmStripPreview
import com.example.ui.components.GlassDropletSlider
import com.example.ui.components.HslMixerPanel
import com.example.ui.components.MultiLutCompareDialog
import com.example.ui.components.ReferenceGalleryDialog
import com.example.ui.components.SaveCustomLutDialog
import com.example.ui.components.SaveProjectDialog
import com.example.ui.components.SmartColorMatchDialog
import com.example.ui.components.SmartLutAnalyzerSheet
import com.example.ui.components.SplitToningPanel
import com.example.ui.components.ToneCurveEditor
import com.example.ui.gpu.GlVideoLutPreview
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditorToolTab(val labelId: String, val labelEn: String, val icon: ImageVector) {
    LUT("LUT", "LUT", Icons.Rounded.AutoAwesome),
    BASIC("Dasar", "Adjust", Icons.Rounded.Tune),
    EFFECTS("Efek", "Effects", Icons.Rounded.BlurOn),
    CURVES("Kurva", "Curves", Icons.Rounded.ShowChart),
    WHEELS("Roda", "Wheels", Icons.Rounded.Workspaces),
    HSL("HSL", "HSL", Icons.Rounded.Palette),
    SPLIT("Split", "Split", Icons.Rounded.Gradient);

    fun label(isIndonesian: Boolean): String = if (isIndonesian) labelId else labelEn
}

private enum class BasicParam(
    val labelId: String,
    val labelEn: String,
    val range: ClosedFloatingPointRange<Float>
) {
    EXPOSURE("Exposure", "Exposure", -2f..2f),
    CONTRAST("Kontras", "Contrast", -1f..1f),
    BRIGHTNESS("Kecerahan", "Brightness", -1f..1f),
    HIGHLIGHTS("Highlights", "Highlights", -1f..1f),
    SHADOWS("Shadows", "Shadows", -1f..1f),
    WHITES("Whites", "Whites", -1f..1f),
    BLACKS("Blacks", "Blacks", -1f..1f),
    TEMPERATURE("Suhu", "Temp", -1f..1f),
    TINT("Tint", "Tint", -1f..1f),
    SATURATION("Saturasi", "Saturation", -1f..1f),
    VIBRANCE("Vibrance", "Vibrance", -1f..1f),
    SHARPNESS("Tajam", "Sharpness", 0f..1f);

    fun read(adj: PhotoAdjustments): Float = when (this) {
        EXPOSURE -> adj.exposure
        CONTRAST -> adj.contrast
        BRIGHTNESS -> adj.brightness
        HIGHLIGHTS -> adj.highlights
        SHADOWS -> adj.shadows
        WHITES -> adj.whites
        BLACKS -> adj.blacks
        TEMPERATURE -> adj.temperature
        TINT -> adj.tint
        SATURATION -> adj.saturation
        VIBRANCE -> adj.vibrance
        SHARPNESS -> adj.sharpness
    }

    fun write(adj: PhotoAdjustments, value: Float): PhotoAdjustments = when (this) {
        EXPOSURE -> adj.copy(exposure = value)
        CONTRAST -> adj.copy(contrast = value)
        BRIGHTNESS -> adj.copy(brightness = value)
        HIGHLIGHTS -> adj.copy(highlights = value)
        SHADOWS -> adj.copy(shadows = value)
        WHITES -> adj.copy(whites = value)
        BLACKS -> adj.copy(blacks = value)
        TEMPERATURE -> adj.copy(temperature = value)
        TINT -> adj.copy(tint = value)
        SATURATION -> adj.copy(saturation = value)
        VIBRANCE -> adj.copy(vibrance = value)
        SHARPNESS -> adj.copy(sharpness = value)
    }

    fun format(value: Float): String = when (this) {
        EXPOSURE -> String.format("%+.2f", value)
        SHARPNESS -> "${(value * 100).roundToInt()}%"
        else -> "${(value * 100).roundToInt()}"
    }
}

private enum class EffectParam(val labelId: String, val labelEn: String) {
    VIGNETTE("Vignette", "Vignette"),
    GRAIN("Film Grain", "Film Grain"),
    FADE("Fade", "Fade");

    fun read(adj: PhotoAdjustments): Float = when (this) {
        VIGNETTE -> adj.vignette
        GRAIN -> adj.grain
        FADE -> adj.fade
    }

    fun write(adj: PhotoAdjustments, value: Float): PhotoAdjustments = when (this) {
        VIGNETTE -> adj.copy(vignette = value)
        GRAIN -> adj.copy(grain = value)
        FADE -> adj.copy(fade = value)
    }
}

private val StudioMatColor = Color(0xFFECEFF4)

/**
 * Canva-inspired professional photo color grading workspace:
 * - Slim monochrome top action bar (Project title, Undo/Redo/Reset, More menu, black Export pill)
 * - Dominant unobstructed center artboard surrounded by a clean neutral studio mat
 * - Subtle floating edge pills for Scene/Media, B/A split, 4-Way Compare, and RGB Histogram
 * - Collapsible contextual tool drawer with visual LUT thumbnails & single-slider precision editing
 * - Fixed Canva-style bottom icon dock sitting cleanly above the app navigation bar
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    allLuts: List<LutItem>,
    selectedLutIds: List<String>,
    intensity: Float,
    sampleScene: SampleScene,
    pickedPhotoUri: Uri?,
    pickedVideoUri: Uri?,
    editorState: EditorAdjustState,
    highQuality: Boolean,
    isIndonesian: Boolean,
    strings: LutStrings,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    loadUserBitmap: suspend (Uri, Int) -> Bitmap?,
    onSelectSampleScene: (SampleScene) -> Unit,
    onPhotoPicked: (Uri) -> Unit,
    onVideoPicked: (Uri) -> Unit,
    onImportLutUri: (Uri, String) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onToggleCompareLut: (String) -> Unit,
    onUpdateAdjustments: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    onUndoAdjustments: () -> Unit,
    onRedoAdjustments: () -> Unit,
    onResetAdjustments: () -> Unit,
    onSaveProject: (String, String?) -> Unit = { _, _ -> },
    onRestoreHistory: (EditHistoryEntry) -> Unit = {},
    onSaveCustomLut: (String, LutCategory, Int, LutItem?) -> Unit = { _, _, _, _ -> },
    onExportPhoto: (PhotoExportOptions, Boolean, LutItem?) -> Unit,
    onCancelExport: () -> Unit = {},
    onOpenCreator: () -> Unit,
    onOpenLutDetail: (String) -> Unit = {},
    onToggleFavorite: (LutItem) -> Unit = {},
    onSaveCollage: (Bitmap, List<String>) -> Unit = { _, _ -> },
    references: List<ReferencePhoto> = emptyList(),
    onImportReference: (Uri, String, String, List<String>) -> Unit = { _, _, _, _ -> },
    onDeleteReference: (ReferencePhoto) -> Unit = {},
    loadReferenceBitmap: suspend (ReferencePhoto) -> Bitmap? = { null },
    onSaveGeneratedLut: (String, LutCategory, CubeLut, String) -> Unit = { _, _, _, _ -> },
    pendingColorMatchRef: ReferencePhoto? = null,
    onConsumePendingColorMatchRef: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkMode.current
    val windowInfo = LocalLutWindowInfo.current
    val matColor = if (isDark) Color(0xFF0E1117) else StudioMatColor
    val barColor = if (isDark) Color(0xFF171B24) else Color.White
    val pillBg = if (isDark) Color(0xE61E2330) else Color(0xE6FFFFFF)
    val chipIdleBg = if (isDark) Color(0xFF232938) else Color(0xFFF3F5F8)
    val hairline = if (isDark) Color(0x22FFFFFF) else Color(0x140E1530)
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White

    val visibleLuts = remember(allLuts) { allLuts.filter { !it.isHidden } }
    val activeLuts = remember(visibleLuts, selectedLutIds) {
        val chosen = selectedLutIds.mapNotNull { id -> visibleLuts.find { it.id == id } }
        if (chosen.isNotEmpty()) chosen else listOfNotNull(visibleLuts.firstOrNull())
    }
    val primaryLut = activeLuts.firstOrNull()

    var activeToolTabName by rememberSaveable { mutableStateOf<String?>(EditorToolTab.LUT.name) }
    val activeToolTab = activeToolTabName?.let { n -> EditorToolTab.entries.find { it.name == n } }
    fun setActiveToolTab(tab: EditorToolTab?) {
        activeToolTabName = tab?.name
    }

    var selectedBasicParamName by rememberSaveable { mutableStateOf(BasicParam.EXPOSURE.name) }
    val selectedBasicParam = BasicParam.entries.find { it.name == selectedBasicParamName } ?: BasicParam.EXPOSURE
    fun setSelectedBasicParam(param: BasicParam) {
        selectedBasicParamName = param.name
    }

    var selectedEffectParamName by rememberSaveable { mutableStateOf(EffectParam.VIGNETTE.name) }
    val selectedEffectParam = EffectParam.entries.find { it.name == selectedEffectParamName } ?: EffectParam.VIGNETTE
    fun setSelectedEffectParam(param: EffectParam) {
        selectedEffectParamName = param.name
    }

    var filmStripCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val filmStripCategory = filmStripCategoryName?.let { n -> LutCategory.entries.find { it.name == n } }

    var compareMode by rememberSaveable { mutableStateOf(false) }
    var showMultiCompareDialog by remember { mutableStateOf(false) }
    var splitBeforeAfter by rememberSaveable { mutableStateOf(false) }
    var splitFraction by rememberSaveable { mutableFloatStateOf(0.5f) }
    var showHistogram by rememberSaveable { mutableStateOf(false) }
    var isHoldingOriginal by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSceneMenu by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showSaveLutDialog by remember { mutableStateOf(false) }
    var showSaveProjectDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    // Exclusive feature states (Analyzer, Skin Protection, Reference, Color Match)
    var skinProtectionEnabled by rememberSaveable { mutableStateOf(false) }
    var skinProtectionStrength by rememberSaveable { mutableFloatStateOf(0.7f) }
    var showSkinMask by rememberSaveable { mutableStateOf(false) }
    var analysisReport by remember { mutableStateOf<LutAnalysisReport?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var showReferenceDialog by remember { mutableStateOf(false) }
    var showColorMatchDialog by remember { mutableStateOf(false) }
    var activeReference by remember { mutableStateOf<ReferencePhoto?>(null) }
    var activeRefBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var proxyBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var primaryGraded by remember { mutableStateOf<Bitmap?>(null) }
    var primaryCube by remember { mutableStateOf<CubeLut?>(null) }
    var compareBitmaps by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var histogram by remember { mutableStateOf<HistogramData?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPhotoPicked(uri) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onVideoPicked(uri) }

    val cubePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var displayName = "lut.cube"
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) displayName = c.getString(idx)
                }
            }
            onImportLutUri(uri, displayName)
        }
    }

    val targetWidth = if (highQuality) 960 else 640

    LaunchedEffect(pickedPhotoUri, sampleScene, targetWidth) {
        if (pickedVideoUri == null) {
            val loaded = if (pickedPhotoUri != null) {
                loadUserBitmap(pickedPhotoUri, targetWidth)
            } else {
                previewEngine.loadSampleBitmap(sampleScene, targetWidth)
            }
            sourceBitmap = loaded
            proxyBitmap = loaded?.let { bmp ->
                withContext(Dispatchers.Default) {
                    if (bmp.isRecycled) null
                    else {
                        val maxEdge = 480
                        val longest = maxOf(bmp.width, bmp.height)
                        if (longest <= maxEdge) bmp
                        else {
                            val ratio = maxEdge.toFloat() / longest.toFloat()
                            val tw = (bmp.width * ratio).toInt().coerceAtLeast(1)
                            val th = (bmp.height * ratio).toInt().coerceAtLeast(1)
                            Bitmap.createScaledBitmap(bmp, tw, th, true)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(primaryLut?.id) {
        if (primaryLut != null) {
            primaryCube = lutProvider(primaryLut)
        }
    }

    LaunchedEffect(pendingColorMatchRef?.id) {
        if (pendingColorMatchRef != null) {
            activeReference = pendingColorMatchRef
            showColorMatchDialog = true
            onConsumePendingColorMatchRef()
        }
    }

    LaunchedEffect(activeReference?.id) {
        val ref = activeReference
        activeRefBitmap = if (ref != null) loadReferenceBitmap(ref) else null
    }

    LaunchedEffect(
        sourceBitmap,
        proxyBitmap,
        primaryLut?.id,
        intensity.roundToInt(),
        editorState.adjustments,
        compareMode,
        showHistogram,
        activeLuts,
        skinProtectionEnabled,
        (skinProtectionStrength * 100f).roundToInt(),
        showSkinMask
    ) {
        val src = sourceBitmap ?: return@LaunchedEffect
        val fastSrc = proxyBitmap ?: src
        if (pickedVideoUri != null || src.isRecycled) return@LaunchedEffect
        val useSkin = skinProtectionEnabled || showSkinMask
        val skinStr = if (skinProtectionEnabled) skinProtectionStrength else 0f
        val lutInt = intensity / 100f
        val adj = editorState.adjustments

        suspend fun renderFor(bitmap: Bitmap): Pair<CubeLut?, Bitmap?> {
            return withContext(Dispatchers.Default) {
                val c = primaryLut?.let { lutProvider(it) }
                if (bitmap.isRecycled) return@withContext c to null
                val rendered = ColorAdjustmentEngine.renderPhoto(
                    source = bitmap,
                    lut = c,
                    lutIntensity = lutInt,
                    adjustments = adj
                )
                val finalBmp = if (useSkin) {
                    SkinToneProtector.applyProtection(
                        original = bitmap,
                        graded = rendered,
                        strength = skinStr,
                        showMask = showSkinMask
                    )
                } else rendered
                c to finalBmp
            }
        }

        if (compareMode && activeLuts.size > 1) {
            val map = withContext(Dispatchers.Default) {
                val out = mutableMapOf<String, Bitmap>()
                for (l in activeLuts.take(4)) {
                    if (fastSrc.isRecycled) break
                    val cube = lutProvider(l)
                    val rendered = ColorAdjustmentEngine.renderPhoto(
                        source = fastSrc,
                        lut = cube,
                        lutIntensity = lutInt,
                        adjustments = adj
                    )
                    out[l.id] = if (useSkin) {
                        SkinToneProtector.applyProtection(
                            original = fastSrc,
                            graded = rendered,
                            strength = skinStr,
                            showMask = showSkinMask
                        )
                    } else rendered
                }
                out
            }
            compareBitmaps = map
            primaryGraded = map[primaryLut?.id] ?: map.values.firstOrNull()
        } else {
            // Fast low-res proxy pass for instant feedback while dragging sliders
            if (fastSrc !== src && !fastSrc.isRecycled) {
                val (fastCube, fastGraded) = renderFor(fastSrc)
                primaryCube = fastCube
                if (fastGraded != null) primaryGraded = fastGraded
            }
            // Crisp full-resolution settle pass once scrubbing pauses briefly
            delay(if (fastSrc !== src) 120L else 24L)
            if (src.isRecycled) return@LaunchedEffect
            val (cube, graded) = renderFor(src)
            primaryCube = cube
            if (graded != null) primaryGraded = graded
        }
        if (showHistogram) {
            val targetBmp = primaryGraded
            if (targetBmp != null && !targetBmp.isRecycled) {
                histogram = withContext(Dispatchers.Default) {
                    previewEngine.computeHistogram(targetBmp)
                }
            }
        }
    }

    val headerBar: @Composable () -> Unit = {
        Surface(
            color = barColor,
            shadowElevation = if (isDark) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                // Undo / Redo / Reset (left group)
                IconButton(
                    onClick = onUndoAdjustments,
                    enabled = editorState.undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = strings.undo,
                        tint = if (editorState.undoStack.isNotEmpty()) inkPrimary else inkSecondary.copy(alpha = 0.30f)
                    )
                }
                IconButton(
                    onClick = onRedoAdjustments,
                    enabled = editorState.redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = strings.redo,
                        tint = if (editorState.redoStack.isNotEmpty()) inkPrimary else inkSecondary.copy(alpha = 0.30f)
                    )
                }
                IconButton(
                    onClick = onResetAdjustments,
                    enabled = !editorState.adjustments.isNeutral,
                    modifier = Modifier.testTag("editor_reset_button")
                ) {
                    Icon(
                        Icons.Rounded.RestartAlt,
                        contentDescription = strings.creatorReset,
                        tint = if (!editorState.adjustments.isNeutral) LabCoral else inkSecondary.copy(alpha = 0.30f)
                    )
                }

                }

                // Foto / Video segmented mode switch (Section 4)
                val isVideoMode = pickedVideoUri != null
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape,
                        color = chipIdleBg,
                        border = BorderStroke(1.dp, hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    if (isVideoMode) onSelectSampleScene(sampleScene)
                                },
                                shape = CircleShape,
                                color = if (!isVideoMode) accentBg else Color.Transparent,
                                modifier = Modifier.testTag("editor_mode_photo")
                            ) {
                                Text(
                                    text = if (isIndonesian) "Foto" else "Photo",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (!isVideoMode) accentFg else inkSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    maxLines = 1
                                )
                            }
                            Surface(
                                onClick = {
                                    if (!isVideoMode) {
                                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    }
                                },
                                shape = CircleShape,
                                color = if (isVideoMode) accentBg else Color.Transparent,
                                modifier = Modifier.testTag("editor_mode_video")
                            ) {
                                Text(
                                    text = "Video",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isVideoMode) accentFg else inkSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                // More actions dropdown (Save Project, History, Save .cube, Creator)
                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("editor_more_menu_button")
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = if (isIndonesian) "Menu lainnya" else "More options",
                            tint = inkPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = barColor
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isIndonesian) "Simpan Proyek" else "Save Project", color = inkPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = inkPrimary) },
                            onClick = {
                                showMoreMenu = false
                                showSaveProjectDialog = true
                            },
                            modifier = Modifier.testTag("editor_save_project_button")
                        )
                        DropdownMenuItem(
                            text = { Text(if (isIndonesian) "Riwayat Edit (${editorState.history.size})" else "Edit History (${editorState.history.size})", color = inkPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, tint = inkPrimary) },
                            onClick = {
                                showMoreMenu = false
                                showHistorySheet = true
                            },
                            modifier = Modifier.testTag("editor_history_button")
                        )
                        DropdownMenuItem(
                            text = { Text(if (isIndonesian) "Simpan sebagai .cube" else "Save as .cube", color = inkPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = inkPrimary) },
                            onClick = {
                                showMoreMenu = false
                                showSaveLutDialog = true
                            },
                            modifier = Modifier.testTag("editor_save_cube_button")
                        )
                        HorizontalDivider(color = hairline)
                        DropdownMenuItem(
                            text = { Text(strings.navCreator, color = inkPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, tint = inkPrimary) },
                            onClick = {
                                showMoreMenu = false
                                onOpenCreator()
                            }
                        )
                    }
                }

                // Sleek monochrome Export CTA pill (inverts cleanly in Dark Mode)
                Surface(
                    onClick = { if (pickedVideoUri == null) showExportSheet = true },
                    shape = CircleShape,
                    color = if (pickedVideoUri == null) accentBg else inkSecondary.copy(alpha = 0.35f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_save_photo_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            tint = accentFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isIndonesian) "Ekspor" else "Export",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = accentFg,
                            maxLines = 1
                        )
                    }
                }
                }
            }
        }
    }

    val canvasArea: @Composable (Modifier) -> Unit = { canvasModifier ->
        Box(
            modifier = canvasModifier
                .background(matColor)
                .padding(horizontal = if (windowInfo.widthDp < 340.dp) 10.dp else 16.dp, vertical = 10.dp)
        ) {
            // Centered crisp elevated photo frame
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize()
                    .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x1F000000), spotColor = Color(0x1F000000))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141820))
            ) {
                when {
                    pickedVideoUri != null && primaryCube != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            isHoldingOriginal = true
                                            tryAwaitRelease()
                                            isHoldingOriginal = false
                                        }
                                    )
                                }
                        ) {
                            GlVideoLutPreview(
                                videoUri = pickedVideoUri,
                                lut = primaryCube!!,
                                intensity = intensity / 100f,
                                showOriginal = isHoldingOriginal,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    compareMode && activeLuts.size > 1 && !isHoldingOriginal -> {
                        val display = activeLuts.take(4)
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                display.take(2).forEach { lut ->
                                    CompareCell(
                                        bitmap = compareBitmaps[lut.id],
                                        label = lut.name,
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                }
                            }
                            if (display.size > 2) {
                                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    display.drop(2).forEach { lut ->
                                        CompareCell(
                                            bitmap = compareBitmaps[lut.id],
                                            label = lut.name,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }
                    }
                    splitBeforeAfter && sourceBitmap != null && primaryGraded != null -> {
                        BeforeAfterImageView(
                            beforeBitmap = sourceBitmap,
                            afterBitmap = primaryGraded,
                            splitFraction = splitFraction,
                            onSplitChange = { splitFraction = it },
                            beforeLabel = strings.before,
                            afterLabel = strings.after,
                            isHoldingOriginal = isHoldingOriginal,
                            onHoldOriginalChange = { isHoldingOriginal = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            isHoldingOriginal = true
                                            tryAwaitRelease()
                                            isHoldingOriginal = false
                                        }
                                    )
                                }
                        ) {
                            val bmp = if (isHoldingOriginal) sourceBitmap else primaryGraded
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = primaryLut?.name ?: "Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isHoldingOriginal) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xCC0B0B0F),
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                                ) {
                                    Text(
                                        text = strings.before,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Top-Left Scene / Source Picker Pill
            Box(modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                val sceneLabel = when {
                    pickedVideoUri != null -> if (isIndonesian) "Video" else "Video"
                    pickedPhotoUri != null -> if (isIndonesian) "Foto Anda" else "Your Photo"
                    else -> when (sampleScene) {
                        SampleScene.PORTRAIT -> if (isIndonesian) "Sampel: Potret" else "Sample: Portrait"
                        SampleScene.LANDSCAPE -> if (isIndonesian) "Sampel: Lanskap" else "Sample: Landscape"
                        SampleScene.FOOD -> if (isIndonesian) "Sampel: Makanan" else "Sample: Food"
                        SampleScene.NIGHT -> if (isIndonesian) "Sampel: Malam" else "Sample: Night"
                    }
                }
                Surface(
                    onClick = { showSceneMenu = true },
                    shape = CircleShape,
                    color = pillBg,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, hairline),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = sceneLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = inkPrimary,
                            maxLines = 1
                        )
                    }
                }
                DropdownMenu(
                    expanded = showSceneMenu,
                    onDismissRequest = { showSceneMenu = false },
                    containerColor = barColor
                ) {
                    SampleScene.entries.forEach { scene ->
                        val label = when (scene) {
                            SampleScene.PORTRAIT -> if (isIndonesian) "Sampel: Potret" else "Sample: Portrait"
                            SampleScene.LANDSCAPE -> if (isIndonesian) "Sampel: Lanskap" else "Sample: Landscape"
                            SampleScene.FOOD -> if (isIndonesian) "Sampel: Makanan" else "Sample: Food"
                            SampleScene.NIGHT -> if (isIndonesian) "Sampel: Malam" else "Sample: Night"
                        }
                        DropdownMenuItem(
                            text = { Text(label, color = inkPrimary) },
                            onClick = {
                                showSceneMenu = false
                                onSelectSampleScene(scene)
                            }
                        )
                    }
                }
            }

            // Floating Top-Right Canvas Utility Pills (B/A, Compare 4, Histogram)
            Surface(
                shape = CircleShape,
                color = pillBg,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, hairline),
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CanvasToggleIcon(
                        icon = Icons.Rounded.Compare,
                        contentDescription = "Before / After",
                        active = splitBeforeAfter,
                        onClick = {
                            splitBeforeAfter = !splitBeforeAfter
                            if (splitBeforeAfter) compareMode = false
                        },
                        testTag = "editor_toggle_split_ba"
                    )
                    CanvasToggleIcon(
                        icon = Icons.Rounded.GridView,
                        contentDescription = strings.studioCompare,
                        active = compareMode || showMultiCompareDialog,
                        onClick = { showMultiCompareDialog = true },
                        testTag = "editor_toggle_compare_4"
                    )
                    CanvasToggleIcon(
                        icon = Icons.Rounded.BarChart,
                        contentDescription = strings.studioHistogram,
                        active = showHistogram,
                        onClick = { showHistogram = !showHistogram },
                        testTag = "editor_toggle_histogram"
                    )
                }
            }

            // Compact Floating RGB Histogram Overlay when toggled on
            if (showHistogram && histogram != null && pickedVideoUri == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE60B0B0F),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .width(146.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            "RGB Histogram",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        RgbHistogramCanvas(
                            data = histogram!!,
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        )
                    }
                }
            }
        }
    }

    val quickActionsBar: @Composable () -> Unit = {
        if (pickedVideoUri == null) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(matColor)
                    .padding(bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.AutoGraph,
                        label = if (isAnalyzing) "..." else if (isIndonesian) "Analisis" else "Analyze",
                        active = analysisReport != null,
                        onClick = {
                            val src = sourceBitmap
                            val grd = primaryGraded
                            val target = primaryLut
                            if (src != null && grd != null && target != null && !isAnalyzing) {
                                isAnalyzing = true
                                scope.launch {
                                    val report = withContext(Dispatchers.Default) {
                                        SmartLutAnalyzer.analyze(src, grd, target, visibleLuts)
                                    }
                                    analysisReport = report
                                    isAnalyzing = false
                                }
                            }
                        },
                        testTag = "editor_quick_analyze"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.GridView,
                        label = if (isIndonesian) "Bandingkan" else "Compare",
                        active = showMultiCompareDialog,
                        onClick = { showMultiCompareDialog = true },
                        testTag = "editor_quick_compare"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Collections,
                        label = if (isIndonesian) "Referensi" else "Reference",
                        active = activeReference != null,
                        onClick = { showReferenceDialog = true },
                        testTag = "editor_quick_reference"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.AutoFixHigh,
                        label = "Color Match",
                        active = showColorMatchDialog,
                        onClick = {
                            if (activeReference == null && references.isNotEmpty()) {
                                activeReference = references.first()
                            }
                            showColorMatchDialog = true
                        },
                        testTag = "editor_quick_colormatch"
                    )
                }
            }
        }
    }

    val drawerBody: @Composable (Boolean) -> Unit = { fillHeight ->
        val tab = activeToolTab
        if (tab != null) {
            Surface(
                color = barColor,
                shape = if (fillHeight) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                shadowElevation = if (fillHeight || isDark) 0.dp else 10.dp,
                modifier = if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (fillHeight) Modifier.verticalScroll(rememberScrollState())
                            else Modifier
                                .heightIn(max = if (windowInfo.isShortHeight) 220.dp else 340.dp)
                                .verticalScroll(rememberScrollState())
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Drawer drag handle & compact header
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0x38FFFFFF) else Color(0x260E1530))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (tab == EditorToolTab.LUT && compareMode) {
                                "${strings.studioCompare} (${activeLuts.size}/4)"
                            } else {
                                tab.label(isIndonesian)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = inkPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (tab == EditorToolTab.LUT) {
                                Text(
                                    text = "${intensity.roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = inkPrimary
                                )
                            } else if (tab == EditorToolTab.BASIC) {
                                val v = selectedBasicParam.read(editorState.adjustments)
                                Text(
                                    text = selectedBasicParam.format(v),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = inkPrimary
                                )
                            } else if (tab == EditorToolTab.EFFECTS) {
                                val v = selectedEffectParam.read(editorState.adjustments)
                                Text(
                                    text = "${(v * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = inkPrimary
                                )
                            }
                            IconButton(
                                onClick = { setActiveToolTab(null) },
                                modifier = Modifier.testTag("editor_collapse_drawer")
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isIndonesian) "Tutup panel" else "Collapse panel",
                                    tint = inkSecondary
                                )
                            }
                        }
                    }

                    // Active tool drawer body
                    val adj = editorState.adjustments
                    when (tab) {
                        EditorToolTab.LUT -> {
                            FilmStripPreview(
                                sourceBitmap = sourceBitmap,
                                sourceKey = pickedPhotoUri?.toString() ?: sampleScene.name,
                                allLuts = visibleLuts,
                                selectedLutIds = activeLuts.map { it.id },
                                selectedCategory = filmStripCategory,
                                isIndonesian = isIndonesian,
                                intensity = intensity,
                                lutProvider = lutProvider,
                                onCategorySelect = { filmStripCategoryName = it?.name },
                                onApplyLut = { lut -> onToggleCompareLut(lut.id) },
                                onInspectLut = { lut -> onOpenLutDetail(lut.id) }
                            )
                            GlassDropletSlider(
                                value = intensity,
                                onValueChange = onIntensityChange,
                                valueRange = 0f..100f,
                                testTag = "studio_intensity_slider"
                            )
                            // Section 3.4 — Skin Tone Protection toggle, 0–100% slider & Lihat Mask
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(chipIdleBg)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isIndonesian) "Proteksi Warna Kulit" else "Skin Tone Protection",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = inkPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        onClick = { showSkinMask = !showSkinMask },
                                        shape = CircleShape,
                                        color = if (showSkinMask) accentBg else Color.Transparent,
                                        border = BorderStroke(1.dp, if (showSkinMask) accentBg else hairline),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("skin_show_mask_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = if (showSkinMask) accentFg else inkSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isIndonesian) "Lihat Mask" else "Mask",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (showSkinMask) accentFg else inkSecondary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Switch(
                                        checked = skinProtectionEnabled,
                                        onCheckedChange = { skinProtectionEnabled = it },
                                        modifier = Modifier.testTag("skin_protection_switch")
                                    )
                                }
                                if (skinProtectionEnabled) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${(skinProtectionStrength * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = inkPrimary,
                                            modifier = Modifier.width(34.dp)
                                        )
                                        GlassDropletSlider(
                                            value = skinProtectionStrength * 100f,
                                            onValueChange = { skinProtectionStrength = (it / 100f).coerceIn(0f, 1f) },
                                            valueRange = 0f..100f,
                                            modifier = Modifier.weight(1f),
                                            testTag = "skin_protection_slider"
                                        )
                                    }
                                }
                            }
                        }

                        EditorToolTab.BASIC -> {
                            // Canva/Lightroom single-slider mode: pick param chip -> scrub one big slider
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BasicParam.entries) { param ->
                                    val isSel = selectedBasicParam == param
                                    val valNow = param.read(adj)
                                    val modified = abs(valNow) > 0.005f
                                    Surface(
                                        onClick = { setSelectedBasicParam(param) },
                                        shape = CircleShape,
                                        color = if (isSel) accentBg else chipIdleBg,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isSel) accentBg else if (modified) inkPrimary.copy(alpha = 0.45f) else Color.Transparent
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = if (isIndonesian) param.labelId else param.labelEn,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSel) accentFg else inkPrimary,
                                                maxLines = 1
                                            )
                                            if (modified && !isSel) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .background(inkPrimary, CircleShape)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val currentVal = selectedBasicParam.read(adj)
                                GlassDropletSlider(
                                    value = currentVal,
                                    onValueChange = { v -> onUpdateAdjustments { selectedBasicParam.write(it, v) } },
                                    valueRange = selectedBasicParam.range,
                                    testTag = "adjust_${selectedBasicParam.name.lowercase()}",
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onUpdateAdjustments { selectedBasicParam.write(it, 0f) } },
                                    enabled = abs(currentVal) > 0.005f,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("0", color = if (abs(currentVal) > 0.005f) inkPrimary else inkSecondary.copy(alpha = 0.4f))
                                }
                            }
                        }

                        EditorToolTab.EFFECTS -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(EffectParam.entries) { param ->
                                    val isSel = selectedEffectParam == param
                                    val valNow = param.read(adj)
                                    val modified = valNow > 0.005f
                                    Surface(
                                        onClick = { setSelectedEffectParam(param) },
                                        shape = CircleShape,
                                        color = if (isSel) accentBg else chipIdleBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSel) accentBg else if (modified) inkPrimary.copy(alpha = 0.45f) else Color.Transparent
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (isIndonesian) param.labelId else param.labelEn,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSel) accentFg else inkPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val currentVal = selectedEffectParam.read(adj)
                                GlassDropletSlider(
                                    value = currentVal,
                                    onValueChange = { v -> onUpdateAdjustments { selectedEffectParam.write(it, v) } },
                                    valueRange = 0f..1f,
                                    testTag = "adjust_${selectedEffectParam.name.lowercase()}",
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onUpdateAdjustments { selectedEffectParam.write(it, 0f) } },
                                    enabled = currentVal > 0.005f,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("0", color = if (currentVal > 0.005f) inkPrimary else inkSecondary.copy(alpha = 0.4f))
                                }
                            }
                        }

                        EditorToolTab.CURVES -> {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                ToneCurveEditor(
                                    adjustments = adj,
                                    isIndonesian = isIndonesian,
                                    onCurveChange = { ch, pts -> onUpdateAdjustments { it.withCurve(ch, pts) } }
                                )
                            }
                        }

                        EditorToolTab.WHEELS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ColorWheelPad(
                                    title = "Shadows",
                                    value = adj.wheelShadows,
                                    onChange = { w -> onUpdateAdjustments { it.copy(wheelShadows = w) } },
                                    modifier = Modifier.weight(1f)
                                )
                                ColorWheelPad(
                                    title = "Midtones",
                                    value = adj.wheelMidtones,
                                    onChange = { w -> onUpdateAdjustments { it.copy(wheelMidtones = w) } },
                                    modifier = Modifier.weight(1f)
                                )
                                ColorWheelPad(
                                    title = "Highlights",
                                    value = adj.wheelHighlights,
                                    onChange = { w -> onUpdateAdjustments { it.copy(wheelHighlights = w) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        EditorToolTab.HSL -> {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                HslMixerPanel(
                                    adjustments = adj,
                                    isIndonesian = isIndonesian,
                                    onBandChange = { ch, band -> onUpdateAdjustments { it.withHslBand(ch, band) } }
                                )
                            }
                        }

                        EditorToolTab.SPLIT -> {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                SplitToningPanel(
                                    adjustments = adj,
                                    isIndonesian = isIndonesian,
                                    onUpdate = onUpdateAdjustments
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val toolDock: @Composable () -> Unit = {
        HorizontalDivider(thickness = 1.dp, color = hairline)
        Surface(
            color = barColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    DockToolButton(
                        icon = Icons.Rounded.Image,
                        label = if (isIndonesian) "Foto" else "Photo",
                        selected = false,
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        testTag = "studio_pick_photo"
                    )
                }
                items(EditorToolTab.entries) { tab ->
                    val isSelected = activeToolTab == tab
                    DockToolButton(
                        icon = tab.icon,
                        label = tab.label(isIndonesian),
                        selected = isSelected,
                        onClick = { setActiveToolTab(if (isSelected) null else tab) },
                        testTag = "editor_tab_${tab.name.lowercase()}"
                    )
                }
                item {
                    DockToolButton(
                        icon = Icons.Rounded.FileUpload,
                        label = if (isIndonesian) "Impor" else "Import",
                        selected = false,
                        onClick = { cubePicker.launch(arrayOf("*/*")) },
                        testTag = "editor_import_cube_button"
                    )
                }
                item {
                    DockToolButton(
                        icon = Icons.Rounded.VideoLibrary,
                        label = strings.studioPickVideo,
                        selected = pickedVideoUri != null,
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        testTag = "studio_pick_video"
                    )
                }
            }
        }
    }

    if (windowInfo.useSplitEditor) {
        // Landscape / Tablet Split Editor: Preview LEFT, Controls RIGHT
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(matColor)
                .imePadding()
                .padding(bottom = contentPadding.calculateBottomPadding())
        ) {
            canvasArea(
                Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
            )
            VerticalDivider(thickness = 1.dp, color = hairline)
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .background(barColor)
            ) {
                headerBar()
                HorizontalDivider(thickness = 1.dp, color = hairline)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(matColor)
                        .padding(top = 6.dp)
                ) {
                    quickActionsBar()
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    drawerBody(true)
                }
                toolDock()
            }
        }
    } else {
        // Portrait / Compact Vertical Editor
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(matColor)
                .imePadding()
                .padding(bottom = contentPadding.calculateBottomPadding())
        ) {
            headerBar()
            canvasArea(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            quickActionsBar()
            AnimatedVisibility(
                visible = activeToolTab != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                drawerBody(false)
            }
            toolDock()
        }
    }

    if (showExportSheet) {
        ExportPhotoSheet(
            isIndonesian = isIndonesian,
            isExporting = editorState.isExporting,
            lutName = primaryLut?.name,
            onDismiss = { showExportSheet = false },
            onExport = { options, shareAfter ->
                onExportPhoto(options, shareAfter, primaryLut)
                if (!shareAfter) showExportSheet = false
            },
            onCancelExport = onCancelExport
        )
    }

    if (showSaveLutDialog) {
        SaveCustomLutDialog(
            initialName = primaryLut?.name?.let { "$it Custom" } ?: "LutStudio Grade",
            isIndonesian = isIndonesian,
            onDismiss = { showSaveLutDialog = false },
            onConfirm = { name, category, gridSize ->
                showSaveLutDialog = false
                onSaveCustomLut(name, category, gridSize, primaryLut)
            }
        )
    }

    if (showSaveProjectDialog) {
        SaveProjectDialog(
            initialName = editorState.activeProjectName ?: primaryLut?.name ?: "Proyek Grading",
            isUpdating = editorState.activeProjectId != null,
            isIndonesian = isIndonesian,
            onDismiss = { showSaveProjectDialog = false },
            onConfirm = { name ->
                showSaveProjectDialog = false
                onSaveProject(name, primaryLut?.id)
            }
        )
    }

    if (showHistorySheet) {
        EditHistorySheet(
            history = editorState.history,
            isIndonesian = isIndonesian,
            onRestore = onRestoreHistory,
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showMultiCompareDialog && visibleLuts.isNotEmpty()) {
        MultiLutCompareDialog(
            sourceBitmap = sourceBitmap,
            allLuts = visibleLuts,
            initialSelectedIds = activeLuts.map { it.id },
            intensity = intensity,
            isIndonesian = isIndonesian,
            lutProvider = lutProvider,
            onApplyLut = { lut -> onToggleCompareLut(lut.id) },
            onToggleFavorite = onToggleFavorite,
            onSaveCollage = onSaveCollage,
            onDismiss = { showMultiCompareDialog = false }
        )
    }

    analysisReport?.let { report ->
        SmartLutAnalyzerSheet(
            report = report,
            isIndonesian = isIndonesian,
            onApplySuggestedIntensity = { pct ->
                onIntensityChange(pct.toFloat())
                analysisReport = null
            },
            onPickAlternative = { alt ->
                onToggleCompareLut(alt.id)
                analysisReport = null
            },
            onDismiss = { analysisReport = null }
        )
    }

    if (showReferenceDialog) {
        ReferenceGalleryDialog(
            references = references,
            activeEditorBitmap = sourceBitmap,
            isIndonesian = isIndonesian,
            onImportReference = onImportReference,
            onDeleteReference = onDeleteReference,
            onSendToColorMatch = { ref ->
                activeReference = ref
                showColorMatchDialog = true
            },
            loadRefBitmap = loadReferenceBitmap,
            onDismiss = { showReferenceDialog = false }
        )
    }

    if (showColorMatchDialog) {
        SmartColorMatchDialog(
            sourceBitmap = sourceBitmap,
            reference = activeReference,
            referenceBitmap = activeRefBitmap,
            isIndonesian = isIndonesian,
            onSaveMatchLut = { name, cube ->
                onSaveGeneratedLut(
                    name,
                    LutCategory.CINEMATIC,
                    cube,
                    if (isIndonesian) "Hasil Smart Color Match (pendekatan Lab)" else "Smart Color Match (Lab approximation)"
                )
            },
            onPickReference = {
                showColorMatchDialog = false
                showReferenceDialog = true
            },
            onDismiss = { showColorMatchDialog = false }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val isDark = LocalIsDarkMode.current
    val bg = when {
        active && isDark -> Color(0xFFF3F6FC)
        active -> LabBlack
        isDark -> Color(0xFF1E2330)
        else -> Color.White
    }
    val fg = when {
        active && isDark -> LabBlack
        active -> Color.White
        isDark -> Color(0xFFF3F6FC)
        else -> LabInkPrimary
    }
    val borderColor = if (isDark) Color(0x22FFFFFF) else Color(0x160E1530)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, if (active) bg else borderColor),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DockToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val isDark = LocalIsDarkMode.current
    val activeBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val activeFg = if (isDark) LabBlack else Color.White
    val idleIcon = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val idleLabel = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) activeBg else Color.Transparent,
        modifier = Modifier
            .widthIn(min = 60.dp)
            .heightIn(min = 56.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeFg else idleIcon,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = if (selected) activeFg else idleLabel,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CanvasToggleIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val isDark = LocalIsDarkMode.current
    val activeBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val activeFg = if (isDark) LabBlack else Color.White
    val idleFg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (active) activeBg else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) activeFg else idleFg,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CompareCell(bitmap: Bitmap?, label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.border(0.5.dp, Color.White.copy(alpha = 0.6f))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Surface(
            shape = CircleShape,
            color = Color(0xCC0B0B0F),
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun RgbHistogramCanvas(data: HistogramData, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun drawChannel(values: FloatArray, color: Color, strokeWidth: Float) {
            if (values.isEmpty()) return
            val path = Path()
            val stepX = w / (values.size - 1).coerceAtLeast(1)
            path.moveTo(0f, h - values[0] * h)
            for (i in 1 until values.size) {
                path.lineTo(i * stepX, h - values[i] * h)
            }
            drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        }
        drawLine(Color(0x33FFFFFF), Offset(0f, h), Offset(w, h), strokeWidth = 1f)
        drawChannel(data.luma, Color.White.copy(alpha = 0.55f), 2f)
        drawChannel(data.red, LabCoral.copy(alpha = 0.9f), 2f)
        drawChannel(data.green, LabEmerald.copy(alpha = 0.9f), 2f)
        drawChannel(data.blue, LabBlue.copy(alpha = 0.9f), 2f)
    }
}
