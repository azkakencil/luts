package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.cloud.CloudSyncState
import com.example.data.io.SafeFileManager
import com.example.data.lut.HaldLutCodec
import com.example.data.preview.LutPreviewEngine
import com.example.domain.lut.CubeLut
import com.example.domain.lut.CubeParser
import com.example.domain.lut.LutParseResult
import com.example.domain.model.InputProfile
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.domain.model.SampleScene
import com.example.ui.AdminSessionState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlassDropletSlider
import com.example.ui.components.GlassSurface
import com.example.ui.components.LutPreviewThumbnail
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.strings.LutStrings
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueShadow
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabInkTertiary
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.LabSurfaceSubtle
import com.example.ui.theme.LabViolet
import com.example.ui.theme.PrimaryLabGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val VERIFIED_ADMIN_EMAIL = "kholifsmartgadget@gmail.com"

private enum class AdminFilter(val labelId: String, val labelEn: String) {
    ALL("Semua", "All"),
    CLOUD("Cloud Live", "Cloud Live"),
    LOCAL("Lokal", "Local"),
    HIDDEN("Disembunyikan", "Hidden");

    fun label(isIndonesian: Boolean) = if (isIndonesian) labelId else labelEn
}

data class AdminLutDraft(
    val name: String,
    val description: String,
    val category: LutCategory,
    val tagsRaw: String,
    val author: String,
    val license: String,
    val inputProfile: InputProfile,
    val recommendedIntensity: Int,
    val sample: SampleScene,
    val cubeBytes: ByteArray?,
    val cubeFileName: String?,
    val previewUri: String?,
    val publishToCloud: Boolean,
    val existingId: String?
)

private sealed interface FileValidationState {
    data object Idle : FileValidationState
    data object Validating : FileValidationState
    data class Valid(
        val lut: CubeLut,
        val fileName: String,
        val sizeKb: Int,
        val sha8: String,
        val willCompactForCloud: Boolean
    ) : FileValidationState
    data class Invalid(val message: String) : FileValidationState
}

