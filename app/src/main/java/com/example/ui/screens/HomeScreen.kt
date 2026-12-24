package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preview.LutPreviewEngine
import com.example.data.repository.EditProject
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.ui.adaptive.LocalLutWindowInfo
import com.example.ui.components.LutGridCard
import com.example.ui.components.LutPreviewThumbnail
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.ShimmerSkeleton
import com.example.ui.components.SpringPressable
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueShadow
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    luts: List<LutItem>,
    projects: List<EditProject> = emptyList(),
    isLoading: Boolean,
    isOnline: Boolean,
    isIndonesian: Boolean,
    strings: LutStrings,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    onOpenLut: (String) -> Unit,
    onOpenProject: (EditProject) -> Unit = {},
    onRenameProject: (String, String) -> Unit = { _, _ -> },
    onDeleteProject: (String) -> Unit = {},
    onOpenCategory: (LutCategory) -> Unit,
    onSeeAllExplore: () -> Unit,
    onOpenSettings: () -> Unit,
    isDarkMode: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    onOpenEditor: () -> Unit = {},
    onOpenVideoEditor: () -> Unit = {},
    onOpenCreator: () -> Unit = {},
    onToggleFavorite: (LutItem) -> Unit,
    onDownload: (LutItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val isDark = LocalIsDarkMode.current || isDarkMode
    val windowInfo = LocalLutWindowInfo.current
    val hPad = windowInfo.horizontalPadding
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val cardBg = if (isDark) Color(0xFF171C28) else Color.White.copy(alpha = 0.92f)
    val cardBorder = if (isDark) Color(0x26FFFFFF) else Color(0x180E1530)

    var renamingProject by remember { mutableStateOf<EditProject?>(null) }
    var renameInput by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }
    val listState = rememberLazyListState()

    val visibleLuts = remember(luts) { luts.filter { !it.isHidden } }
    val heroLut = remember(visibleLuts) { visibleLuts.maxByOrNull { it.popularityScore } }
    val latestLuts = remember(visibleLuts) { visibleLuts.sortedByDescending { it.addedAtMillis }.take(8) }
    val popularLuts = remember(visibleLuts) { visibleLuts.sortedByDescending { it.popularityScore }.take(8) }
    val recentLuts = remember(visibleLuts) {
        visibleLuts.filter { it.lastViewedAtMillis > 0L }.sortedByDescending { it.lastViewedAtMillis }.take(6)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Brand Bar (wraps gracefully on 320dp or 200% font scale)
        item {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.displayLarge,
                        color = inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = inkSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onToggleTheme != null) {
                        Surface(
                            shape = CircleShape,
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder)
                        ) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("home_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (isDark) {
                                        if (isIndonesian) "Aktifkan mode terang" else "Switch to light mode"
                                    } else {
                                        if (isIndonesian) "Aktifkan mode gelap" else "Switch to dark mode"
                                    },
                                    tint = inkPrimary
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = strings.settingsTitle,
                                tint = inkPrimary
                            )
                        }
                    }
                }
            }
        }

        if (!isOnline) {
            item {
                OfflineBanner(
                    text = strings.offlineNotice,
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }
        }

        // Hero Featured LUT
        item {
            if (isLoading || heroLut == null) {
                ShimmerSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                        .height(230.dp),
                    shape = RoundedCornerShape(28.dp)
                )
            } else {
                HeroLutCard(
                    item = heroLut,
                    strings = strings,
                    isIndonesian = isIndonesian,
                    previewEngine = previewEngine,
                    lutProvider = { lutProvider(heroLut) },
                    onClick = { onOpenLut(heroLut.id) },
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }
        }

        // Quick Actions (Create. Grade. Transform.)
        item {
            val isUltraCompact = windowInfo.widthDp < 340.dp
            if (isUltraCompact) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenEditor,
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, if (isDark) cardBorder else LabBlue.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("home_quick_editor_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(LabBlue.copy(alpha = if (isDark) 0.22f else 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = LabBlue, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(if (isIndonesian) "Edit Foto" else "Edit Photo", style = MaterialTheme.typography.titleSmall, color = inkPrimary)
                                Text(if (isIndonesian) "11 tab pro & LUT" else "11 pro tabs & LUT", style = MaterialTheme.typography.labelSmall, color = inkSecondary)
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenVideoEditor,
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, if (isDark) cardBorder else LabViolet.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("home_quick_video_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(LabViolet.copy(alpha = if (isDark) 0.22f else 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = LabViolet, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(if (isIndonesian) "Edit Video" else "Edit Video", style = MaterialTheme.typography.titleSmall, color = inkPrimary)
                                Text(if (isIndonesian) "Timeline & 4K LUT" else "Timeline & 4K LUT", style = MaterialTheme.typography.labelSmall, color = inkSecondary)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenEditor,
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, if (isDark) cardBorder else LabBlue.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("home_quick_editor_button")
                    ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(LabBlue.copy(alpha = if (isDark) 0.22f else 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = LabBlue, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (isIndonesian) "Edit Foto" else "Edit Photo", style = MaterialTheme.typography.titleSmall, color = inkPrimary)
                            Text(
                                if (isIndonesian) "11 tab pro & LUT" else "11 pro tabs & LUT",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkSecondary
                            )
                        }
                    }
                }
                Surface(
                    onClick = onOpenVideoEditor,
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, if (isDark) cardBorder else LabViolet.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("home_quick_video_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(LabViolet.copy(alpha = if (isDark) 0.22f else 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = LabViolet, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (isIndonesian) "Edit Video" else "Edit Video", style = MaterialTheme.typography.titleSmall, color = inkPrimary)
                            Text(
                                if (isIndonesian) "Timeline & 4K LUT" else "Timeline & 4K LUT",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkSecondary
                            )
                        }
                    }
                }
            }
        }
        }

        // Recent Saved Projects Carousel (v2.5)
        if (projects.isNotEmpty()) {
            item {
                Column {
                    SectionHeader(
                        title = if (isIndonesian) "Proyek Terakhir" else "Recent Projects",
                        actionLabel = null,
                        onAction = {}
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(projects.take(10), key = { it.id }) { proj ->
                            Surface(
                                onClick = { onOpenProject(proj) },
                                shape = RoundedCornerShape(20.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, if (isDark) cardBorder else LabOutline),
                                modifier = Modifier
                                    .width(230.dp)
                                    .testTag("home_project_card_${proj.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .background(LabBlue.copy(alpha = 0.12f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.FolderOpen,
                                                    contentDescription = null,
                                                    tint = LabBlue,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    proj.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    dateFmt.format(Date(proj.updatedAtMillis)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = inkSecondary
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(
                                            onClick = {
                                                renamingProject = proj
                                                renameInput = proj.name
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = if (isIndonesian) "Ubah nama" else "Rename",
                                                tint = inkSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { onDeleteProject(proj.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = if (isIndonesian) "Hapus" else "Delete",
                                                tint = LabCoral,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Categories Row (all 14)
        item {
            Column {
                SectionHeader(title = strings.categories, actionLabel = strings.seeAll, onAction = onSeeAllExplore)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LutCategory.entries, key = { it.name }) { category ->
                        Surface(
                            onClick = { onOpenCategory(category) },
                            shape = CircleShape,
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = category.label(isIndonesian),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Latest Horizontal Carousel
        item {
            LutHorizontalSection(
                title = strings.latest,
                actionLabel = strings.seeAll,
                items = latestLuts,
                strings = strings,
                isIndonesian = isIndonesian,
                previewEngine = previewEngine,
                lutProvider = lutProvider,
                onSeeAll = onSeeAllExplore,
                onOpenLut = onOpenLut,
                onToggleFavorite = onToggleFavorite,
                onDownload = onDownload,
                onCancelDownload = onCancelDownload
            )
        }

        // Popular Horizontal Carousel
        item {
            LutHorizontalSection(
                title = strings.popular,
                actionLabel = strings.seeAll,
                items = popularLuts,
                strings = strings,
                isIndonesian = isIndonesian,
                previewEngine = previewEngine,
                lutProvider = lutProvider,
                onSeeAll = onSeeAllExplore,
                onOpenLut = onOpenLut,
                onToggleFavorite = onToggleFavorite,
                onDownload = onDownload,
                onCancelDownload = onCancelDownload
            )
        }

        // Recently Viewed (if any)
        if (recentLuts.isNotEmpty()) {
            item {
                LutHorizontalSection(
                    title = strings.recentlyViewed,
                    actionLabel = null,
                    items = recentLuts,
                    strings = strings,
                    isIndonesian = isIndonesian,
                    previewEngine = previewEngine,
                    lutProvider = lutProvider,
                    onSeeAll = {},
                    onOpenLut = onOpenLut,
                    onToggleFavorite = onToggleFavorite,
                    onDownload = onDownload,
                    onCancelDownload = onCancelDownload
                )
            }
        }
    }

    renamingProject?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingProject = null },
            title = { Text(if (isIndonesian) "Ubah Nama Proyek" else "Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameInput.isNotBlank()) onRenameProject(target.id, renameInput.trim())
                        renamingProject = null
                    }
                ) {
                    Text(if (isIndonesian) "Simpan" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingProject = null }) {
                    Text(if (isIndonesian) "Batal" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun HeroLutCard(
    item: LutItem,
    strings: LutStrings,
    isIndonesian: Boolean,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend () -> CubeLut,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpringPressable(onClick = onClick, modifier = modifier.testTag("hero_lut_card")) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
                .shadow(16.dp, RoundedCornerShape(28.dp), ambientColor = LabBlueShadow, spotColor = LabBlueShadow)
                .clip(RoundedCornerShape(28.dp))
        ) {
            LutPreviewThumbnail(
                item = item,
                previewEngine = previewEngine,
                lutProvider = lutProvider,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle bottom readability scrim only (leaves subject upper-center pure)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xD90E1530))
                        )
                    )
            )
            Surface(
                shape = CircleShape,
                color = Color(0xCC0E1530),
                border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.6f)),
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LabCyan, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        strings.featuredHeroLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.category.label(isIndonesian)} · ${item.gridSize}³ · ${item.recommendedIntensity}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }
                PrimaryGradientButton(
                    text = strings.tryLut,
                    onClick = onClick
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val hPad = LocalLutWindowInfo.current.horizontalPadding
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
        )
        if (actionLabel != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = if (isDark) Color(0xFF93B4FF) else LabBlue, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LutHorizontalSection(
    title: String,
    actionLabel: String?,
    items: List<LutItem>,
    strings: LutStrings,
    isIndonesian: Boolean,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    onSeeAll: () -> Unit,
    onOpenLut: (String) -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onDownload: (LutItem) -> Unit,
    onCancelDownload: (String) -> Unit
) {
    Column {
        SectionHeader(title = title, actionLabel = actionLabel, onAction = onSeeAll)
        Spacer(Modifier.height(6.dp))
        val hPad = LocalLutWindowInfo.current.horizontalPadding
        LazyRow(
            contentPadding = PaddingValues(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.id }) { lut ->
                LutGridCard(
                    item = lut,
                    strings = strings,
                    isIndonesian = isIndonesian,
                    previewEngine = previewEngine,
                    lutProvider = { lutProvider(lut) },
                    onClick = { onOpenLut(lut.id) },
                    onToggleFavorite = { onToggleFavorite(lut) },
                    onDownload = { onDownload(lut) },
                    onCancelDownload = { onCancelDownload(lut.id) },
                    modifier = Modifier.width(190.dp)
                )
            }
        }
    }
}
