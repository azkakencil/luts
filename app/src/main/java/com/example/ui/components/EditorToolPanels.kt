package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.editor.CropAspectRatio
import com.example.domain.editor.FrameStyle
import com.example.domain.editor.FullPhotoEditState
import com.example.domain.editor.MaskType
import com.example.domain.editor.OverlayLayer
import com.example.domain.editor.OverlayLayerType
import com.example.domain.editor.WhiteBalancePreset
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutCategory
import com.example.domain.model.LutItem
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueSoft
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LocalIsDarkMode
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    valueFormatter: (Float) -> String = { "${(it * 100).roundToInt()}" }
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = valueFormatter(value),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (LocalIsDarkMode.current) LabBlueSoft else LabBlue
                )
                IconButton(onClick = onReset) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset $label",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        GlassDropletSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
fun CropToolPanel(
    state: FullPhotoEditState,
    isIndonesian: Boolean,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CropAspectRatio.entries) { ratio ->
                FilterChip(
                    selected = state.crop.aspectRatio == ratio,
                    onClick = { onUpdate { it.copy(crop = it.crop.copy(aspectRatio = ratio)) } },
                    label = { Text(if (isIndonesian) ratio.labelId else ratio.labelEn) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    onUpdate { it.copy(crop = it.crop.copy(rotate90Steps = (it.crop.rotate90Steps + 1) % 4)) }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("90°")
            }
            OutlinedButton(
                onClick = {
                    onUpdate { it.copy(crop = it.crop.copy(flipHorizontal = !it.crop.flipHorizontal)) }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Flip H")
            }
            OutlinedButton(
                onClick = {
                    onUpdate { it.copy(crop = it.crop.copy(flipVertical = !it.crop.flipVertical)) }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Flip V")
            }
        }
        EditorSliderRow(
            label = if (isIndonesian) "Luruskan" else "Straighten",
            value = state.crop.straightenDeg,
            range = -15f..15f,
            onValueChange = { v -> onUpdate { it.copy(crop = it.crop.copy(straightenDeg = v)) } },
            onReset = { onUpdate { it.copy(crop = it.crop.copy(straightenDeg = 0f)) } },
            valueFormatter = { "${it.roundToInt()}°" }
        )
        EditorSliderRow(
            label = if (isIndonesian) "Perspektif Horizontal" else "Perspective X",
            value = state.crop.perspectiveX,
            range = -0.25f..0.25f,
            onValueChange = { v -> onUpdate { it.copy(crop = it.crop.copy(perspectiveX = v)) } },
            onReset = { onUpdate { it.copy(crop = it.crop.copy(perspectiveX = 0f)) } }
        )
    }
}

@Composable
fun LightToolPanel(
    state: FullPhotoEditState,
    selectedToolId: String?,
    isIndonesian: Boolean,
    onAutoEnhance: () -> Unit,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    val adj = state.adjustments
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (selectedToolId == "auto" || selectedToolId == null) {
            Button(
                onClick = onAutoEnhance,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LabBlue),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isIndonesian) "Cahaya Otomatis" else "Auto Enhance")
            }
        }
        when (selectedToolId) {
            "brightness" -> EditorSliderRow(
                "Brightness", adj.brightness, -1f..1f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(brightness = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(brightness = 0f)) } }
            )
            "contrast" -> EditorSliderRow(
                "Contrast", adj.contrast, -1f..1f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(contrast = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(contrast = 0f)) } }
            )
            "highlights" -> EditorSliderRow(
                "Highlights", adj.highlights, -1f..1f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(highlights = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(highlights = 0f)) } }
            )
            "shadows" -> EditorSliderRow(
                "Shadows", adj.shadows, -1f..1f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(shadows = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(shadows = 0f)) } }
            )
            "whites" -> EditorSliderRow(
                "Whites", adj.whites, -1f..1f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(whites = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(whites = 0f)) } }
            )
            "blacks" -> EditorSliderRow(
                "Blacks", adj.blacks, -1f..1f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(blacks = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(blacks = 0f)) } }
            )
            else -> EditorSliderRow(
                "Exposure", adj.exposure, -2f..2f,
                { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(exposure = v)) } },
                { onUpdate { it.copy(adjustments = it.adjustments.copy(exposure = 0f)) } },
                valueFormatter = { String.format("%+.2f EV", it) }
            )
        }
    }
}