@Composable
fun AdminPanelScreen(
    allLuts: List<LutItem>,
    adminSession: AdminSessionState,
    cloudSyncState: CloudSyncState,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend (LutItem) -> CubeLut,
    isIndonesian: Boolean,
    strings: LutStrings,
    onBack: () -> Unit,
    onLockAdmin: () -> Unit,
    onRefreshSync: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSaveLut: (AdminLutDraft) -> Unit,
    onPublishToCloud: (LutItem) -> Unit,
    onToggleHidden: (LutItem) -> Unit,
    onDeleteLut: (LutItem) -> Unit
) {
    BackHandler { onBack() }

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(AdminFilter.ALL) }
    var showEditor by remember { mutableStateOf(false) }
    var editingLut by remember { mutableStateOf<LutItem?>(null) }
    var deleteConfirmLut by remember { mutableStateOf<LutItem?>(null) }

    val cloudLiveCount = remember(allLuts) { allLuts.count { it.isCloud && !it.isHidden } }
    val hiddenCount = remember(allLuts) { allLuts.count { it.isHidden } }
    val localCount = remember(allLuts) { allLuts.count { !it.isCloud } }

    val isSignedIn = !adminSession.cloudUserEmail.isNullOrBlank()
    val isServerAdminEmail = adminSession.cloudUserEmail?.equals(VERIFIED_ADMIN_EMAIL, ignoreCase = true) == true

    val filteredLuts = remember(allLuts, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        allLuts
            .filter { lut ->
                when (activeFilter) {
                    AdminFilter.ALL -> true
                    AdminFilter.CLOUD -> lut.isCloud && !lut.isHidden
                    AdminFilter.LOCAL -> !lut.isCloud
                    AdminFilter.HIDDEN -> lut.isHidden
                }
            }
            .filter { lut ->
                q.isEmpty() ||
                    lut.name.lowercase().contains(q) ||
                    lut.category.labelId.lowercase().contains(q) ||
                    lut.category.labelEn.lowercase().contains(q) ||
                    lut.author.lowercase().contains(q) ||
                    lut.tags.any { it.lowercase().contains(q) }
            }
            .sortedWith(
                compareByDescending<LutItem> { it.isCloud }
                    .thenByDescending { it.addedAtMillis }
            )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Sleek Command Center Header Card
        item {
            AdminCommandHeaderCard(
                cloudSyncState = cloudSyncState,
                isIndonesian = isIndonesian,
                onBack = onBack,
                onRefreshSync = onRefreshSync,
                onLockAdmin = {
                    onLockAdmin()
                    onBack()
                }
            )
        }

        // Honest sync error banner if Firestore listener encounters an issue
        if (cloudSyncState is CloudSyncState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = LabCoral.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, LabCoral.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFBE123C), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isIndonesian) "Sinkronisasi cloud terganggu" else "Cloud sync interrupted",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF881337)
                            )
                            Text(
                                text = cloudSyncState.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9F1239),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onRefreshSync) {
                            Text(if (isIndonesian) "Coba Lagi" else "Retry", color = Color(0xFFBE123C))
                        }
                    }
                }
            }
        }

        // 2. Three Compact Glass Metric Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminMetricCard(
                    label = if (isIndonesian) "Total LUT" else "Total LUTs",
                    value = allLuts.size.toString(),
                    accent = LabBlue,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    label = "Cloud Live",
                    value = cloudLiveCount.toString(),
                    accent = LabEmerald,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    label = if (isIndonesian) "Tersembunyi" else "Hidden",
                    value = hiddenCount.toString(),
                    accent = LabAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Google Admin Cloud Auth & Live Publishing Card
        item {
            AdminCloudAuthCard(
                cloudUserEmail = adminSession.cloudUserEmail,
                isSignedIn = isSignedIn,
                isServerAdminEmail = isServerAdminEmail,
                isIndonesian = isIndonesian,
                onSignInGoogle = onSignInGoogle,
                onSignOutGoogle = onSignOutGoogle
            )
        }

        // 4. Prominent Primary Action CTA
        item {
            PrimaryGradientButton(
                text = if (isSignedIn) {
                    if (isIndonesian) "Tambah & Terbitkan LUT Baru" else "Add & Publish New LUT"
                } else {
                    if (isIndonesian) "Tambah LUT Baru" else "Add New LUT"
                },
                icon = Icons.Rounded.Add,
                onClick = {
                    editingLut = null
                    showEditor = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_add_lut_button")
            )
        }

        // 5. Search & Filter Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (isIndonesian) "Cari nama, kategori, pembuat, atau tag..." else "Search name, category, author, or tag...",
                            color = LabInkTertiary
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = LabInkSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = LabInkSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LabSurface,
                        unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
                        focusedBorderColor = LabBlue,
                        unfocusedBorderColor = LabOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AdminFilter.entries) { filter ->
                        val count = when (filter) {
                            AdminFilter.ALL -> allLuts.size
                            AdminFilter.CLOUD -> cloudLiveCount
                            AdminFilter.LOCAL -> localCount
                            AdminFilter.HIDDEN -> hiddenCount
                        }
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    "${filter.label(isIndonesian)} ($count)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LabBlue.copy(alpha = 0.14f),
                                selectedLabelColor = LabBlue,
                                containerColor = Color.White.copy(alpha = 0.8f),
                                labelColor = LabInkSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = LabOutline,
                                selectedBorderColor = LabBlue.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 6. Visual LUT Catalog Cards
        if (filteredLuts.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.AutoAwesome,
                    title = if (isIndonesian) "Tidak ada LUT ditemukan" else "No LUTs found",
                    subtitle = if (isIndonesian) "Ubah kata kunci pencarian atau pilih filter lain." else "Try changing your search query or filter.",
                    actionLabel = if (searchQuery.isNotEmpty() || activeFilter != AdminFilter.ALL) {
                        if (isIndonesian) "Reset Filter" else "Reset Filters"
                    } else null,
                    onAction = if (searchQuery.isNotEmpty() || activeFilter != AdminFilter.ALL) {
                        {
                            searchQuery = ""
                            activeFilter = AdminFilter.ALL
                        }
                    } else null
                )
            }
        } else {
            items(filteredLuts, key = { it.id }) { lut ->
                AdminLutCatalogCard(
                    lut = lut,
                    isIndonesian = isIndonesian,
                    isAdminSignedIn = isSignedIn,
                    strings = strings,
                    previewEngine = previewEngine,
                    lutProvider = { lutProvider(lut) },
                    onPublish = { onPublishToCloud(lut) },
                    onToggleHidden = { onToggleHidden(lut) },
                    onEdit = {
                        editingLut = lut
                        showEditor = true
                    },
                    onDelete = { deleteConfirmLut = lut }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // Spacious ModalBottomSheet Editor
    if (showEditor) {
        AdminLutEditorSheet(
            editingLut = editingLut,
            isAdminSignedIn = isSignedIn,
            isServerAdminEmail = isServerAdminEmail,
            isIndonesian = isIndonesian,
            previewEngine = previewEngine,
            existingLutProvider = { item -> lutProvider(item) },
            onDismiss = { showEditor = false },
            onSave = { draft ->
                onSaveLut(draft)
                showEditor = false
            }
        )
    }

    // Delete Confirmation Dialog
    deleteConfirmLut?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmLut = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(28.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(LabCoral.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = LabCoral)
                }
            },
            title = {
                Text(
                    if (isIndonesian) "Hapus LUT?" else "Delete LUT?",
                    style = MaterialTheme.typography.titleLarge,
                    color = LabInkPrimary
                )
            },
            text = {
                Text(
                    text = if (target.isCloud) {
                        if (isIndonesian) "\"${target.name}\" akan dihapus dari katalog lokal dan otomatis hilang dari semua perangkat lain."
                        else "\"${target.name}\" will be removed locally and automatically deleted from all other devices."
                    } else {
                        "${target.name}\n\n${strings.adminConfirmDelete}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabInkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLut(target)
                        deleteConfirmLut = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LabCoral),
                    shape = CircleShape,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_confirm_delete_button")
                ) {
                    Text(strings.adminDelete, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmLut = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.cancel, color = LabInkSecondary)
                }
            }
        )
    }
}

