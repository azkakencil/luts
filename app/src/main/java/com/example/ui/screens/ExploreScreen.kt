package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.graphics.Bitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preview.LutPreviewEngine
import com.example.domain.lut.CubeLut
import com.example.domain.model.InputProfile
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.domain.model.LutSortOrder
import com.example.domain.model.SampleScene
import com.example.ui.ExploreFilterState
import com.example.ui.adaptive.LocalLutWindowInfo
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LutGridCard
import com.example.ui.components.MultiLutCompareDialog
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ShimmerSkeleton
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LocalIsDarkMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    luts: List<LutItem>,
    filter: ExploreFilterState,
    isLoading: Boolean,
    isOnline: Boolean,
    isIndonesian: Boolean,
    strings: LutStrings,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (LutCategory?) -> Unit,
    onProfileChange: (InputProfile?) -> Unit,
    onSortChange: (LutSortOrder) -> Unit,
    onClearFilters: () -> Unit,
    onOpenLut: (String) -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onDownload: (LutItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onBatchDownloadZip: (List<LutItem>) -> Unit,
    onOpenInStudio: (String) -> Unit = {},
    onSaveCollage: (Bitmap, List<String>) -> Unit = { _, _ -> },
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val isDark = LocalIsDarkMode.current
    val windowInfo = LocalLutWindowInfo.current
    val hPad = windowInfo.horizontalPadding
    val gridState = rememberLazyGridState()
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val fieldBg = if (isDark) Color(0xFF171C28) else LabSurface
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White

    var showMultiCompare by remember { mutableStateOf(false) }
    var compareSample by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(showMultiCompare) {
        if (showMultiCompare && compareSample == null) {
            compareSample = previewEngine.loadSampleBitmap(SampleScene.PORTRAIT, maxWidth = 600)
        }
    }

    val filtered = remember(luts, filter) {
        val q = filter.query.trim().lowercase()
        val base = luts.filter { item ->
            !item.isHidden &&
                (filter.selectedCategory == null || item.category == filter.selectedCategory) &&
                (filter.selectedProfile == null || item.inputProfile == filter.selectedProfile) &&
                (q.isEmpty() ||
                    item.name.lowercase().contains(q) ||
                    item.description.lowercase().contains(q) ||
                    item.category.labelId.lowercase().contains(q) ||
                    item.category.labelEn.lowercase().contains(q) ||
                    item.tags.any { it.lowercase().contains(q) })
        }
        when (filter.sortOrder) {
            LutSortOrder.POPULAR -> base.sortedByDescending { it.popularityScore }
            LutSortOrder.NEWEST -> base.sortedByDescending { it.addedAtMillis }
            LutSortOrder.NAME -> base.sortedBy { it.name.lowercase() }
        }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        // Header + Search (FlowRow wraps cleanly at 320dp or 200% font scale)
        Column(modifier = Modifier.padding(horizontal = hPad, vertical = 12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.navExplore,
                    style = MaterialTheme.typography.displayLarge,
                    color = inkPrimary
                )
                if (filtered.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { showMultiCompare = true },
                            shape = CircleShape,
                            color = accentBg,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("explore_compare_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.GridView, contentDescription = null, tint = accentFg, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isIndonesian) "Bandingkan" else "Compare",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentFg,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = { onBatchDownloadZip(filtered) },
                            shape = CircleShape,
                            color = fieldBg,
                            border = BorderStroke(1.dp, if (isDark) Color(0x26FFFFFF) else Color(0x1F0E1530)),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("batch_zip_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "ZIP (${filtered.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (!isOnline) {
                Spacer(Modifier.height(8.dp))
                OfflineBanner(text = strings.offlineNotice)
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = filter.query,
                onValueChange = onQueryChange,
                placeholder = { Text(strings.searchPlaceholder, color = inkSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = inkPrimary) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = inkPrimary)
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = fieldBg,
                    unfocusedContainerColor = fieldBg,
                    focusedBorderColor = inkPrimary,
                    unfocusedBorderColor = if (isDark) Color(0x26FFFFFF) else Color(0x1F0E1530),
                    focusedTextColor = inkPrimary,
                    unfocusedTextColor = inkPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("explore_search_input")
            )
        }

        // Category filter row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filter.selectedCategory == null,
                    onClick = { onCategoryChange(null) },
                    label = { Text(strings.filterAll) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LabBlack,
                        selectedLabelColor = Color.White
                    )
                )
            }
            items(LutCategory.entries, key = { it.name }) { cat ->
                FilterChip(
                    selected = filter.selectedCategory == cat,
                    onClick = { onCategoryChange(if (filter.selectedCategory == cat) null else cat) },
                    label = { Text(cat.label(isIndonesian)) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LabBlack,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Profile + Sort row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filter.selectedProfile == InputProfile.LOG,
                    onClick = { onProfileChange(if (filter.selectedProfile == InputProfile.LOG) null else InputProfile.LOG) },
                    label = { Text("LOG") },
                    shape = CircleShape
                )
            }
            item {
                FilterChip(
                    selected = filter.sortOrder == LutSortOrder.POPULAR,
                    onClick = { onSortChange(LutSortOrder.POPULAR) },
                    label = { Text(strings.sortPopular) },
                    shape = CircleShape
                )
            }
            item {
                FilterChip(
                    selected = filter.sortOrder == LutSortOrder.NEWEST,
                    onClick = { onSortChange(LutSortOrder.NEWEST) },
                    label = { Text(strings.sortNewest) },
                    shape = CircleShape
                )
            }
            item {
                FilterChip(
                    selected = filter.sortOrder == LutSortOrder.NAME,
                    onClick = { onSortChange(LutSortOrder.NAME) },
                    label = { Text(strings.sortName) },
                    shape = CircleShape
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Adaptive 1..5 column Grid
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(windowInfo.gridColumns),
            contentPadding = PaddingValues(
                start = hPad,
                end = hPad,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding()
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (isLoading) {
                items(windowInfo.gridColumns * 3) {
                    ShimmerSkeleton(modifier = Modifier.fillMaxWidth().height(230.dp))
                }
            } else if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Rounded.SearchOff,
                        title = strings.emptyExplore,
                        subtitle = strings.emptyExploreDesc,
                        actionLabel = strings.clearFilter,
                        onAction = onClearFilters
                    )
                }
            } else {
                items(filtered, key = { it.id }) { lut ->
                    LutGridCard(
                        item = lut,
                        strings = strings,
                        isIndonesian = isIndonesian,
                        previewEngine = previewEngine,
                        lutProvider = { lutProvider(lut) },
                        onClick = { onOpenLut(lut.id) },
                        onToggleFavorite = { onToggleFavorite(lut) },
                        onDownload = { onDownload(lut) },
                        onCancelDownload = { onCancelDownload(lut.id) }
                    )
                }
            }
        }
    }

    if (showMultiCompare && filtered.isNotEmpty()) {
        MultiLutCompareDialog(
            sourceBitmap = compareSample,
            allLuts = filtered,
            initialSelectedIds = filtered.take(4).map { it.id },
            intensity = 85f,
            isIndonesian = isIndonesian,
            lutProvider = lutProvider,
            onApplyLut = { onOpenInStudio(it.id) },
            onToggleFavorite = onToggleFavorite,
            onSaveCollage = onSaveCollage,
            onDismiss = { showMultiCompare = false }
        )
    }
}
