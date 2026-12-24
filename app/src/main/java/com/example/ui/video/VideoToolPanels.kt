package com.example.ui.video

import android.graphics.Bitmap
import android.graphics.Color as AColor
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.JoinFull
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.video.SfxPreset
import com.example.domain.editor.CurveChannel
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.model.LutItem
import com.example.domain.video.CanvasBackgroundMode
import com.example.domain.video.KeyframeTrackProperty
import com.example.domain.video.OriginalStickerPreset
import com.example.domain.video.OriginalStickerPresets
import com.example.domain.video.OverlayBlendMode
import com.example.domain.video.OverlayMaskShape
import com.example.domain.video.TextAnimationStyle
import com.example.domain.video.TextTemplatePreset
import com.example.domain.video.VideoAspectRatio
import com.example.domain.video.VideoClip
import com.example.domain.video.VideoEditTab
import com.example.domain.video.VideoEffectType
import com.example.domain.video.VideoFontOption
import com.example.domain.video.VideoFrameStyle
import com.example.domain.video.VideoProjectState
import com.example.domain.video.VideoProjectTemplate
import com.example.domain.video.VideoSpeedCurve
import com.example.domain.video.VideoTransitionType
import com.example.ui.components.GlassDropletSlider
import com.example.ui.components.HslMixerPanel
import com.example.ui.components.SplitToningPanel
import com.example.ui.components.ToneCurveEditor
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueSoft
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import kotlin.math.roundToInt