@Composable
private fun AdminCommandHeaderCard(
    cloudSyncState: CloudSyncState,
    isIndonesian: Boolean,
    onBack: () -> Unit,
    onRefreshSync: () -> Unit,
    onLockAdmin: () -> Unit
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        alpha = 0.80f,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("admin_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LabInkPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(PrimaryLabGradient, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isIndonesian) "Admin Studio" else "Admin Studio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = LabInkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isIndonesian) "Sinkronisasi katalog real-time" else "Real-time catalog publishing",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefreshSync,
                    modifier = Modifier.testTag("admin_refresh_sync_button")
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = if (isIndonesian) "Sinkronkan sekarang" else "Sync now",
                        tint = LabBlue
                    )
                }
                IconButton(
                    onClick = onLockAdmin,
                    modifier = Modifier.testTag("admin_lock_session_button")
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = if (isIndonesian) "Kunci sesi admin" else "Lock admin session",
                        tint = LabInkSecondary
                    )
                }
            }

            // Live pulsing cloud sync pill
            LiveSyncStatusPill(cloudSyncState = cloudSyncState, isIndonesian = isIndonesian)
        }
    }
}

@Composable
private fun LiveSyncStatusPill(
    cloudSyncState: CloudSyncState,
    isIndonesian: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sync_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val (dotColor, bgColor, borderColor, text) = when (cloudSyncState) {
        is CloudSyncState.Live -> {
            val timeStr = remember(cloudSyncState.lastUpdatedMillis) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(cloudSyncState.lastUpdatedMillis))
            }
            Quad(
                LabEmerald,
                LabEmerald.copy(alpha = 0.12f),
                LabEmerald.copy(alpha = 0.35f),
                if (isIndonesian) "LIVE · ${cloudSyncState.syncedCount} LUT cloud tersinkron ($timeStr)"
                else "LIVE · ${cloudSyncState.syncedCount} cloud LUTs synced ($timeStr)"
            )
        }
        is CloudSyncState.Connecting -> Quad(
            LabBlue,
            LabBlue.copy(alpha = 0.11f),
            LabBlue.copy(alpha = 0.32f),
            if (isIndonesian) "Menyambungkan ke Firestore..." else "Connecting to Firestore..."
        )
        is CloudSyncState.Error -> Quad(
            LabCoral,
            LabCoral.copy(alpha = 0.12f),
            LabCoral.copy(alpha = 0.35f),
            if (isIndonesian) "Offline / Sinkronisasi tertunda" else "Offline / Sync paused"
        )
        is CloudSyncState.Idle -> Quad(
            LabInkTertiary,
            LabSurfaceSubtle,
            LabOutline,
            if (isIndonesian) "Menunggu sinkronisasi..." else "Waiting for sync..."
        )
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .alpha(if (cloudSyncState is CloudSyncState.Live || cloudSyncState is CloudSyncState.Connecting) pulseAlpha else 1f)
                    .background(dotColor, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LabInkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = when (cloudSyncState) {
                    is CloudSyncState.Live -> Icons.Rounded.Sync
                    is CloudSyncState.Error -> Icons.Rounded.CloudOff
                    else -> Icons.Rounded.CloudDone
                },
                contentDescription = null,
                tint = dotColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun AdminMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(20.dp), ambientColor = LabBlueShadow, spotColor = LabBlueShadow),
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(4.dp)
                    .background(accent, CircleShape)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = LabInkPrimary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = LabInkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminCloudAuthCard(
    cloudUserEmail: String?,
    isSignedIn: Boolean,
    isServerAdminEmail: Boolean,
    isIndonesian: Boolean,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            isServerAdminEmail -> LabEmerald.copy(alpha = 0.42f)
            isSignedIn -> LabAmber.copy(alpha = 0.45f)
            else -> LabBlue.copy(alpha = 0.24f)
        },
        label = "auth_border"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = LabBlueShadow, spotColor = LabBlueShadow),
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            brush = when {
                                isServerAdminEmail -> Brush.linearGradient(listOf(LabEmerald, LabCyan))
                                isSignedIn -> Brush.linearGradient(listOf(LabAmber, LabCoral))
                                else -> Brush.linearGradient(listOf(LabBlue, LabViolet))
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isServerAdminEmail -> Icons.Rounded.VerifiedUser
                            isSignedIn -> Icons.Rounded.WarningAmber
                            else -> Icons.Rounded.CloudUpload
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSignedIn) cloudUserEmail.orEmpty() else {
                            if (isIndonesian) "Publikasi Cloud Otomatis" else "Automatic Cloud Publishing"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = LabInkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    if (isServerAdminEmail) {
                        Surface(
                            shape = CircleShape,
                            color = LabEmerald.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isIndonesian) "Admin Terverifikasi · Auto-Sync Aktif" else "Verified Admin · Auto-Sync On",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF047857),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    } else if (isSignedIn) {
                        Surface(
                            shape = CircleShape,
                            color = LabAmber.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isIndonesian) "Bukan email admin server" else "Not the server admin email",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = if (isIndonesian) "Mode lokal · Belum login Google Admin" else "Local mode · Not signed in",
                            style = MaterialTheme.typography.labelMedium,
                            color = LabInkSecondary
                        )
                    }
                }
            }

            Text(
                text = when {
                    isServerAdminEmail -> if (isIndonesian)
                        "Setiap LUT yang Anda simpan, ubah, sembunyikan, atau hapus akan otomatis disinkronkan secara real-time ke semua perangkat."
                    else "Every LUT you publish, update, hide, or delete automatically syncs in real time to all devices."
                    isSignedIn -> if (isIndonesian)
                        "Server hanya mengizinkan publikasi katalog dari akun admin terverifikasi. Gunakan akun admin resmi agar perubahan bisa tersinkron ke perangkat lain."
                    else "Firestore rules only allow catalog writes from the verified admin account."
                    else -> if (isIndonesian)
                        "Login menggunakan akun Google Admin agar setiap LUT baru yang ditambahkan langsung muncul otomatis di perangkat pengguna lain."
                    else "Sign in with Google Admin so every new LUT automatically appears on other devices."
                },
                style = MaterialTheme.typography.bodySmall,
                color = LabInkSecondary
            )

            if (!isSignedIn) {
                Button(
                    onClick = onSignInGoogle,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LabBlack, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_google_signin_button")
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isIndonesian) "Login Google Admin" else "Sign in with Google Admin")
                }
            } else {
                OutlinedButton(
                    onClick = onSignOutGoogle,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, LabOutline),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_google_signout_button")
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = LabInkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isIndonesian) "Keluar Akun Google" else "Sign Out", color = LabInkPrimary)
                }
            }
        }
    }
}