@Composable
fun ColorToolPanel(
    state: FullPhotoEditState,
    selectedToolId: String?,
    isIndonesian: Boolean,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    val adj = state.adjustments
    when (selectedToolId) {
        "hsl", "mixer" -> HslMixerPanel(
            adjustments = adj,
            isIndonesian = isIndonesian,
            onBandChange = { ch, band ->
                onUpdate {
                    val list = it.adjustments.hslBands.toMutableList()
                    if (ch.ordinal in list.indices) list[ch.ordinal] = band
                    it.copy(adjustments = it.adjustments.copy(hslBands = list))
                }
            }
        )
        "wb" -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WhiteBalancePreset.entries) { preset ->
                FilterChip(
                    selected = state.whiteBalancePreset == preset,
                    onClick = {
                        onUpdate {
                            it.copy(
                                whiteBalancePreset = preset,
                                adjustments = it.adjustments.copy(
                                    temperature = preset.temperature,
                                    tint = preset.tint
                                )
                            )
                        }
                    },
                    label = { Text(if (isIndonesian) preset.labelId else preset.labelEn) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        "vibrance" -> EditorSliderRow(
            "Vibrance", adj.vibrance, -1f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(vibrance = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(vibrance = 0f)) } }
        )
        "temperature" -> EditorSliderRow(
            "Temperature", adj.temperature, -1f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(temperature = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(temperature = 0f)) } }
        )
        "tint" -> EditorSliderRow(
            "Tint", adj.tint, -1f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(tint = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(tint = 0f)) } }
        )
        else -> EditorSliderRow(
            "Saturation", adj.saturation, -1f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(saturation = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(saturation = 0f)) } }
        )
    }
}

@Composable
fun GradingToolPanel(
    state: FullPhotoEditState,
    selectedToolId: String?,
    isIndonesian: Boolean,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    val adj = state.adjustments
    when (selectedToolId) {
        "color_wheels" -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColorWheelPad(
                title = "Shadows",
                value = adj.wheelShadows,
                onChange = { w -> onUpdate { it.copy(adjustments = it.adjustments.copy(wheelShadows = w)) } },
                modifier = Modifier.weight(1f)
            )
            ColorWheelPad(
                title = "Midtones",
                value = adj.wheelMidtones,
                onChange = { w -> onUpdate { it.copy(adjustments = it.adjustments.copy(wheelMidtones = w)) } },
                modifier = Modifier.weight(1f)
            )
            ColorWheelPad(
                title = "Highlights",
                value = adj.wheelHighlights,
                onChange = { w -> onUpdate { it.copy(adjustments = it.adjustments.copy(wheelHighlights = w)) } },
                modifier = Modifier.weight(1f)
            )
        }
        "split_toning" -> SplitToningPanel(
            adjustments = adj,
            isIndonesian = isIndonesian,
            onUpdate = { fn -> onUpdate { it.copy(adjustments = fn(it.adjustments)) } }
        )
        else -> ToneCurveEditor(
            adjustments = adj,
            isIndonesian = isIndonesian,
            onCurveChange = { ch, pts ->
                onUpdate {
                    it.copy(adjustments = it.adjustments.withCurve(ch, pts))
                }
            }
        )
    }
}

@Composable
fun DetailToolPanel(
    state: FullPhotoEditState,
    selectedToolId: String?,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    when (selectedToolId) {
        "clarity" -> EditorSliderRow(
            "Clarity", state.detail.clarity, -1f..1f,
            { v -> onUpdate { it.copy(detail = it.detail.copy(clarity = v)) } },
            { onUpdate { it.copy(detail = it.detail.copy(clarity = 0f)) } }
        )
        "texture" -> EditorSliderRow(
            "Texture", state.detail.texture, -1f..1f,
            { v -> onUpdate { it.copy(detail = it.detail.copy(texture = v)) } },
            { onUpdate { it.copy(detail = it.detail.copy(texture = 0f)) } }
        )
        "dehaze" -> EditorSliderRow(
            "Dehaze", state.detail.dehaze, 0f..1f,
            { v -> onUpdate { it.copy(detail = it.detail.copy(dehaze = v)) } },
            { onUpdate { it.copy(detail = it.detail.copy(dehaze = 0f)) } }
        )
        "noise_reduction" -> EditorSliderRow(
            "Noise Reduction", state.detail.noiseReduction, 0f..1f,
            { v -> onUpdate { it.copy(detail = it.detail.copy(noiseReduction = v)) } },
            { onUpdate { it.copy(detail = it.detail.copy(noiseReduction = 0f)) } }
        )
        else -> EditorSliderRow(
            "Sharpness", state.adjustments.sharpness, 0f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(sharpness = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(sharpness = 0f)) } }
        )
    }
}

