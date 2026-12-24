package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.lut.CubeLut
import com.example.domain.lut.LutRemixer
import com.example.domain.lut.RemixLayer
import com.example.domain.lut.RemixMode
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class RemixSlot(val lut: LutItem, val weight: Float)

/**
 * Section 3.7 — Preset Remix Dialog:
 * Combine 2–3 LUTs with custom weights, order, and mode (Blend vs Stack), live preview,
 * and save directly as a 33-point `.cube` file with source attribution metadata.
 */
@Composable
fun PresetRemixDialog(
    initialLut: LutItem?,
    allLuts: List<LutItem>,
    previewSource: Bitmap?,
    isIndonesian: Boolean,
    lutProvider: suspend (LutItem) -> CubeLut,
    onSaveRemixedLut: (name: String, category: LutCategory, cube: CubeLut, sources: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val bgColor = if (isDark) Color(0xFF0E1117) else Color(0xFFF4F7FC)
    val cardBg = if (isDark) Color(0xFF171B24) else Color.White
    val inkPrimary = if (isDark) Color(0xFFF3F6FC) else LabInkPrimary
    val inkSecondary = if (isDark) Color(0xFFA0ABBF) else LabInkSecondary
    val accentBg = if (isDark) Color(0xFFF3F6FC) else LabBlack
    val accentFg = if (isDark) LabBlack else Color.White
    val hairline = if (isDark) Color(0x22FFFFFF) else Color(0x160E1530)

    val visibleLuts = remember(allLuts) { allLuts.filter { !it.isHidden } }
    var slots by remember {
        val seed = mutableListOf<RemixSlot>()
        if (initialLut != null) seed += RemixSlot(initialLut, 0.7f)
        visibleLuts.firstOrNull { it.id != initialLut?.id }?.let { seed += RemixSlot(it, 0.5f) }
        mutableStateOf(seed.toList())
    }
    var remixMode by remember { mutableStateOf(RemixMode.BLEND) }
    var lutName by remember { mutableStateOf(initialLut?.name?.let { "$it Remix" } ?: "LutStudio Remix") }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var latestRemixedCube by remember { mutableStateOf<CubeLut?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(slots, remixMode, previewSource) {
        val src = previewSource ?: return@LaunchedEffect
        if (slots.isEmpty()) return@LaunchedEffect
        delay(60)
        val (bmp, cube) = withContext(Dispatchers.Default) {
            val layers = slots.map { slot ->
                RemixLayer(lut = lutProvider(slot.lut), weight = slot.weight)
            }
            val mixed17 = LutRemixer.remix(layers, remixMode, lutName.ifBlank { "Remix" }, outputGridSize = 17)
            val rendered = ColorAdjustmentEngine.renderPhoto(src, mixed17, 1f, PhotoAdjustments())
            rendered to mixed17
        }
        previewBitmap = bmp
        latestRemixedCube = cube
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top bar
            Surface(color = cardBg) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = inkPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isIndonesian) "Preset Remix" else "Preset Remix",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = inkPrimary
                        )
                        Text(
                            text = if (isIndonesian) "Gabung 2–3 LUT → simpan .cube 33 titik" else "Mix 2–3 LUTs → save 33-pt .cube",
                            style = MaterialTheme.typography.labelSmall,
                            color = inkSecondary
                        )
                    }
                    Button(
                        onClick = {
                            val srcSlots = slots
                            val name = lutName.trim().ifBlank { "LutStudio Remix" }
                            val sources = srcSlots.map { it.lut.name }
                            if (srcSlots.size >= 2 && !isSaving) {
                                isSaving = true
                                scope.launch {
                                    val cube33 = withContext(Dispatchers.Default) {
                                        val layers = srcSlots.map { slot ->
                                            RemixLayer(lut = lutProvider(slot.lut), weight = slot.weight)
                                        }
                                        LutRemixer.remix(layers, remixMode, name, outputGridSize = 33)
                                    }
                                    isSaving = false
                                    onSaveRemixedLut(name, srcSlots.first().lut.category, cube33, sources)
                                    onDismiss()
                                }
                            }
                        },
                        enabled = slots.size >= 2 && latestRemixedCube != null && !isSaving,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("remix_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isSaving) "..." else if (isIndonesian) "Simpan" else "Save")
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF141820))
                ) {
                    val bmp = previewBitmap ?: previewSource
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Remix Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Name + Mode switch
                OutlinedTextField(
                    value = lutName,
                    onValueChange = { lutName = it },
                    label = { Text(if (isIndonesian) "Nama LUT Remix" else "Remix LUT Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("remix_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RemixMode.entries.forEach { mode ->
                        val sel = remixMode == mode
                        Surface(
                            onClick = { remixMode = mode },
                            shape = CircleShape,
                            color = if (sel) accentBg else cardBg,
                            border = BorderStroke(1.dp, if (sel) accentBg else hairline),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("remix_mode_${mode.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label(isIndonesian),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (sel) accentFg else inkPrimary
                                )
                            }
                        }
                    }
                }

                // Active layers with weight & reorder controls
                Text(
                    text = if (isIndonesian) "Layer LUT (${slots.size}/3)" else "LUT Layers (${slots.size}/3)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = inkPrimary
                )

                slots.forEachIndexed { idx, slot ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${slot.lut.name}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(slot.weight * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = inkSecondary
                                )
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val m = slots.toMutableList()
                                            val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                            slots = m
                                        }
                                    },
                                    enabled = idx > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) inkPrimary else inkSecondary.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < slots.lastIndex) {
                                            val m = slots.toMutableList()
                                            val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                            slots = m
                                        }
                                    },
                                    enabled = idx < slots.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = if (idx < slots.lastIndex) inkPrimary else inkSecondary.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (slots.size > 1) slots = slots.toMutableList().apply { removeAt(idx) }
                                    },
                                    enabled = slots.size > 1
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = if (slots.size > 1) LabCoral else inkSecondary.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                                }
                            }
                            GlassDropletSlider(
                                value = slot.weight,
                                onValueChange = { w ->
                                    slots = slots.toMutableList().apply { this[idx] = slot.copy(weight = w) }
                                },
                                valueRange = 0f..1f
                            )
                        }
                    }
                }

                // Add another LUT (max 3)
                if (slots.size < 3) {
                    Text(
                        text = if (isIndonesian) "Tambah LUT ke-${slots.size + 1}:" else "Add LUT #${slots.size + 1}:",
                        style = MaterialTheme.typography.labelMedium,
                        color = inkSecondary
                    )
                    LazyRow(
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleLuts.filter { l -> slots.none { it.lut.id == l.id } }, key = { it.id }) { candidate ->
                            Surface(
                                onClick = { slots = slots + RemixSlot(candidate, 0.5f) },
                                shape = CircleShape,
                                color = cardBg,
                                border = BorderStroke(1.dp, hairline),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(candidate.name, style = MaterialTheme.typography.labelMedium, color = inkPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