@Composable
private fun DarkPillButton(
    label: String,
    icon: ImageVector? = null,
    active: Boolean = false,
    tint: Color = LabBlue,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) tint else Color(0xFF1A233A),
        border = BorderStroke(1.dp, if (active) Color.White.copy(alpha = 0.5f) else Color(0x28FFFFFF)),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DarkSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFD5DEF0), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(display, color = LabBlueSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        GlassDropletSlider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
fun VideoActiveToolDrawer(
    tab: VideoEditTab,
    project: VideoProjectState,
    playheadMs: Long,
    allLuts: List<LutItem>,
    isRecordingVoice: Boolean,
    isIndonesian: Boolean,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onMerge: () -> Unit,
    onDeleteClip: () -> Unit,
    onMoveClip: (Int) -> Unit,
    onFreezeFrame: () -> Unit,
    onAutoCut: () -> Unit,
    onUpdateClip: (recordUndo: Boolean, (VideoClip) -> VideoClip) -> Unit,
    onToggleKeyframe: (KeyframeTrackProperty) -> Unit,
    onPickMusic: () -> Unit,
    onAddSfx: (SfxPreset) -> Unit,
    onToggleVoiceRecord: () -> Unit,
    onExtractAudio: () -> Unit,
    onAddBeat: () -> Unit,
    onAutoBeat: () -> Unit,
    onUpdateAudio: ((com.example.domain.video.AudioTrackItem) -> com.example.domain.video.AudioTrackItem) -> Unit,
    onDeleteAudio: () -> Unit,
    onAddText: (TextTemplatePreset) -> Unit,
    onOpenAutoSubtitle: () -> Unit,
    onOpenTtsDialog: () -> Unit,
    onUpdateText: ((com.example.domain.video.TextOverlayItem) -> com.example.domain.video.TextOverlayItem) -> Unit,
    onDeleteText: () -> Unit,
    onPickPip: () -> Unit,
    onPickPngElement: () -> Unit,
    onAddSticker: (OriginalStickerPreset) -> Unit,
    onUpdateOverlay: ((com.example.domain.video.VisualOverlayItem) -> com.example.domain.video.VisualOverlayItem) -> Unit,
    onDeleteOverlay: () -> Unit,
    onSelectLut: (String?) -> Unit,
    onLutIntensity: (Float) -> Unit,
    onSkinGuard: (Float) -> Unit,
    onOpenColorMatch: () -> Unit,
    onUpdateAdjustments: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    onSetFormat: (VideoAspectRatio) -> Unit,
    onSetBackground: (CanvasBackgroundMode, Int) -> Unit,
    onSetFrame: (VideoFrameStyle) -> Unit,
    onApplyTemplate: (VideoProjectTemplate) -> Unit,
    onToggleProxy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clip = project.selectedClip()
    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF10172A))
            .verticalScroll(scroll)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (tab) {
            VideoEditTab.EDIT -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton(if (isIndonesian) "Split" else "Split", Icons.Rounded.CallSplit, onClick = onSplit, modifier = Modifier.testTag("video_split_button")) }
                    item { DarkPillButton(if (isIndonesian) "Duplikat" else "Duplicate", Icons.Rounded.ContentCopy, onClick = onDuplicate) }
                    item { DarkPillButton(if (isIndonesian) "Gabung" else "Merge", Icons.Rounded.JoinFull, onClick = onMerge) }
                    item { DarkPillButton("Freeze", Icons.Rounded.Pause, onClick = onFreezeFrame) }
                    item { DarkPillButton("Auto Cut", Icons.Rounded.ContentCut, onClick = onAutoCut) }
                    item { DarkPillButton(if (isIndonesian) "Geser ←" else "Move ←", Icons.AutoMirrored.Rounded.ArrowBack, onClick = { onMoveClip(-1) }) }
                    item { DarkPillButton(if (isIndonesian) "Geser →" else "Move →", Icons.AutoMirrored.Rounded.ArrowForward, onClick = { onMoveClip(1) }) }
                    item { DarkPillButton(if (isIndonesian) "Hapus" else "Delete", Icons.Rounded.DeleteOutline, tint = Color(0xFFEF4444), active = false, onClick = onDeleteClip) }
                }
                if (clip != null) {
                    DarkSliderRow(
                        label = if (isIndonesian) "Kecepatan" else "Speed",
                        value = clip.speed,
                        range = 0.25f..4.0f,
                        display = "${String.format("%.2f", clip.speed)}x",
                        onValueChange = { v -> onUpdateClip(false) { it.copy(speed = v) } }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoSpeedCurve.entries) { curve ->
                            DarkPillButton(
                                label = if (isIndonesian) curve.labelId else curve.labelEn,
                                active = clip.speedCurve == curve,
                                onClick = { onUpdateClip(true) { it.copy(speedCurve = curve) } }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { DarkPillButton(if (isIndonesian) "Reverse" else "Reverse", active = clip.reversed, onClick = { onUpdateClip(true) { it.copy(reversed = !it.reversed) } }) }
                        item { DarkPillButton("Rotasi 90°", Icons.Rounded.RotateRight, onClick = { onUpdateClip(true) { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } }) }
                        item { DarkPillButton("Mirror H", Icons.Rounded.Flip, active = clip.mirrorH, onClick = { onUpdateClip(true) { it.copy(mirrorH = !it.mirrorH) } }) }
                        item { DarkPillButton("Mirror V", active = clip.mirrorV, onClick = { onUpdateClip(true) { it.copy(mirrorV = !it.mirrorV) } }) }
                        item { DarkPillButton(if (isIndonesian) "Stabilisasi" else "Stabilize", Icons.Rounded.CenterFocusStrong, active = clip.stabilized, onClick = { onUpdateClip(true) { it.copy(stabilized = !it.stabilized) } }) }
                        item { DarkPillButton("Tracking", active = clip.trackingActive, onClick = { onUpdateClip(true) { it.copy(trackingActive = !it.trackingActive) } }) }
                    }
                    Text(
                        text = if (isIndonesian) "Keyframe di Playhead" else "Keyframes at Playhead",
                        color = Color(0xFF9FB0CF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(KeyframeTrackProperty.entries) { prop ->
                            val hasAny = clip.keyframes.pointsFor(prop).isNotEmpty()
                            DarkPillButton(
                                label = "◆ ${if (isIndonesian) prop.labelId else prop.labelEn}",
                                active = hasAny,
                                tint = LabViolet,
                                onClick = { onToggleKeyframe(prop) }
                            )
                        }
                    }
                }
            }

            VideoEditTab.AUDIO -> {
                val selAudio = project.audioItems.find { it.id == project.selectedAudioId } ?: project.audioItems.firstOrNull()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton(if (isIndonesian) "Musik Lokal" else "Local Music", Icons.Rounded.MusicNote, onClick = onPickMusic) }
                    item {
                        DarkPillButton(
                            label = if (isRecordingVoice) (if (isIndonesian) "Stop Rekam" else "Stop Rec") else (if (isIndonesian) "Rekam Suara" else "Record"),
                            icon = if (isRecordingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            active = isRecordingVoice,
                            tint = Color(0xFFEF4444),
                            onClick = onToggleVoiceRecord
                        )
                    }
                    item { DarkPillButton(if (isIndonesian) "Ekstrak Audio" else "Extract Audio", Icons.Rounded.GraphicEq, onClick = onExtractAudio) }
                    item { DarkPillButton("+ Beat", onClick = onAddBeat) }
                    item { DarkPillButton("Auto Beat", Icons.Rounded.AutoAwesome, onClick = onAutoBeat) }
                }
                Text(
                    text = if (isIndonesian) "Efek Suara Orisinal (Bebas Lisensi)" else "Original Sound Effects (Royalty-Free)",
                    color = Color(0xFF9FB0CF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SfxPreset.entries) { sfx ->
                        DarkPillButton(if (isIndonesian) sfx.labelId else sfx.labelEn, onClick = { onAddSfx(sfx) })
                    }
                }
                if (selAudio != null) {
                    DarkSliderRow(
                        label = "Volume (${selAudio.label})",
                        value = selAudio.volume * 100f,
                        range = 0f..200f,
                        display = "${(selAudio.volume * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateAudio { it.copy(volume = v / 100f) } }
                    )
                    DarkSliderRow(
                        label = "Fade In",
                        value = selAudio.fadeInMs.toFloat(),
                        range = 0f..2000f,
                        display = "${selAudio.fadeInMs} ms",
                        onValueChange = { v -> onUpdateAudio { it.copy(fadeInMs = v.toLong()) } }
                    )
                    DarkSliderRow(
                        label = if (isIndonesian) "Noise Reduction" else "Noise Reduction",
                        value = selAudio.noiseReduction * 100f,
                        range = 0f..100f,
                        display = "${(selAudio.noiseReduction * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateAudio { it.copy(noiseReduction = v / 100f) } }
                    )
                    DarkPillButton(if (isIndonesian) "Hapus Audio" else "Delete Audio", Icons.Rounded.DeleteOutline, tint = Color(0xFFEF4444), onClick = onDeleteAudio)
                } else if (clip != null) {
                    DarkSliderRow(
                        label = if (isIndonesian) "Volume Klip Video" else "Clip Volume",
                        value = clip.volume * 100f,
                        range = 0f..200f,
                        display = "${(clip.volume * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateClip(false) { it.copy(volume = v / 100f, muted = v < 1f) } }
                    )
                }
            }

            VideoEditTab.TEXT -> {
                val selText = project.textItems.find { it.id == project.selectedTextId } ?: project.textItems.firstOrNull()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TextTemplatePreset.entries) { tpl ->
                        DarkPillButton("+ ${if (isIndonesian) tpl.labelId else tpl.labelEn}", onClick = { onAddText(tpl) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton(if (isIndonesian) "Subtitle Otomatis" else "Auto Subtitle", Icons.Rounded.Subtitles, active = true, onClick = onOpenAutoSubtitle) }
                    item { DarkPillButton("Text to Speech", Icons.Rounded.RecordVoiceOver, tint = LabViolet, active = true, onClick = onOpenTtsDialog) }
                }
                if (selText != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoFontOption.entries) { f ->
                            DarkPillButton(f.label, active = selText.font == f, onClick = { onUpdateText { it.copy(font = f) } })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TextAnimationStyle.entries) { a ->
                            DarkPillButton(if (isIndonesian) a.labelId else a.labelEn, active = selText.animation == a, onClick = { onUpdateText { it.copy(animation = a) } })
                        }
                    }
                    DarkSliderRow(
                        label = if (isIndonesian) "Ukuran" else "Scale",
                        value = selText.scale,
                        range = 0.5f..2.2f,
                        display = "${(selText.scale * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateText { it.copy(scale = v) } }
                    )
                    DarkSliderRow(
                        label = if (isIndonesian) "Posisi Vertikal" else "Vertical Pos",
                        value = selText.posY,
                        range = 0.1f..0.9f,
                        display = "${(selText.posY * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateText { it.copy(posY = v) } }
                    )
                    DarkPillButton(if (isIndonesian) "Hapus Teks" else "Delete Text", Icons.Rounded.DeleteOutline, tint = Color(0xFFEF4444), onClick = onDeleteText)
                }
            }

            VideoEditTab.OVERLAY -> {
                val selOv = project.overlayItems.find { it.id == project.selectedOverlayId } ?: project.overlayItems.firstOrNull()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton("+ Picture-in-Picture", active = true, onClick = onPickPip) }
                    if (selOv != null) {
                        item { DarkPillButton(if (isIndonesian) "Hapus" else "Delete", Icons.Rounded.DeleteOutline, tint = Color(0xFFEF4444), onClick = onDeleteOverlay) }
                    }
                }
                if (selOv != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OverlayBlendMode.entries) { bm ->
                            DarkPillButton(bm.labelEn, active = selOv.blendMode == bm, onClick = { onUpdateOverlay { it.copy(blendMode = bm) } })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OverlayMaskShape.entries) { mk ->
                            DarkPillButton(if (isIndonesian) mk.labelId else mk.labelEn, active = selOv.maskShape == mk, onClick = { onUpdateOverlay { it.copy(maskShape = mk) } })
                        }
                    }
                    DarkSliderRow("Opacity", selOv.opacity * 100f, 10f..100f, "${(selOv.opacity * 100f).roundToInt()}%") { v ->
                        onUpdateOverlay { it.copy(opacity = v / 100f) }
                    }
                    DarkSliderRow(if (isIndonesian) "Skala" else "Scale", selOv.scale, 0.25f..1.8f, "${(selOv.scale * 100f).roundToInt()}%") { v ->
                        onUpdateOverlay { it.copy(scale = v) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Chroma Key (Green Screen)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Switch(checked = selOv.chromaKeyEnabled, onCheckedChange = { onUpdateOverlay { o -> o.copy(chromaKeyEnabled = it) } })
                    }
                    if (selOv.chromaKeyEnabled) {
                        DarkSliderRow("Similarity", selOv.chromaSimilarity * 100f, 0f..100f, "${(selOv.chromaSimilarity * 100f).roundToInt()}%") { v ->
                            onUpdateOverlay { it.copy(chromaSimilarity = v / 100f) }
                        }
                    }
                }
            }

            VideoEditTab.ELEMENTS -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton(if (isIndonesian) "+ PNG Transparan" else "+ Transparent PNG", active = true, onClick = onPickPngElement) }
                    items(OriginalStickerPresets) { st ->
                        DarkPillButton(
                            label = if (isIndonesian) st.labelId else st.labelEn,
                            tint = Color(st.colorArgb),
                            active = true,
                            onClick = { onAddSticker(st) }
                        )
                    }
                }
                Text(if (isIndonesian) "Bingkai Video" else "Video Frames", color = Color(0xFF9FB0CF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoFrameStyle.entries) { fs ->
                        DarkPillButton(if (isIndonesian) fs.labelId else fs.labelEn, active = project.frameStyle == fs, onClick = { onSetFrame(fs) })
                    }
                }
                if (clip != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isIndonesian) "Hapus Background Video (Alpha Key)" else "Video Background Removal", color = Color.White, fontSize = 12.sp)
                        Switch(checked = clip.bgRemoveEnabled, onCheckedChange = { onUpdateClip(true) { c -> c.copy(bgRemoveEnabled = it) } })
                    }
                    if (clip.bgRemoveEnabled) {
                        DarkSliderRow("Strength", clip.bgRemoveStrength * 100f, 0f..100f, "${(clip.bgRemoveStrength * 100f).roundToInt()}%") { v ->
                            onUpdateClip(false) { it.copy(bgRemoveStrength = v / 100f) }
                        }
                    }
                }
            }

            VideoEditTab.EFFECTS -> {
                if (clip != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoEffectType.entries) { fx ->
                            DarkPillButton(if (isIndonesian) fx.labelId else fx.labelEn, active = clip.effectType == fx, onClick = { onUpdateClip(true) { it.copy(effectType = fx) } })
                        }
                    }
                    if (clip.effectType != VideoEffectType.NONE) {
                        DarkSliderRow(if (isIndonesian) "Intensitas Efek" else "Effect Intensity", clip.effectIntensity * 100f, 0f..100f, "${(clip.effectIntensity * 100f).roundToInt()}%") { v ->
                            onUpdateClip(false) { it.copy(effectIntensity = v / 100f) }
                        }
                    }
                }
            }

            VideoEditTab.TRANSITION -> {
                if (clip != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoTransitionType.entries) { tr ->
                            DarkPillButton(if (isIndonesian) tr.labelId else tr.labelEn, active = clip.transitionOut == tr, onClick = { onUpdateClip(true) { it.copy(transitionOut = tr) } })
                        }
                    }
                    DarkSliderRow(if (isIndonesian) "Durasi Transisi" else "Transition Duration", clip.transitionDurationMs.toFloat(), 150f..1200f, "${clip.transitionDurationMs} ms") { v ->
                        onUpdateClip(false) { it.copy(transitionDurationMs = v.toLong()) }
                    }
                }
            }

            VideoEditTab.LUT -> {
                val visibleLuts = remember(allLuts) { allLuts.filter { !it.isHidden } }
                DarkSliderRow(if (isIndonesian) "Intensitas LUT" else "LUT Intensity", project.lutIntensity, 0f..100f, "${project.lutIntensity.roundToInt()}%", onLutIntensity)
                DarkSliderRow("Skin Tone Protection", project.skinToneProtection, 0f..100f, "${project.skinToneProtection.roundToInt()}%", onSkinGuard)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton(if (isIndonesian) "Asli" else "None", active = project.selectedLutId == null, onClick = { onSelectLut(null) }) }
                    item { DarkPillButton("Color Match", Icons.Rounded.AutoAwesome, tint = LabViolet, onClick = onOpenColorMatch) }
                    items(visibleLuts, key = { it.id }) { lut ->
                        DarkPillButton(lut.name, active = project.selectedLutId == lut.id, onClick = { onSelectLut(lut.id) })
                    }
                }
            }

            VideoEditTab.ADJUST -> {
                var subMode by remember { mutableStateOf("basic") }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { DarkPillButton(if (isIndonesian) "Dasar" else "Basic", active = subMode == "basic", onClick = { subMode = "basic" }) }
                    item { DarkPillButton("Curves", active = subMode == "curves", onClick = { subMode = "curves" }) }
                    item { DarkPillButton("HSL", active = subMode == "hsl", onClick = { subMode = "hsl" }) }
                    item { DarkPillButton("Split Tone", active = subMode == "split", onClick = { subMode = "split" }) }
                }
                val a = project.adjustments
                when (subMode) {
                    "basic" -> {
                        DarkSliderRow("Exposure", a.exposure, -2f..2f, String.format("%+.2f EV", a.exposure)) { v -> onUpdateAdjustments { it.copy(exposure = v) } }
                        DarkSliderRow("Contrast", a.contrast * 100f, -100f..100f, "${(a.contrast * 100f).roundToInt()}") { v -> onUpdateAdjustments { it.copy(contrast = v / 100f) } }
                        DarkSliderRow("Brightness", a.brightness * 100f, -100f..100f, "${(a.brightness * 100f).roundToInt()}") { v -> onUpdateAdjustments { it.copy(brightness = v / 100f) } }
                        DarkSliderRow("Saturation", a.saturation * 100f, -100f..100f, "${(a.saturation * 100f).roundToInt()}") { v -> onUpdateAdjustments { it.copy(saturation = v / 100f) } }
                        DarkSliderRow("Vibrance", a.vibrance * 100f, -100f..100f, "${(a.vibrance * 100f).roundToInt()}") { v -> onUpdateAdjustments { it.copy(vibrance = v / 100f) } }
                        DarkSliderRow("Temperature", a.temperature * 100f, -100f..100f, "${(a.temperature * 100f).roundToInt()}") { v -> onUpdateAdjustments { it.copy(temperature = v / 100f) } }
                        DarkSliderRow("Tint", a.tint * 100f, -100f..100f, "${(a.tint * 100f).roundToInt()}") { v -> onUpdateAdjustments { it.copy(tint = v / 100f) } }
                        DarkSliderRow("Fade", a.fade * 100f, 0f..100f, "${(a.fade * 100f).roundToInt()}%") { v -> onUpdateAdjustments { it.copy(fade = v / 100f) } }
                    }
                    "curves" -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF4F7FC)) {
                            ToneCurveEditor(
                                adjustments = a,
                                isIndonesian = isIndonesian,
                                onCurveChange = { ch, pts ->
                                    onUpdateAdjustments {
                                        when (ch) {
                                            CurveChannel.MASTER -> it.copy(curveMaster = pts)
                                            CurveChannel.RED -> it.copy(curveRed = pts)
                                            CurveChannel.GREEN -> it.copy(curveGreen = pts)
                                            CurveChannel.BLUE -> it.copy(curveBlue = pts)
                                        }
                                    }
                                },
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    "hsl" -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF4F7FC)) {
                            HslMixerPanel(
                                adjustments = a,
                                isIndonesian = isIndonesian,
                                onBandChange = { ch, band ->
                                    onUpdateAdjustments { it.withHslBand(ch, band) }
                                },
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    "split" -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF4F7FC)) {
                            SplitToningPanel(
                                adjustments = a,
                                isIndonesian = isIndonesian,
                                onUpdate = onUpdateAdjustments,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }

            VideoEditTab.FORMAT -> {
                Text(if (isIndonesian) "Rasio Kanvas" else "Aspect Ratio", color = Color(0xFF9FB0CF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoAspectRatio.entries) { ratio ->
                        DarkPillButton(ratio.label, active = project.aspectRatio == ratio, onClick = { onSetFormat(ratio) })
                    }
                }
                Text(if (isIndonesian) "Latar Kanvas" else "Canvas Background", color = Color(0xFF9FB0CF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CanvasBackgroundMode.entries) { bg ->
                        DarkPillButton(if (isIndonesian) bg.labelId else bg.labelEn, active = project.bgMode == bg, onClick = { onSetBackground(bg, AColor.parseColor("#0E1530")) })
                    }
                }
                Text(if (isIndonesian) "Template Proyek Orisinal" else "Original Project Templates", color = Color(0xFF9FB0CF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoProjectTemplate.entries) { tpl ->
                        DarkPillButton(if (isIndonesian) tpl.labelId else tpl.labelEn, tint = LabEmerald, onClick = { onApplyTemplate(tpl) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isIndonesian) "Mode Proxy (ringan untuk 4K)" else "Proxy Mode (smooth 4K edit)", color = Color.White, fontSize = 12.sp)
                    Switch(checked = project.proxyModeEnabled, onCheckedChange = { onToggleProxy() })
                }
            }
        }
    }
}