@Composable
fun EffectsToolPanel(
    state: FullPhotoEditState,
    selectedToolId: String?,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    when (selectedToolId) {
        "grain" -> EditorSliderRow(
            "Film Grain", state.adjustments.grain, 0f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(grain = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(grain = 0f)) } }
        )
        "fade" -> EditorSliderRow(
            "Fade", state.adjustments.fade, 0f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(fade = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(fade = 0f)) } }
        )
        "blur" -> EditorSliderRow(
            "Blur", state.detail.blur, 0f..1f,
            { v -> onUpdate { it.copy(detail = it.detail.copy(blur = v)) } },
            { onUpdate { it.copy(detail = it.detail.copy(blur = 0f)) } }
        )
        "glow" -> EditorSliderRow(
            "Glow", state.detail.glow, 0f..1f,
            { v -> onUpdate { it.copy(detail = it.detail.copy(glow = v)) } },
            { onUpdate { it.copy(detail = it.detail.copy(glow = 0f)) } }
        )
        else -> EditorSliderRow(
            "Vignette", state.adjustments.vignette, 0f..1f,
            { v -> onUpdate { it.copy(adjustments = it.adjustments.copy(vignette = v)) } },
            { onUpdate { it.copy(adjustments = it.adjustments.copy(vignette = 0f)) } }
        )
    }
}

@Composable
fun LutToolPanel(
    sourceBitmap: Bitmap?,
    sourceKey: String,
    allLuts: List<LutItem>,
    selectedLutIds: List<String>,
    selectedCategory: LutCategory?,
    intensity: Float,
    state: FullPhotoEditState,
    selectedToolId: String?,
    isIndonesian: Boolean,
    lutProvider: suspend (LutItem) -> CubeLut,
    onCategorySelect: (LutCategory?) -> Unit,
    onApplyLut: (LutItem) -> Unit,
    onInspectLut: (LutItem) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onImportLut: () -> Unit,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (selectedToolId) {
            "skin_guard" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isIndonesian) "Proteksi Warna Kulit" else "Skin Tone Protection",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Switch(
                        checked = state.skinGuardEnabled,
                        onCheckedChange = { checked ->
                            onUpdate { it.copy(skinGuardEnabled = checked) }
                        }
                    )
                }
                EditorSliderRow(
                    label = if (isIndonesian) "Kekuatan Skin Guard" else "Guard Strength",
                    value = state.skinGuardStrength,
                    range = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(skinGuardStrength = v, skinGuardEnabled = true) } },
                    onReset = { onUpdate { it.copy(skinGuardStrength = 0.65f) } }
                )
                FilterChip(
                    selected = state.showSkinMask,
                    onClick = { onUpdate { it.copy(showSkinMask = !it.showSkinMask, skinGuardEnabled = true) } },
                    label = { Text(if (isIndonesian) "Lihat Mask Kulit" else "Show Skin Mask") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            "intensity" -> EditorSliderRow(
                label = if (isIndonesian) "Intensitas LUT" else "LUT Intensity",
                value = intensity / 100f,
                range = 0f..1f,
                onValueChange = { onIntensityChange(it * 100f) },
                onReset = { onIntensityChange(80f) }
            )
            "import_lut" -> Button(
                onClick = onImportLut,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LabBlue),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isIndonesian) "Impor .cube / HALD .png" else "Import .cube / HALD .png")
            }
            else -> {
                val filtered = remember(allLuts, selectedToolId) {
                    if (selectedToolId == "favorites") allLuts.filter { it.isFavorite && !it.isHidden }
                    else allLuts.filter { !it.isHidden }
                }
                FilmStripPreview(
                    sourceBitmap = sourceBitmap,
                    sourceKey = sourceKey,
                    allLuts = filtered,
                    selectedLutIds = selectedLutIds,
                    selectedCategory = selectedCategory,
                    isIndonesian = isIndonesian,
                    intensity = intensity,
                    lutProvider = lutProvider,
                    onCategorySelect = onCategorySelect,
                    onApplyLut = onApplyLut,
                    onInspectLut = onInspectLut
                )
            }
        }
    }
}

