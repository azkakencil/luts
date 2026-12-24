package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.io.SafeFileManager
import com.example.data.preview.LutPreviewEngine
import com.example.domain.editor.LutAnalysisReport
import com.example.domain.editor.SmartLutAnalyzer
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutFolder
import com.example.domain.model.LutItem
import com.example.ui.components.BeforeAfterImageView
import com.example.ui.components.CardDownloadButton
import com.example.ui.components.GlassDropletSlider
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidFavoriteButton
import com.example.ui.components.LutGridCard
import com.example.ui.components.PresetRemixDialog
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SmartLutAnalyzerSheet
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    item: LutItem,
    similarLuts: List<LutItem>,
    folders: List<LutFolder>,
    isIndonesian: Boolean,
    strings: LutStrings,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    onBack: () -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onDownload: (LutItem, Int) -> Unit,
    onCancelDownload: (String) -> Unit,
    onShareSmoothCam: (LutItem, Int) -> Unit,
    onExportSaf: (Uri, LutItem, Int) -> Unit,
    onOpenInStudio: (String) -> Unit,
    onOpenSimilar: (String) -> Unit,
    onToggleFolderMembership: (LutFolder, String) -> Unit,
    allLuts: List<LutItem> = emptyList(),
    onSaveGeneratedLut: (String, LutCategory, CubeLut, String) -> Unit = { _, _, _, _ -> },
    embeddedInPane: Boolean = false
) {
    if (!embeddedInPane) {
        BackHandler { onBack() }
    }

    val isDark = LocalIsDarkMode.current
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val cardSurface = if (isDark) Color(0xFF171C28) else LabSurface
    val cardBorder = if (isDark) Color(0x26FFFFFF) else Color(0x140E1530)
    val outlineInk = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val scope = rememberCoroutineScope()

    var intensity by remember(item.id) { mutableFloatStateOf(item.recommendedIntensity.toFloat()) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var isHoldingOriginal by remember { mutableStateOf(false) }
    var showSmoothCamSheet by remember { mutableStateOf(false) }
    var showManualGuide by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var analysisReport by remember { mutableStateOf<LutAnalysisReport?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var showRemixDialog by remember { mutableStateOf(false) }

    var beforeBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var afterBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            onExportSaf(uri, item, intensity.roundToInt())
            showSmoothCamSheet = false
        }
    }

    LaunchedEffect(item.id, item.previewSample) {
        beforeBitmap = previewEngine.loadSampleBitmap(item.previewSample, maxWidth = 840)
    }

    LaunchedEffect(item.id, intensity.roundToInt(), beforeBitmap) {
        val src = beforeBitmap ?: return@LaunchedEffect
        val cube = lutProvider(item)
        afterBitmap = previewEngine.applyLutToBitmap(src, cube, intensity / 100f)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .then(if (embeddedInPane) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)),
        contentPadding = PaddingValues(bottom = if (embeddedInPane) 28.dp else 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!embeddedInPane) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = inkPrimary)
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = item.category.label(isIndonesian),
                    style = MaterialTheme.typography.titleMedium,
                    color = inkSecondary
                )
                Row {
                    IconButton(onClick = { showFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = strings.collectionFolders, tint = inkPrimary)
                    }
                    LiquidFavoriteButton(
                        isFavorite = item.isFavorite,
                        contentDescription = if (item.isFavorite) strings.favoriteRemove else strings.favoriteAdd,
                        onToggle = { onToggleFavorite(item) }
                    )
                }
            }
        }

        // Pure untinted Before/After preview
        item {
            BeforeAfterImageView(
                beforeBitmap = beforeBitmap,
                afterBitmap = afterBitmap,
                splitFraction = splitFraction,
                onSplitChange = { splitFraction = it },
                beforeLabel = strings.before,
                afterLabel = "${strings.after} ${intensity.roundToInt()}%",
                isHoldingOriginal = isHoldingOriginal,
                onHoldOriginalChange = { isHoldingOriginal = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .aspectRatio(4f / 3f)
            )
        }

        // Header + Intensity Control
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.displayLarge,
                    color = inkPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = inkSecondary
                )
                Spacer(Modifier.height(14.dp))

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.intensity, style = MaterialTheme.typography.titleMedium, color = inkPrimary)
                            Text(
                                "${intensity.roundToInt()}%",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = LabBlue
                            )
                        }
                        GlassDropletSlider(
                            value = intensity,
                            onValueChange = { intensity = it },
                            valueRange = 0f..100f,
                            testTag = "detail_intensity_slider"
                        )
                    }
                }
            }
        }

        // Primary Actions: Kirim ke SmoothCam + Download + Open in Editor
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryGradientButton(
                    text = strings.sendToSmoothCam,
                    icon = Icons.Rounded.IosShare,
                    onClick = { showSmoothCamSheet = true },
                    modifier = Modifier.fillMaxWidth().testTag("send_smoothcam_button")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardDownloadButton(
                        status = item.downloadStatus,
                        strings = strings,
                        onDownload = { onDownload(item, intensity.roundToInt()) },
                        onCancel = { onCancelDownload(item.id) },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onOpenInStudio(item.id) },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.65f)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = outlineInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.navStudio, color = outlineInk, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val src = beforeBitmap
                            val after = afterBitmap
                            if (src != null && after != null && !isAnalyzing) {
                                isAnalyzing = true
                                scope.launch {
                                    val pool = if (allLuts.isNotEmpty()) allLuts else similarLuts
                                    val report = withContext(Dispatchers.Default) {
                                        SmartLutAnalyzer.analyze(src, after, item, pool)
                                    }
                                    analysisReport = report
                                    isAnalyzing = false
                                }
                            }
                        },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_analyze_button")
                    ) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = outlineInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAnalyzing) "..." else if (isIndonesian) "Analisis" else "Analyze", color = outlineInk, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showRemixDialog = true },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_remix_button")
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = outlineInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remix", color = outlineInk, maxLines = 1)
                    }
                }
            }
        }

        // Tags
        if (item.tags.isNotEmpty()) {
            item {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.tags.forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = cardSurface,
                            border = BorderStroke(1.dp, cardBorder)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelMedium,
                                color = inkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Technical Metadata Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.technicalInfo, style = MaterialTheme.typography.titleLarge, color = inkPrimary)
                    TechRow(strings.creator, item.author)
                    TechRow(strings.license, item.license)
                    TechRow(strings.format, item.format.extension.uppercase())
                    TechRow(strings.gridSize, "${item.gridSize} × ${item.gridSize} × ${item.gridSize}")
                    TechRow(strings.fileSize, "${(item.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB")
                    TechRow(strings.inputProfile, item.inputProfile.label(isIndonesian))
                    TechRow(strings.recommendedIntensity, "${item.recommendedIntensity}%")
                    TechRow(strings.version, "v${item.version}")
                }
            }
        }

        // Similar LUTs
        if (similarLuts.isNotEmpty()) {
            item {
                Column {
                    Text(
                        text = strings.similarLuts,
                        style = MaterialTheme.typography.titleLarge,
                        color = inkPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(similarLuts, key = { it.id }) { sim ->
                            LutGridCard(
                                item = sim,
                                strings = strings,
                                isIndonesian = isIndonesian,
                                previewEngine = previewEngine,
                                lutProvider = { lutProvider(sim) },
                                onClick = { onOpenSimilar(sim.id) },
                                onToggleFavorite = { onToggleFavorite(sim) },
                                onDownload = { onDownload(sim, sim.recommendedIntensity) },
                                onCancelDownload = { onCancelDownload(sim.id) },
                                modifier = Modifier.width(180.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // 3-Path Kirim ke SmoothCam Bottom Sheet (Share Sheet, SAF, Manual Guide)
    if (showSmoothCamSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSmoothCamSheet = false },
            containerColor = LabSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.smoothCamSheetTitle, style = MaterialTheme.typography.headlineMedium, color = LabInkPrimary)
                Text(strings.smoothCamSheetNote, style = MaterialTheme.typography.bodyMedium, color = LabInkSecondary)

                ExportOptionCard(
                    icon = Icons.Rounded.IosShare,
                    accent = LabBlue,
                    title = strings.smoothCamShareTitle,
                    desc = strings.smoothCamShareDesc,
                    onClick = {
                        onShareSmoothCam(item, intensity.roundToInt())
                        showSmoothCamSheet = false
                    }
                )
                ExportOptionCard(
                    icon = Icons.Rounded.FolderOpen,
                    accent = LabViolet,
                    title = strings.smoothCamSafTitle,
                    desc = strings.smoothCamSafDesc,
                    onClick = {
                        val fileName = SafeFileManager.sanitizeFileName(
                            "${item.name}_${intensity.roundToInt()}pct",
                            ".cube"
                        )
                        safLauncher.launch(fileName)
                    }
                )
                ExportOptionCard(
                    icon = Icons.Rounded.MenuBook,
                    accent = LabCyan,
                    title = strings.smoothCamGuideTitle,
                    desc = strings.smoothCamGuideDesc,
                    onClick = {
                        onDownload(item, intensity.roundToInt())
                        showSmoothCamSheet = false
                        showManualGuide = true
                    }
                )
            }
        }
    }

    if (showManualGuide) {
        AlertDialog(
            onDismissRequest = { showManualGuide = false },
            title = { Text(strings.smoothCamGuideTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GuideStepRow("1", strings.smoothCamStep1)
                    GuideStepRow("2", strings.smoothCamStep2)
                    GuideStepRow("3", strings.smoothCamStep3)
                }
            },
            confirmButton = {
                TextButton(onClick = { showManualGuide = false }) { Text("OK") }
            }
        )
    }

    analysisReport?.let { report ->
        SmartLutAnalyzerSheet(
            report = report,
            isIndonesian = isIndonesian,
            onApplySuggestedIntensity = { pct ->
                intensity = pct.toFloat()
                analysisReport = null
            },
            onPickAlternative = { alt ->
                analysisReport = null
                onOpenSimilar(alt.id)
            },
            onDismiss = { analysisReport = null }
        )
    }

    if (showRemixDialog) {
        PresetRemixDialog(
            initialLut = item,
            allLuts = if (allLuts.isNotEmpty()) allLuts else listOf(item) + similarLuts,
            previewSource = beforeBitmap,
            isIndonesian = isIndonesian,
            lutProvider = lutProvider,
            onSaveRemixedLut = { name, category, cube, sources ->
                onSaveGeneratedLut(
                    name,
                    category,
                    cube,
                    "Remix: ${sources.joinToString(" + ")}"
                )
            },
            onDismiss = { showRemixDialog = false }
        )
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text(strings.collectionFolders) },
            text = {
                if (folders.isEmpty()) {
                    Text(strings.emptyFolders)
                } else {
                    Column {
                        folders.forEach { folder ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.id in folder.lutIds,
                                    onCheckedChange = { onToggleFolderMembership(folder, item.id) }
                                )
                                Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun TechRow(label: String, value: String) {
    val isDark = LocalIsDarkMode.current
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = inkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = inkPrimary)
    }
}

@Composable
private fun ExportOptionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).background(accent.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = LabInkPrimary)
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = LabInkSecondary)
            }
        }
    }
}

@Composable
private fun GuideStepRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(28.dp).background(LabBlue.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(number, style = MaterialTheme.typography.labelLarge, color = LabBlue)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = LabInkPrimary)
    }
}


