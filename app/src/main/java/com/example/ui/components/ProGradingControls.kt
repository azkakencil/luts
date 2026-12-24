package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.EditHistoryEntry
import com.example.domain.editor.ColorWheelValue
import com.example.domain.editor.CurveChannel
import com.example.domain.editor.HslBand
import com.example.domain.editor.HslChannel
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.model.LutCategory
import com.example.ui.theme.LabBlack
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabInkSecondary
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Interactive 5-point spline Tone Curve & RGB Curves editor (v2.0).
 */
@Composable
fun ToneCurveEditor(
    adjustments: PhotoAdjustments,
    isIndonesian: Boolean,
    onCurveChange: (CurveChannel, List<Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedChannel by remember { mutableStateOf(CurveChannel.MASTER) }
    var activePointIndex by remember { mutableIntStateOf(-1) }
    val points = adjustments.curveFor(selectedChannel)
    val channelColor = when (selectedChannel) {
        CurveChannel.MASTER -> LabInkPrimary
        CurveChannel.RED -> LabCoral
        CurveChannel.GREEN -> LabEmerald
        CurveChannel.BLUE -> LabBlue
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(CurveChannel.entries) { ch ->
                    val sel = selectedChannel == ch
                    val chipColor = when (ch) {
                        CurveChannel.MASTER -> LabInkPrimary
                        CurveChannel.RED -> LabCoral
                        CurveChannel.GREEN -> LabEmerald
                        CurveChannel.BLUE -> LabBlue
                    }
                    FilterChip(
                        selected = sel,
                        onClick = { selectedChannel = ch },
                        label = { Text(if (isIndonesian) ch.labelId else ch.labelEn) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipColor,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("curve_channel_${ch.name.lowercase()}")
                    )
                }
            }
            TextButton(
                onClick = { onCurveChange(selectedChannel, PhotoAdjustments.identityCurve) },
                enabled = !PhotoAdjustments.isCurveIdentity(points),
                modifier = Modifier.heightIn(min = 48.dp).testTag("curve_reset_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFF6F9FF))
                .border(1.dp, LabOutline, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tone_curve_canvas")
                    .pointerInput(selectedChannel, points) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val fracX = (startOffset.x / w).coerceIn(0f, 1f)
                                activePointIndex = (fracX * 4f).roundToInt().coerceIn(0, 4)
                            },
                            onDragEnd = { activePointIndex = -1 },
                            onDragCancel = { activePointIndex = -1 },
                            onDrag = { change, _ ->
                                change.consume()
                                val idx = activePointIndex
                                if (idx in 0..4) {
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val newY = (1f - change.position.y / h).coerceIn(0f, 1f)
                                    val next = points.toMutableList()
                                    next[idx] = newY
                                    onCurveChange(selectedChannel, next)
                                }
                            }
                        )
                    }
                    .pointerInput(selectedChannel, points) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val idx = ((offset.x / w) * 4f).roundToInt().coerceIn(0, 4)
                            val newY = (1f - offset.y / h).coerceIn(0f, 1f)
                            val next = points.toMutableList()
                            next[idx] = newY
                            onCurveChange(selectedChannel, next)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height

                // Grid lines
                for (i in 1..3) {
                    val x = w * i / 4f
                    val y = h * i / 4f
                    drawLine(Color(0x180E1530), Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
                    drawLine(Color(0x180E1530), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                }

                // Identity diagonal baseline
                drawLine(Color(0x330E1530), Offset(0f, h), Offset(w, 0f), strokeWidth = 2f)

                // Smooth Catmull-Rom curve path
                val path = Path()
                val steps = 48
                for (s in 0..steps) {
                    val xNorm = s / steps.toFloat()
                    val seg = (xNorm * 4f).toInt().coerceIn(0, 3)
                    val t = (xNorm * 4f - seg).coerceIn(0f, 1f)
                    val p0 = points[(seg - 1).coerceAtLeast(0)]
                    val p1 = points[seg]
                    val p2 = points[seg + 1]
                    val p3 = points[(seg + 2).coerceAtMost(4)]
                    val t2 = t * t
                    val t3 = t2 * t
                    val yNorm = (0.5f * (
                        2f * p1 +
                            (-p0 + p2) * t +
                            (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                            (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                        )).coerceIn(0f, 1f)
                    val px = xNorm * w
                    val py = (1f - yNorm) * h
                    if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }

                drawPath(path, color = channelColor, style = Stroke(width = 5f, cap = StrokeCap.Round))

                // Draggable control handles
                for (i in 0..4) {
                    val cx = (i / 4f) * w
                    val cy = (1f - points[i]) * h
                    drawCircle(color = Color.White, radius = 14f, center = Offset(cx, cy))
                    drawCircle(
                        color = if (i == activePointIndex) LabViolet else channelColor,
                        radius = 10f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        Text(
            text = if (isIndonesian) {
                "Ketuk atau geser 5 titik (Hitam → Bayangan → Midtone → Highlight → Putih)"
            } else {
                "Tap or drag 5 points (Blacks → Shadows → Midtones → Highlights → Whites)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = LabInkSecondary
        )
    }
}

/**
 * Interactive 3-Way Color Wheel control (Lift / Gamma / Gain) (v2.0).
 */
@Composable
fun ColorWheelPad(
    title: String,
    value: ColorWheelValue,
    onChange: (ColorWheelValue) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = LabInkPrimary)
            if (!value.isNeutral) {
                Surface(
                    onClick = { onChange(ColorWheelValue()) },
                    shape = CircleShape,
                    color = LabCoral.copy(alpha = 0.12f),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabCoral,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .border(1.5.dp, LabOutline, CircleShape)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(value) {
                        detectDragGestures(
                            onDrag = { change, _ ->
                                change.consume()
                                val r = (size.width.coerceAtMost(size.height) * 0.5f).coerceAtLeast(1f)
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                var dx = (change.position.x - cx) / r
                                var dy = (change.position.y - cy) / r
                                val mag = sqrt(dx * dx + dy * dy)
                                if (mag > 1f) {
                                    dx /= mag
                                    dy /= mag
                                }
                                onChange(value.copy(x = dx, y = dy))
                            }
                        )
                    }
                    .pointerInput(value) {
                        detectTapGestures(
                            onDoubleTap = { onChange(value.copy(x = 0f, y = 0f)) },
                            onTap = { pos ->
                                val r = (size.width.coerceAtMost(size.height) * 0.5f).coerceAtLeast(1f)
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                var dx = (pos.x - cx) / r
                                var dy = (pos.y - cy) / r
                                val mag = sqrt(dx * dx + dy * dy)
                                if (mag > 1f) {
                                    dx /= mag
                                    dy /= mag
                                }
                                onChange(value.copy(x = dx, y = dy))
                            }
                        )
                    }
            ) {
                val radius = size.minDimension * 0.5f
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                // Pure hue sweep gradient disc
                val sweep = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFFF3B30),
                        Color(0xFFFF3B9A),
                        Color(0xFF8B5CF6),
                        Color(0xFF3D6BFF),
                        Color(0xFF00D4FF),
                        Color(0xFF22C55E),
                        Color(0xFFEAB308),
                        Color(0xFFFF3B30)
                    ),
                    center = center
                )
                drawCircle(brush = sweep, radius = radius, center = center)
                // Soft white radial center so center represents neutral zero saturation
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.White.copy(alpha = 0.08f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
                // Crosshair
                drawLine(Color(0x330E1530), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1f)
                drawLine(Color(0x330E1530), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1f)
                // Puck
                val puckCenter = Offset(center.x + value.x * radius * 0.9f, center.y + value.y * radius * 0.9f)
                drawCircle(Color.White, radius = 14f, center = puckCenter)
                drawCircle(LabInkPrimary, radius = 9f, center = puckCenter)
            }
        }

        GlassDropletSlider(
            value = value.lum,
            onValueChange = { onChange(value.copy(lum = it)) },
            valueRange = -1f..1f,
            testTag = "wheel_lum_${title.lowercase()}"
        )
        Text(
            text = "Lum ${(value.lum * 100).roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = LabInkSecondary
        )
    }
}

/**
 * 8-Channel HSL / Color Mixer panel (v2.0).
 */
@Composable
fun HslMixerPanel(
    adjustments: PhotoAdjustments,
    isIndonesian: Boolean,
    onBandChange: (HslChannel, HslBand) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedChannel by remember { mutableStateOf(HslChannel.RED) }
    val band = adjustments.hslBands.getOrNull(selectedChannel.ordinal) ?: HslBand()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(HslChannel.entries) { ch ->
                val isSelected = selectedChannel == ch
                val chBand = adjustments.hslBands.getOrNull(ch.ordinal) ?: HslBand()
                val modified = !chBand.isNeutral
                Surface(
                    onClick = { selectedChannel = ch },
                    shape = CircleShape,
                    color = if (isSelected) Color(ch.previewColorHex).copy(alpha = 0.16f) else LabSurface,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Color(ch.previewColorHex) else LabOutline
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hsl_channel_${ch.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(Color(ch.previewColorHex), CircleShape)
                                .border(
                                    if (modified) 2.dp else 0.dp,
                                    if (modified) LabInkPrimary else Color.Transparent,
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isIndonesian) ch.labelId else ch.labelEn,
                            style = MaterialTheme.typography.labelLarge,
                            color = LabInkPrimary
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isIndonesian) selectedChannel.labelId else selectedChannel.labelEn,
                style = MaterialTheme.typography.titleMedium,
                color = LabInkPrimary
            )
            TextButton(
                onClick = { onBandChange(selectedChannel, HslBand()) },
                enabled = !band.isNeutral,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Reset")
            }
        }

        GradingSlider(
            label = if (isIndonesian) "Hue (Rona)" else "Hue",
            value = band.hue,
            range = -1f..1f,
            displayValue = "${(band.hue * 36).roundToInt()}°",
            onChange = { onBandChange(selectedChannel, band.copy(hue = it)) }
        )
        GradingSlider(
            label = if (isIndonesian) "Saturasi" else "Saturation",
            value = band.sat,
            range = -1f..1f,
            displayValue = "${(band.sat * 100).roundToInt()}",
            onChange = { onBandChange(selectedChannel, band.copy(sat = it)) }
        )
        GradingSlider(
            label = if (isIndonesian) "Luminance (Terang)" else "Luminance",
            value = band.lum,
            range = -1f..1f,
            displayValue = "${(band.lum * 100).roundToInt()}",
            onChange = { onBandChange(selectedChannel, band.copy(lum = it)) }
        )
    }
}

/**
 * Split Toning panel (Shadows Hue/Sat, Highlights Hue/Sat, Balance) (v2.0).
 */
@Composable
fun SplitToningPanel(
    adjustments: PhotoAdjustments,
    isIndonesian: Boolean,
    onUpdate: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color.hsv(adjustments.splitShadowHue, 0.85f, 0.9f), CircleShape)
            )
            Text(
                if (isIndonesian) "Bayangan (Shadows)" else "Shadows",
                style = MaterialTheme.typography.titleMedium,
                color = LabInkPrimary
            )
        }
        GradingSlider(
            label = "Hue",
            value = adjustments.splitShadowHue,
            range = 0f..360f,
            displayValue = "${adjustments.splitShadowHue.roundToInt()}°",
            onChange = { v -> onUpdate { it.copy(splitShadowHue = v) } }
        )
        GradingSlider(
            label = if (isIndonesian) "Kekuatan" else "Saturation",
            value = adjustments.splitShadowSat,
            range = 0f..1f,
            displayValue = "${(adjustments.splitShadowSat * 100).roundToInt()}%",
            onChange = { v -> onUpdate { it.copy(splitShadowSat = v) } }
        )

        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color.hsv(adjustments.splitHighlightHue, 0.85f, 0.95f), CircleShape)
            )
            Text(
                "Highlights",
                style = MaterialTheme.typography.titleMedium,
                color = LabInkPrimary
            )
        }
        GradingSlider(
            label = "Hue",
            value = adjustments.splitHighlightHue,
            range = 0f..360f,
            displayValue = "${adjustments.splitHighlightHue.roundToInt()}°",
            onChange = { v -> onUpdate { it.copy(splitHighlightHue = v) } }
        )
        GradingSlider(
            label = if (isIndonesian) "Kekuatan" else "Saturation",
            value = adjustments.splitHighlightSat,
            range = 0f..1f,
            displayValue = "${(adjustments.splitHighlightSat * 100).roundToInt()}%",
            onChange = { v -> onUpdate { it.copy(splitHighlightSat = v) } }
        )

        GradingSlider(
            label = if (isIndonesian) "Keseimbangan (Balance)" else "Balance",
            value = adjustments.splitBalance,
            range = -1f..1f,
            displayValue = "${(adjustments.splitBalance * 100).roundToInt()}",
            onChange = { v -> onUpdate { it.copy(splitBalance = v) } }
        )
    }
}

