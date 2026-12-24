package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.ReferencePhoto
import com.example.domain.editor.SmartColorMatcher
import com.example.domain.lut.CubeLut
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LocalIsDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Section 3.8 — Smart Color Match Dialog (CIE Lab Reinhard transfer).
 * Features live strength control, Skin Tone Protection toggle, honest approximation note,
 * and saves the color match as a reusable 33-point `.cube` LUT.
 */
@Composable
fun SmartColorMatchDialog(
    sourceBitmap: Bitmap?,
    reference: ReferencePhoto?,
    referenceBitmap: Bitmap?,
    isIndonesian: Boolean,
    onSaveMatchLut: (name: String, cube: CubeLut) -> Unit,
    onPickReference: () -> Unit,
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

    var strength by remember { mutableFloatStateOf(0.75f) }
    var protectSkin by remember { mutableStateOf(true) }
    var lutName by remember(reference) { mutableStateOf(reference?.name?.let { "$it Match" } ?: "Color Match LUT") }
    var matchedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(sourceBitmap, referenceBitmap, strength, protectSkin) {
        val src = sourceBitmap ?: return@LaunchedEffect
        val ref = referenceBitmap ?: return@LaunchedEffect
        delay(45)
        matchedBitmap = withContext(Dispatchers.Default) {
            SmartColorMatcher.applyMatch(
                source = src,
                reference = ref,
                strength = strength,
                protectSkin = protectSkin
            )
        }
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
            Surface(color = cardBg) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = inkPrimary)
                    }
                    Text(
                        text = "Smart Color Match",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val src = sourceBitmap
                            val ref = referenceBitmap
                            if (src != null && ref != null && !isSaving) {
                                isSaving = true
                                val title = lutName.trim().ifBlank { "Color Match LUT" }
                                scope.launch {
                                    val cube = withContext(Dispatchers.Default) {
                                        SmartColorMatcher.bakeToCubeLut(
                                            source = src,
                                            reference = ref,
                                            strength = strength,
                                            title = title,
                                            gridSize = 33
                                        )
                                    }
                                    isSaving = false
                                    onSaveMatchLut(title, cube)
                                    onDismiss()
                                }
                            }
                        },
                        enabled = sourceBitmap != null && referenceBitmap != null && !isSaving,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("colormatch_save_cube")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isSaving) "..." else ".cube")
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
                // Result Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF141820))
                ) {
                    val bmp = matchedBitmap ?: sourceBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Color Match Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Reference preview strip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF232938))
                        ) {
                            referenceBitmap?.let {
                                Image(bitmap = it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reference?.name ?: if (isIndonesian) "Belum ada foto referensi" else "No reference chosen",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = inkPrimary
                            )
                            Text(
                                text = if (isIndonesian) "Transfer warna di ruang CIE Lab" else "CIE Lab color transfer",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkSecondary
                            )
                        }
                        Button(
                            onClick = onPickReference,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = accentBg, contentColor = accentFg),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (isIndonesian) "Pilih" else "Pick")
                        }
                    }
                }

                // Controls
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isIndonesian) "Kekuatan Match" else "Match Strength",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = inkPrimary
                            )
                            Text(
                                text = "${(strength * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = inkPrimary
                            )
                        }
                        GlassDropletSlider(
                            value = strength,
                            onValueChange = { strength = it },
                            valueRange = 0f..1f,
                            testTag = "colormatch_strength_slider"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isIndonesian) "Skin Tone Protection" else "Skin Tone Protection",
                                style = MaterialTheme.typography.labelLarge,
                                color = inkPrimary
                            )
                            Switch(checked = protectSkin, onCheckedChange = { protectSkin = it })
                        }
                    }
                }

                OutlinedTextField(
                    value = lutName,
                    onValueChange = { lutName = it },
                    label = { Text(if (isIndonesian) "Nama LUT Hasil" else "Output LUT Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Honest scientific disclosure requested in Section 3.8
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = inkSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isIndonesian)
                                "Catatan: Hasil Smart Color Match adalah pendekatan statistik warna di ruang CIE Lab, bukan salinan piksel persis dari foto referensi."
                            else "Note: Smart Color Match is a statistical approximation in CIE Lab color space, not an exact pixel copy of the reference photo.",
                            style = MaterialTheme.typography.labelSmall,
                            color = inkSecondary
                        )
                    }
                }
            }
        }
    }
}
