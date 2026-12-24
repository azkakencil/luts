package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.repository.ReferencePhoto
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode
import java.io.File

/**
 * Section 3.6 — Reusable Reference Gallery Content (used in both My LUTs tab & Editor dialog).
 * Displays saved reference photos, album filters, 5 dominant color swatches, side-by-side
 * compare preview, and "Color Match" handoff.
 */
@Composable
fun ReferenceGalleryContent(
    references: List<ReferencePhoto>,
    activeEditorBitmap: Bitmap?,
    isIndonesian: Boolean,
    onImportReference: (Uri, String, String, List<String>) -> Unit,
    onDeleteReference: (ReferencePhoto) -> Unit,
    onSendToColorMatch: (ReferencePhoto) -> Unit,
    loadRefBitmap: suspend (ReferencePhoto) -> Bitmap?,
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val isDark = LocalIsDarkMode.current
    val cardBg = if (isDark) Color(0xFF171C28) else Color.White
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White
    val hairline = if (isDark) Color(0x22FFFFFF) else Color(0x160E1530)

    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingName by remember { mutableStateOf("Referensi") }
    var pendingAlbum by remember { mutableStateOf("Cinematic") }
    var pendingTags by remember { mutableStateOf("hangat, film") }
    var compareTarget by remember { mutableStateOf<ReferencePhoto?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            pendingName = "Ref ${references.size + 1}"
        }
    }

    val albums = remember(references) {
        references.map { it.album }.distinct().sorted()
    }
    val visible = remember(references, selectedAlbum) {
        if (selectedAlbum == null) references else references.filter { it.album == selectedAlbum }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Import + album chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isIndonesian) "Galeri Referensi" else "Reference Gallery",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = inkPrimary
                )
                Text(
                    text = if (isIndonesian) "5 warna dominan diekstrak otomatis" else "Auto-extracts 5 dominant swatches",
                    style = MaterialTheme.typography.labelSmall,
                    color = inkSecondary
                )
            }
            Surface(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = CircleShape,
                color = accentBg,
                modifier = Modifier.heightIn(min = 48.dp).testTag("ref_import_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = accentFg, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isIndonesian) "Tambah" else "Import",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = accentFg
                    )
                }
            }
        }

        if (albums.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    val sel = selectedAlbum == null
                    Surface(
                        onClick = { selectedAlbum = null },
                        shape = CircleShape,
                        color = if (sel) accentBg else cardBg,
                        border = BorderStroke(1.dp, if (sel) accentBg else hairline),
                        modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 36.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Text(if (isIndonesian) "Semua" else "All", style = MaterialTheme.typography.labelSmall, color = if (sel) accentFg else inkPrimary)
                        }
                    }
                }
                items(albums) { alb ->
                    val sel = selectedAlbum == alb
                    Surface(
                        onClick = { selectedAlbum = if (sel) null else alb },
                        shape = CircleShape,
                        color = if (sel) accentBg else cardBg,
                        border = BorderStroke(1.dp, if (sel) accentBg else hairline),
                        modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 36.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Text(alb, style = MaterialTheme.typography.labelSmall, color = if (sel) accentFg else inkPrimary)
                        }
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = inkSecondary, modifier = Modifier.size(44.dp))
                    Text(
                        text = if (isIndonesian) "Belum ada foto referensi" else "No reference photos yet",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = inkPrimary
                    )
                    Text(
                        text = if (isIndonesian) "Impor foto acuan gaya warna untuk melihat 5 warna dominan & dipakai di Smart Color Match."
                        else "Import a mood reference to extract 5 dominant colors and run Smart Color Match.",
                        style = MaterialTheme.typography.bodySmall,
                        color = inkSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(visible, key = { it.id }) { ref ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, hairline),
                        modifier = Modifier.fillMaxWidth().testTag("ref_card_${ref.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = File(ref.filePath),
                                    contentDescription = ref.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = ref.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(ref.album)
                                            if (ref.tags.isNotEmpty()) {
                                                append(" · ")
                                                append(ref.tags.joinToString(", ") { "#$it" })
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    // 5 Dominant color swatches
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ref.paletteHex.take(5).forEach { hex ->
                                            val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(parsed)
                                                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteReference(ref) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = LabCoral)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { compareTarget = ref },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, hairline),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Compare, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (isIndonesian) "Bandingkan" else "Compare", color = inkPrimary, maxLines = 1)
                                }
                                Button(
                                    onClick = { onSendToColorMatch(ref) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ref_match_${ref.id}")
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = accentFg, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Color Match", color = accentFg, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Metadata dialog after picking a reference photo
    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            containerColor = if (isDark) Color(0xFF1A202E) else Color.White,
            title = { Text(if (isIndonesian) "Simpan Foto Referensi" else "Save Reference Photo", color = inkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pendingName,
                        onValueChange = { pendingName = it },
                        label = { Text(if (isIndonesian) "Nama" else "Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pendingAlbum,
                        onValueChange = { pendingAlbum = it },
                        label = { Text(if (isIndonesian) "Album" else "Album") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pendingTags,
                        onValueChange = { pendingTags = it },
                        label = { Text(if (isIndonesian) "Tag (pisahkan koma)" else "Tags (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tags = pendingTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        onImportReference(uri, pendingName.trim().ifBlank { "Referensi" }, pendingAlbum.trim().ifBlank { "Umum" }, tags)
                        pendingUri = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg),
                    shape = CircleShape
                ) {
                    Text(if (isIndonesian) "Simpan" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUri = null }) {
                    Text(if (isIndonesian) "Batal" else "Cancel", color = inkSecondary)
                }
            }
        )
    }

    // Side-by-side compare dialog
    compareTarget?.let { target ->
        var refBmp by remember(target.id) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(target.id) { refBmp = loadRefBitmap(target) }
        AlertDialog(
            onDismissRequest = { compareTarget = null },
            containerColor = if (isDark) Color(0xFF1A202E) else Color.White,
            title = { Text(target.name, color = inkPrimary) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF141820))) {
                            refBmp?.let {
                                Image(bitmap = it.asImageBitmap(), contentDescription = target.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(if (isIndonesian) "Referensi" else "Reference", style = MaterialTheme.typography.labelSmall, color = inkSecondary)
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF141820))) {
                            activeEditorBitmap?.let {
                                Image(bitmap = it.asImageBitmap(), contentDescription = "Active Photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(if (isIndonesian) "Foto Anda" else "Your Photo", style = MaterialTheme.typography.labelSmall, color = inkSecondary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        compareTarget = null
                        onSendToColorMatch(target)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg)
                ) {
                    Text("Color Match")
                }
            },
            dismissButton = {
                TextButton(onClick = { compareTarget = null }) {
                    Text(if (isIndonesian) "Tutup" else "Close", color = inkSecondary)
                }
            }
        )
    }
}

@Composable
fun ReferenceGalleryDialog(
    references: List<ReferencePhoto>,
    activeEditorBitmap: Bitmap?,
    isIndonesian: Boolean,
    onImportReference: (Uri, String, String, List<String>) -> Unit,
    onDeleteReference: (ReferencePhoto) -> Unit,
    onSendToColorMatch: (ReferencePhoto) -> Unit,
    loadRefBitmap: suspend (ReferencePhoto) -> Bitmap?,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isDark) Color(0xFF0E1117) else Color(0xFFF4F7FC))
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary)
                }
                Text(
                    text = if (isIndonesian) "Referensi Warna" else "Color References",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
                )
            }
            ReferenceGalleryContent(
                references = references,
                activeEditorBitmap = activeEditorBitmap,
                isIndonesian = isIndonesian,
                onImportReference = onImportReference,
                onDeleteReference = onDeleteReference,
                onSendToColorMatch = { ref ->
                    onDismiss()
                    onSendToColorMatch(ref)
                },
                loadRefBitmap = loadRefBitmap,
                contentPadding = PaddingValues(bottom = 24.dp)
            )
        }
    }
}