@Composable
private fun GradingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = LabInkPrimary)
            Text(displayValue, style = MaterialTheme.typography.labelLarge, color = LabBlue)
        }
        GlassDropletSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            testTag = "grading_${label.lowercase().replace(" ", "_")}"
        )
    }
}

@Composable
fun SaveCustomLutDialog(
    initialName: String,
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: LutCategory, gridSize: Int) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var category by remember { mutableStateOf(LutCategory.CINEMATIC) }
    var gridSize by remember { mutableIntStateOf(33) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LabViolet) },
        title = {
            Text(if (isIndonesian) "Simpan sebagai LUT (.cube)" else "Save as Custom .cube LUT")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (isIndonesian) {
                        "Semua warna, kurva, roda warna, HSL, dan split toning saat ini akan dibake menjadi file 3D .cube nyata."
                    } else {
                        "All current grading colors, curves, wheels, HSL, and split toning will be baked into a real 3D .cube file."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LabInkSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isIndonesian) "Nama LUT" else "LUT Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LabBlue),
                    modifier = Modifier.fillMaxWidth().testTag("save_custom_lut_name_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LutCategory.entries.take(8)) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label(isIndonesian)) },
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(17, 33).forEach { sz ->
                        FilterChip(
                            selected = gridSize == sz,
                            onClick = { gridSize = sz },
                            label = { Text("${sz}×${sz}×${sz}") },
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), category, gridSize) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = LabBlack, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_save_custom_lut")
            ) {
                Text(if (isIndonesian) "Simpan .cube" else "Save .cube")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isIndonesian) "Batal" else "Cancel")
            }
        }
    )
}