@Composable
fun RetouchToolPanel(
    state: FullPhotoEditState,
    isIndonesian: Boolean,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditorSliderRow(
            label = if (isIndonesian) "Haluskan Kulit Natural" else "Natural Skin Smooth",
            value = state.retouch.skinSmooth,
            range = 0f..1f,
            onValueChange = { v -> onUpdate { it.copy(retouch = it.retouch.copy(skinSmooth = v)) } },
            onReset = { onUpdate { it.copy(retouch = it.retouch.copy(skinSmooth = 0f)) } }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilterChip(
                selected = state.retouch.blemishModeActive,
                onClick = {
                    onUpdate { it.copy(retouch = it.retouch.copy(blemishModeActive = !it.retouch.blemishModeActive)) }
                },
                label = {
                    Text(
                        if (isIndonesian) "Ketuk Noda (${state.retouch.spots.size})"
                        else "Tap Blemish (${state.retouch.spots.size})"
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            if (state.retouch.spots.isNotEmpty()) {
                TextButton(
                    onClick = { onUpdate { it.copy(retouch = it.retouch.copy(spots = emptyList())) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isIndonesian) "Hapus Titik" else "Clear Spots")
                }
            }
        }
    }
}

@Composable
fun MaskingToolPanel(
    state: FullPhotoEditState,
    isIndonesian: Boolean,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MaskType.entries) { m ->
                FilterChip(
                    selected = state.mask.type == m,
                    onClick = { onUpdate { it.copy(mask = it.mask.copy(type = m)) } },
                    label = { Text(if (isIndonesian) m.labelId else m.labelEn) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        if (state.mask.type != MaskType.NONE) {
            EditorSliderRow(
                label = if (isIndonesian) "Cahaya Area" else "Mask Exposure",
                value = state.mask.exposureDelta,
                range = -1f..1f,
                onValueChange = { v -> onUpdate { it.copy(mask = it.mask.copy(exposureDelta = v)) } },
                onReset = { onUpdate { it.copy(mask = it.mask.copy(exposureDelta = 0f)) } }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isIndonesian) "Balik Mask (Invert)" else "Invert Mask", style = MaterialTheme.typography.labelMedium)
                Switch(
                    checked = state.mask.inverted,
                    onCheckedChange = { inv -> onUpdate { it.copy(mask = it.mask.copy(inverted = inv)) } }
                )
            }
        }
    }
}

@Composable
fun ElementsToolPanel(
    state: FullPhotoEditState,
    selectedLayerId: String?,
    isIndonesian: Boolean,
    onImportPngElement: () -> Unit,
    onSelectLayer: (String?) -> Unit,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    val activeLayer = state.layers.find { it.id == selectedLayerId } ?: state.layers.lastOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onImportPngElement,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LabBlue),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isIndonesian) "Impor PNG" else "Import PNG")
            }
            OutlinedButton(
                onClick = {
                    val badge = OverlayLayer(
                        id = UUID.randomUUID().toString(),
                        type = OverlayLayerType.STICKER,
                        label = "CINEMA",
                        text = "FILM 35MM",
                        colorArgb = AndroidColor.parseColor("#3D6BFF"),
                        y = 0.22f
                    )
                    onUpdate { it.copy(layers = it.layers + badge) }
                    onSelectLayer(badge.id)
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(if (isIndonesian) "+ Stiker" else "+ Sticker")
            }
        }

        if (activeLayer != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = activeLayer.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = {
                    onUpdate { it.copy(layers = it.layers.filterNot { l -> l.id == activeLayer.id }) }
                    onSelectLayer(null)
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Layer", tint = LabCoral)
                }
            }
            EditorSliderRow(
                label = if (isIndonesian) "Ukuran" else "Scale",
                value = activeLayer.scale,
                range = 0.35f..2.2f,
                onValueChange = { s ->
                    onUpdate { st ->
                        st.copy(layers = st.layers.map { if (it.id == activeLayer.id) it.copy(scale = s) else it })
                    }
                },
                onReset = {
                    onUpdate { st ->
                        st.copy(layers = st.layers.map { if (it.id == activeLayer.id) it.copy(scale = 1f) else it })
                    }
                }
            )
            if (activeLayer.type == OverlayLayerType.IMAGE_ELEMENT) {
                EditorSliderRow(
                    label = if (isIndonesian) "Hapus Latar Putih (BG)" else "Remove White BG",
                    value = activeLayer.bgRemoveThreshold,
                    range = 0f..1f,
                    onValueChange = { thr ->
                        onUpdate { st ->
                            st.copy(layers = st.layers.map { if (it.id == activeLayer.id) it.copy(bgRemoveThreshold = thr) else it })
                        }
                    },
                    onReset = {
                        onUpdate { st ->
                            st.copy(layers = st.layers.map { if (it.id == activeLayer.id) it.copy(bgRemoveThreshold = 0f) else it })
                        }
                    }
                )
            }
            EditorSliderRow(
                label = "Opacity",
                value = activeLayer.opacity,
                range = 0.15f..1f,
                onValueChange = { o ->
                    onUpdate { st ->
                        st.copy(layers = st.layers.map { if (it.id == activeLayer.id) it.copy(opacity = o) else it })
                    }
                },
                onReset = {
                    onUpdate { st ->
                        st.copy(layers = st.layers.map { if (it.id == activeLayer.id) it.copy(opacity = 1f) else it })
                    }
                }
            )
        }
    }
}

