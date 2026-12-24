package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preview.LutPreviewEngine
import com.example.data.repository.ReferencePhoto
import com.example.domain.lut.CubeLut
import com.example.domain.model.DownloadStatus
import com.example.domain.model.LutCategory
import com.example.domain.model.LutFolder
import com.example.domain.model.LutItem
import com.example.domain.model.SampleScene
import com.example.ui.adaptive.LocalLutWindowInfo
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LutGridCard
import com.example.ui.components.PresetRemixDialog
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.ReferenceGalleryContent
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LocalIsDarkMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionScreen(
    allLuts: List<LutItem>,
    folders: List<LutFolder>,
    isIndonesian: Boolean,
    strings: LutStrings,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    onOpenLut: (String) -> Unit,
    onToggleFavorite: (LutItem) -> Unit,
    onDownload: (LutItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onImportUri: (Uri, String) -> Unit,
    onExportZip: (List<LutItem>, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    references: List<ReferencePhoto> = emptyList(),
    onImportReference: (Uri, String, String, List<String>) -> Unit = { _, _, _, _ -> },
    onDeleteReference: (ReferencePhoto) -> Unit = {},
    loadReferenceBitmap: suspend (ReferencePhoto) -> Bitmap? = { null },
    onSaveGeneratedLut: (String, LutCategory, CubeLut, String) -> Unit = { _, _, _, _ -> },
    onOpenColorMatch: (ReferencePhoto) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkMode.current
    val windowInfo = LocalLutWindowInfo.current
    val hPad = windowInfo.horizontalPadding
    val gridState = rememberLazyGridState()
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val outlineInk = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val cardSurface = if (isDark) Color(0xFF171C28) else LabSurface
    val tabAccent = if (isDark) Color(0xFFF3F6FC) else LabBlue

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var openedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var showRemixDialog by remember { mutableStateOf(false) }
    var remixSampleBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(showRemixDialog) {
        if (showRemixDialog && remixSampleBitmap == null) {
            remixSampleBitmap = previewEngine.loadSampleBitmap(SampleScene.PORTRAIT, maxWidth = 640)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "imported.cube"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx) ?: name
                }
            }
            onImportUri(uri, name)
        }
    }

    val favorites = remember(allLuts) { allLuts.filter { it.isFavorite && !it.isHidden } }
    val downloads = remember(allLuts) { allLuts.filter { it.downloadStatus == DownloadStatus.COMPLETED && !it.isHidden } }
    val imported = remember(allLuts) { allLuts.filter { it.isImported && !it.isHidden } }

    val tabs = listOf(
        "${strings.collectionFavorites} (${favorites.size})",
        "${strings.collectionFolders} (${folders.size})",
        "${strings.collectionDownloads} (${downloads.size})",
        "${strings.collectionImported} (${imported.size})",
        "${if (isIndonesian) "Referensi" else "References"} (${references.size})"
    )

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        // Header + Import / Remix / Export ZIP actions (FlowRow wraps cleanly at 320dp or 200% font scale)
        Column(modifier = Modifier.padding(horizontal = hPad, vertical = 12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.navCollection, style = MaterialTheme.typography.displayLarge, color = inkPrimary)
                OutlinedButton(
                    onClick = { showRemixDialog = true },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.55f)),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("collection_remix_button")
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = outlineInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Remix", color = outlineInk, maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryGradientButton(
                    text = strings.importLut,
                    icon = Icons.Rounded.FileUpload,
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).testTag("collection_import_button")
                )
                OutlinedButton(
                    onClick = {
                        val pack = when (selectedTab) {
                            0 -> favorites
                            2 -> downloads
                            3 -> imported
                            else -> favorites
                        }
                        onExportZip(pack, "lutstudio_koleksi.zip")
                    },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("collection_export_zip_button")
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = outlineInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportZip, color = outlineInk, maxLines = 1)
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 20.dp,
            containerColor = Color.Transparent,
            contentColor = tabAccent
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = {
                        selectedTab = idx
                        openedFolderId = null
                    },
                    text = { Text(title, maxLines = 1, color = if (selectedTab == idx) inkPrimary else inkSecondary) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (selectedTab == 4) {
            ReferenceGalleryContent(
                references = references,
                activeEditorBitmap = remixSampleBitmap,
                isIndonesian = isIndonesian,
                onImportReference = onImportReference,
                onDeleteReference = onDeleteReference,
                onSendToColorMatch = { ref -> onOpenColorMatch(ref) },
                loadRefBitmap = loadReferenceBitmap,
                contentPadding = contentPadding
            )
        } else if (selectedTab == 1 && openedFolderId == null) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, bottom = contentPadding.calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedButton(
                        onClick = { showCreateFolderDialog = true },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, outlineInk.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = outlineInk)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.createFolder, color = outlineInk)
                    }
                }
                if (folders.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.Folder,
                            title = strings.collectionFolders,
                            subtitle = strings.emptyFolders
                        )
                    }
                } else {
                    items(folders, key = { it.id }) { folder ->
                        Surface(
                            onClick = { openedFolderId = folder.id },
                            shape = RoundedCornerShape(20.dp),
                            color = cardSurface,
                            border = BorderStroke(1.dp, if (isDark) Color(0x22FFFFFF) else Color(0x160E1530)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = tabAccent, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = inkPrimary)
                                    Text("${folder.lutIds.size} LUT", style = MaterialTheme.typography.labelMedium, color = inkSecondary)
                                }
                                IconButton(onClick = { onDeleteFolder(folder.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.adminDelete, tint = LabCoral)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val activeList = when (selectedTab) {
                0 -> favorites
                1 -> {
                    val f = folders.find { it.id == openedFolderId }
                    allLuts.filter { it.id in (f?.lutIds.orEmpty()) }
                }
                2 -> downloads
                else -> imported
            }
            val emptyMsg = when (selectedTab) {
                0 -> strings.emptyFavorites
                2 -> strings.emptyDownloads
                3 -> strings.emptyImported
                else -> strings.emptyFolders
            }
            val emptyIcon = when (selectedTab) {
                0 -> Icons.Rounded.FavoriteBorder
                2 -> Icons.Rounded.DownloadDone
                else -> Icons.Rounded.Folder
            }

            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(windowInfo.gridColumns),
                contentPadding = PaddingValues(
                    start = hPad, end = hPad, bottom = contentPadding.calculateBottomPadding()
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (activeList.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStateView(icon = emptyIcon, title = emptyMsg, subtitle = "")
                    }
                } else {
                    items(activeList, key = { it.id }) { lut ->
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
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text(strings.createFolder) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text("Mis. Vlog Bali 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateFolder(newFolderName)
                        newFolderName = ""
                        showCreateFolderDialog = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showRemixDialog) {
        PresetRemixDialog(
            initialLut = favorites.firstOrNull() ?: allLuts.firstOrNull { !it.isHidden },
            allLuts = allLuts,
            previewSource = remixSampleBitmap,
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
}