@Composable
private fun AdminLutCatalogCard(
    lut: LutItem,
    isIndonesian: Boolean,
    isAdminSignedIn: Boolean,
    strings: LutStrings,
    previewEngine: LutPreviewEngine,
    lutProvider: suspend () -> CubeLut,
    onPublish: () -> Unit,
    onToggleHidden: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val statusBg = when {
        lut.isHidden -> LabAmber.copy(alpha = 0.16f)
        lut.isCloud -> LabEmerald.copy(alpha = 0.14f)
        else -> LabBlue.copy(alpha = 0.12f)
    }
    val statusFg = when {
        lut.isHidden -> Color(0xFFB45309)
        lut.isCloud -> Color(0xFF047857)
        else -> LabBlue
    }
    val statusText = when {
        lut.isHidden -> if (isIndonesian) "TERSEMBUNYI" else "HIDDEN"
        lut.isCloud -> "CLOUD LIVE"
        else -> if (isIndonesian) "LOKAL" else "LOCAL"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (lut.isHidden) Color(0xFFF3F5FA) else LabSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (lut.isCloud && !lut.isHidden) LabEmerald.copy(alpha = 0.25f) else LabOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (lut.isHidden) 2.dp else 6.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = LabBlueShadow,
                spotColor = LabBlueShadow
            )
            .testTag("admin_lut_card_${lut.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Pure untinted rendered thumbnail
                LutPreviewThumbnail(
                    item = lut,
                    previewEngine = previewEngine,
                    lutProvider = lutProvider,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .alpha(if (lut.isHidden) 0.55f else 1f)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(shape = CircleShape, color = statusBg) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "v${lut.version}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabInkTertiary
                        )
                    }
                    Text(
                        text = lut.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = LabInkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${lut.category.label(isIndonesian)} · ${lut.gridSize}³ · ${lut.format.extension.removePrefix(".").uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = LabOutline.copy(alpha = 0.6f))
            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!lut.isCloud) {
                    TextButton(
                        onClick = onPublish,
                        enabled = isAdminSignedIn,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_publish_button_${lut.id}")
                    ) {
                        Icon(
                            Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = if (isAdminSignedIn) LabBlue else LabInkTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isIndonesian) "Terbitkan" else "Publish",
                            color = if (isAdminSignedIn) LabBlue else LabInkTertiary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = LabEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isIndonesian) "Tersinkron Cloud" else "Cloud Synced",
                            style = MaterialTheme.typography.labelMedium,
                            color = LabInkSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleHidden,
                        modifier = Modifier.testTag("admin_toggle_hidden_${lut.id}")
                    ) {
                        Icon(
                            imageVector = if (lut.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (lut.isHidden) strings.adminShow else strings.adminHide,
                            tint = if (lut.isHidden) LabAmber else LabInkSecondary
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("admin_edit_${lut.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = strings.adminEditLut,
                            tint = LabBlue
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("admin_delete_${lut.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = strings.adminDelete,
                            tint = LabCoral
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminLutEditorSheet(
    editingLut: LutItem?,
    isAdminSignedIn: Boolean,
    isServerAdminEmail: Boolean,
    isIndonesian: Boolean,
    previewEngine: LutPreviewEngine,
    existingLutProvider: suspend (LutItem) -> CubeLut,
    onDismiss: () -> Unit,
    onSave: (AdminLutDraft) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingLut?.id) { mutableStateOf(editingLut?.name.orEmpty()) }
    var description by remember(editingLut?.id) { mutableStateOf(editingLut?.description.orEmpty()) }
    var author by remember(editingLut?.id) { mutableStateOf(editingLut?.author ?: "LutStudio Admin") }
    var license by remember(editingLut?.id) { mutableStateOf(editingLut?.license ?: "CC0 / Bebas Distribusi") }
    var tags by remember(editingLut?.id) { mutableStateOf(editingLut?.tags?.joinToString(", ").orEmpty()) }
    var category by remember(editingLut?.id) { mutableStateOf(editingLut?.category ?: LutCategory.CINEMATIC) }
    var inputProfile by remember(editingLut?.id) { mutableStateOf(editingLut?.inputProfile ?: InputProfile.STANDARD) }
    var sampleScene by remember(editingLut?.id) { mutableStateOf(editingLut?.previewSample ?: SampleScene.LANDSCAPE) }
    var intensity by remember(editingLut?.id) { mutableFloatStateOf((editingLut?.recommendedIntensity ?: 85).toFloat()) }
    var publishToCloud by remember(editingLut?.id, isAdminSignedIn) {
        mutableStateOf(if (editingLut != null) editingLut.isCloud || isAdminSignedIn else isAdminSignedIn)
    }

    var pickedCubeBytes by remember(editingLut?.id) { mutableStateOf<ByteArray?>(null) }
    var pickedCubeName by remember(editingLut?.id) { mutableStateOf<String?>(null) }
    var pickedPreviewUri by remember(editingLut?.id) { mutableStateOf(editingLut?.customPreviewUri) }
    var validationState by remember(editingLut?.id) { mutableStateOf<FileValidationState>(FileValidationState.Idle) }
    var livePreviewBitmap by remember(editingLut?.id) { mutableStateOf<Bitmap?>(null) }

    // Validate picked .cube / .png HALD file on IO dispatcher
    LaunchedEffect(pickedCubeBytes, pickedCubeName) {
        val bytes = pickedCubeBytes ?: run {
            validationState = FileValidationState.Idle
            return@LaunchedEffect
        }
        val fName = pickedCubeName ?: "lut.cube"
        validationState = FileValidationState.Validating
        validationState = withContext(Dispatchers.IO) {
            val isPng = fName.lowercase().endsWith(".png")
            val parsed = if (isPng) {
                HaldLutCodec.parseFromStream(bytes.inputStream(), name.ifBlank { fName })
            } else {
                CubeParser.parse(bytes.toString(Charsets.UTF_8), name.ifBlank { fName })
            }
            when (parsed) {
                is LutParseResult.Success -> {
                    val lut = parsed.lut
                    val hash = SafeFileManager.sha256Hex(bytes).take(8).uppercase()
                    FileValidationState.Valid(
                        lut = lut,
                        fileName = fName,
                        sizeKb = (bytes.size / 1024).coerceAtLeast(1),
                        sha8 = hash,
                        willCompactForCloud = lut.size > 17
                    )
                }
                is LutParseResult.Error -> FileValidationState.Invalid(parsed.message)
            }
        }
    }

    // Live preview render for sample scene (never tinted with glass)
    LaunchedEffect(sampleScene, intensity.toInt(), validationState, editingLut?.id, pickedPreviewUri) {
        if (!pickedPreviewUri.isNullOrBlank()) return@LaunchedEffect
        val validLut = (validationState as? FileValidationState.Valid)?.lut
        val sourceBmp = previewEngine.loadSampleBitmap(sampleScene, maxWidth = 480)
        val cube = validLut ?: editingLut?.let { existingLutProvider(it) }
        livePreviewBitmap = if (cube != null) {
            previewEngine.applyLutToBitmap(sourceBmp, cube, intensity / 100f)
        } else {
            sourceBmp
        }
    }

    val cubePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                var displayName = "lut.cube"
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0 && c.moveToFirst()) displayName = c.getString(i)
                }
                if (bytes != null) {
                    pickedCubeBytes = bytes
                    pickedCubeName = displayName
                    if (name.isBlank()) {
                        name = displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                    }
                }
            }
        }
    }

    val previewPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) pickedPreviewUri = uri.toString()
    }

    val canSave = name.isNotBlank() && validationState !is FileValidationState.Invalid && validationState !is FileValidationState.Validating

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LabSurfaceElevated,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (editingLut == null) {
                            if (isIndonesian) "Tambah LUT Baru" else "Add New LUT"
                        } else {
                            if (isIndonesian) "Ubah LUT" else "Edit LUT"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = LabInkPrimary
                    )
                    Text(
                        text = if (isIndonesian) "Validasi file otomatis & pratinjau langsung" else "Auto file validation & live preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabInkSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = LabInkSecondary)
                }
            }

            // Live Untinted Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(LabSurfaceSubtle)
                    .border(1.dp, LabOutline, RoundedCornerShape(22.dp))
            ) {
                if (!pickedPreviewUri.isNullOrBlank()) {
                    AsyncImage(
                        model = pickedPreviewUri,
                        contentDescription = name.ifBlank { "Preview" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (livePreviewBitmap != null) {
                    Image(
                        bitmap = livePreviewBitmap!!.asImageBitmap(),
                        contentDescription = name.ifBlank { "Preview" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LabBlue, modifier = Modifier.size(28.dp))
                    }
                }

                // Minimal pill badge at top-left
                Surface(
                    shape = CircleShape,
                    color = Color(0xAA0E1530),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (!pickedPreviewUri.isNullOrBlank()) {
                            if (isIndonesian) "Foto Kustom" else "Custom Photo"
                        } else {
                            if (isIndonesian) "Pratinjau Live · ${intensity.toInt()}%" else "Live Preview · ${intensity.toInt()}%"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (!pickedPreviewUri.isNullOrBlank()) {
                    IconButton(
                        onClick = { pickedPreviewUri = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(Color(0xAA0E1530), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Pickers Row: .cube / .png HALD + Custom Preview Photo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { cubePicker.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(18.dp),
                    color = when (validationState) {
                        is FileValidationState.Valid -> LabEmerald.copy(alpha = 0.12f)
                        is FileValidationState.Invalid -> LabCoral.copy(alpha = 0.12f)
                        else -> LabBlue.copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when (validationState) {
                            is FileValidationState.Valid -> LabEmerald.copy(alpha = 0.45f)
                            is FileValidationState.Invalid -> LabCoral.copy(alpha = 0.45f)
                            else -> LabBlue.copy(alpha = 0.30f)
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("admin_pick_cube_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (validationState) {
                                is FileValidationState.Valid -> Icons.Rounded.CheckCircle
                                is FileValidationState.Invalid -> Icons.Rounded.ErrorOutline
                                else -> Icons.Rounded.UploadFile
                            },
                            contentDescription = null,
                            tint = when (validationState) {
                                is FileValidationState.Valid -> LabEmerald
                                is FileValidationState.Invalid -> LabCoral
                                else -> LabBlue
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = pickedCubeName?.take(14) ?: if (isIndonesian) "File .cube / .png" else ".cube / .png File",
                                style = MaterialTheme.typography.labelLarge,
                                color = LabInkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (editingLut != null && pickedCubeName == null) {
                                    "${editingLut.gridSize}³ tersimpan"
                                } else "HALD / 3D LUT",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabInkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        previewPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = if (!pickedPreviewUri.isNullOrBlank()) LabViolet.copy(alpha = 0.12f) else LabSurface,
                    border = BorderStroke(
                        1.dp,
                        if (!pickedPreviewUri.isNullOrBlank()) LabViolet.copy(alpha = 0.4f) else LabOutline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("admin_pick_preview_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = null,
                            tint = LabViolet,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (!pickedPreviewUri.isNullOrBlank()) {
                                    if (isIndonesian) "Foto Dipilih ✓" else "Photo Ready ✓"
                                } else {
                                    if (isIndonesian) "Foto Preview" else "Preview Photo"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = LabInkPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = if (isIndonesian) "Opsional · 320px" else "Optional · 320px",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabInkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Validation feedback box
            when (val v = validationState) {
                is FileValidationState.Validating -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = LabBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isIndonesian) "Memvalidasi struktur LUT..." else "Validating LUT file...", style = MaterialTheme.typography.labelMedium, color = LabInkSecondary)
                    }
                }
                is FileValidationState.Valid -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LabEmerald.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, LabEmerald.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Valid · ${v.lut.size}³ · ${v.sizeKb} KB · SHA ${v.sha8}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF047857)
                            )
                            if (v.willCompactForCloud) {
                                Text(
                                    text = if (isIndonesian) "Ukuran > 17³ otomatis dipadatkan ke 17³ saat dikirim ke Cloud agar langsung aktif di semua perangkat."
                                    else "Grid > 17³ is auto-compacted to 17³ for instant cross-device Firestore sync.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabInkSecondary
                                )
                            }
                        }
                    }
                }
                is FileValidationState.Invalid -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LabCoral.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, LabCoral.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = v.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBE123C),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                FileValidationState.Idle -> Unit
            }

            // Form fields
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = LabSurface,
                unfocusedContainerColor = LabSurface,
                focusedBorderColor = LabBlue,
                unfocusedBorderColor = LabOutline
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (isIndonesian) "Nama LUT *" else "LUT Name *") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_editor_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(if (isIndonesian) "Deskripsi singkat" else "Short description") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text(if (isIndonesian) "Pembuat" else "Author") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = license,
                    onValueChange = { license = it },
                    label = { Text(if (isIndonesian) "Lisensi" else "License") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text(if (isIndonesian) "Tag (pisahkan dengan koma)" else "Tags (comma-separated)") },
                placeholder = { Text("hangat, sinematik, golden hour") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // All 14 Categories
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (isIndonesian) "Kategori" else "Category",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LabInkPrimary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LutCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label(isIndonesian)) },
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Input Profile & Sample Scene
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isIndonesian) "Profil Input" else "Input Profile",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LabInkPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InputProfile.entries.forEach { prof ->
                            FilterChip(
                                selected = inputProfile == prof,
                                onClick = { inputProfile = prof },
                                label = { Text(prof.label(isIndonesian), maxLines = 1) },
                                shape = CircleShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (isIndonesian) "Sampel Preview Default" else "Default Sample Scene",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LabInkPrimary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SampleScene.entries) { sc ->
                        val label = when (sc) {
                            SampleScene.PORTRAIT -> if (isIndonesian) "Potret" else "Portrait"
                            SampleScene.LANDSCAPE -> if (isIndonesian) "Lanskap" else "Landscape"
                            SampleScene.FOOD -> if (isIndonesian) "Makanan" else "Food"
                            SampleScene.NIGHT -> if (isIndonesian) "Malam" else "Night"
                        }
                        FilterChip(
                            selected = sampleScene == sc,
                            onClick = { sampleScene = sc },
                            label = { Text(label) },
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Recommended Intensity Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isIndonesian) "Intensitas Rekomendasi" else "Recommended Intensity",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LabInkPrimary
                    )
                    Text(
                        "${intensity.toInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = LabBlue
                    )
                }
                GlassDropletSlider(
                    value = intensity,
                    onValueChange = { intensity = it },
                    valueRange = 0f..100f,
                    testTag = "admin_editor_intensity_slider"
                )
            }

            // Auto-Publish to Cloud Switch Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (publishToCloud && isAdminSignedIn) LabEmerald.copy(alpha = 0.10f) else LabSurface,
                border = BorderStroke(
                    1.dp,
                    if (publishToCloud && isAdminSignedIn) LabEmerald.copy(alpha = 0.35f) else LabOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { publishToCloud = !publishToCloud }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (publishToCloud && isAdminSignedIn) Icons.Rounded.CloudUpload else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (publishToCloud && isAdminSignedIn) LabEmerald else LabInkSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isIndonesian) "Terbitkan otomatis ke semua perangkat" else "Auto-publish to all devices",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = LabInkPrimary
                        )
                        Text(
                            text = when {
                                !isAdminSignedIn -> if (isIndonesian) "Perlu login Google Admin agar tersinkron ke perangkat lain." else "Requires Google Admin sign-in to sync."
                                !isServerAdminEmail -> if (isIndonesian) "Akun saat ini bukan email admin server." else "Current account is not the server admin."
                                else -> if (isIndonesian) "Langsung tampil real-time di Firestore untuk semua pengguna." else "Appears live via Firestore on every user's device."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LabInkSecondary
                        )
                    }
                    Switch(
                        checked = publishToCloud,
                        onCheckedChange = { publishToCloud = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = LabEmerald),
                        modifier = Modifier.testTag("admin_publish_cloud_switch")
                    )
                }
            }

            // Primary Save Button
            PrimaryGradientButton(
                text = if (publishToCloud && isAdminSignedIn) {
                    if (isIndonesian) "Simpan & Terbitkan ke Cloud" else "Save & Publish to Cloud"
                } else {
                    if (isIndonesian) "Simpan LUT" else "Save LUT"
                },
                icon = if (publishToCloud && isAdminSignedIn) Icons.Rounded.CloudUpload else Icons.Rounded.CheckCircle,
                enabled = canSave,
                onClick = {
                    onSave(
                        AdminLutDraft(
                            name = name.trim(),
                            description = description.trim(),
                            category = category,
                            tagsRaw = tags,
                            author = author.trim(),
                            license = license.trim(),
                            inputProfile = inputProfile,
                            recommendedIntensity = intensity.toInt(),
                            sample = sampleScene,
                            cubeBytes = pickedCubeBytes,
                            cubeFileName = pickedCubeName,
                            previewUri = pickedPreviewUri,
                            publishToCloud = publishToCloud,
                            existingId = editingLut?.id
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_editor_save_button")
            )
        }
    }
}