@Composable
fun SaveProjectDialog(
    initialName: String,
    isUpdating: Boolean,
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = LabBlue) },
        title = {
            Text(
                if (isUpdating) {
                    if (isIndonesian) "Simpan Revisi Proyek" else "Update Project"
                } else {
                    if (isIndonesian) "Simpan Proyek Edit" else "Save Edit Project"
                }
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (isIndonesian) "Nama Proyek" else "Project Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LabBlue),
                modifier = Modifier.fillMaxWidth().testTag("save_project_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = LabBlack, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_save_project")
            ) {
                Text(if (isIndonesian) "Simpan" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isIndonesian) "Batal" else "Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditHistorySheet(
    history: List<EditHistoryEntry>,
    isIndonesian: Boolean,
    onRestore: (EditHistoryEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFF7FAFF)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = LabBlue)
                Text(
                    text = if (isIndonesian) "Riwayat Edit" else "Edit History",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = LabInkPrimary
                )
            }
            if (history.isEmpty()) {
                Text(
                    text = if (isIndonesian) {
                        "Belum ada riwayat tersimpan. Simpan proyek atau ubah slider untuk mencatat langkah edit."
                    } else {
                        "No saved snapshots yet. Save a project or tweak sliders to record edit steps."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabInkSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(history.reversed()) { entry ->
                        Surface(
                            onClick = {
                                onRestore(entry)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, LabOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.label, style = MaterialTheme.typography.titleSmall, color = LabInkPrimary)
                                    if (entry.timestampMillis > 0L) {
                                        Text(
                                            formatter.format(Date(entry.timestampMillis)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LabInkSecondary
                                        )
                                    }
                                }
                                Icon(Icons.Rounded.Restore, contentDescription = null, tint = LabBlue)
                            }
                        }
                    }
                }
            }
        }
    }
}