@Composable
fun MoreToolPanel(
    state: FullPhotoEditState,
    isIndonesian: Boolean,
    onOpenAnalyzer: () -> Unit,
    onOpenCompare: () -> Unit,
    onOpenColorMatch: () -> Unit,
    onOpenSaveLut: () -> Unit,
    onUpdate: ((FullPhotoEditState) -> FullPhotoEditState) -> Unit
) {
    var draftText by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Quick exclusive pro tools row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                ActionPillButton(Icons.Rounded.Analytics, if (isIndonesian) "Analyzer" else "Analyzer", onOpenAnalyzer)
            }
            item {
                ActionPillButton(Icons.Rounded.Compare, if (isIndonesian) "Multi LUT" else "Multi LUT", onOpenCompare)
            }
            item {
                ActionPillButton(Icons.Rounded.Colorize, "Color Match", onOpenColorMatch)
            }
            item {
                ActionPillButton(Icons.Rounded.Save, if (isIndonesian) "Simpan .cube" else "Save .cube", onOpenSaveLut)
            }
        }

        // Frame selector
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FrameStyle.entries) { fs ->
                FilterChip(
                    selected = state.frameStyle == fs,
                    onClick = { onUpdate { it.copy(frameStyle = fs) } },
                    label = { Text(if (isIndonesian) fs.labelId else fs.labelEn) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Add text overlay
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                placeholder = { Text(if (isIndonesian) "Tambah teks di foto..." else "Add text overlay...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (draftText.isNotBlank()) {
                        onUpdate {
                            it.copy(
                                layers = it.layers + OverlayLayer(
                                    id = UUID.randomUUID().toString(),
                                    type = OverlayLayerType.TEXT,
                                    label = draftText.take(16),
                                    text = draftText,
                                    colorArgb = AndroidColor.WHITE,
                                    y = 0.78f
                                )
                            )
                        }
                        draftText = ""
                    }
                },
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        // Signature watermark toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isIndonesian) "Watermark LutStudio" else "LutStudio Watermark",
                style = MaterialTheme.typography.labelLarge
            )
            Switch(
                checked = state.showWatermark,
                onCheckedChange = { wm -> onUpdate { it.copy(showWatermark = wm) } }
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = LabBlue, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}
