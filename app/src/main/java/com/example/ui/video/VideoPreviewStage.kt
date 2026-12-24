package com.example.ui.video

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.domain.lut.CubeLut
import com.example.domain.video.CanvasBackgroundMode
import com.example.domain.video.KeyframeTrackProperty
import com.example.domain.video.OverlayMaskShape
import com.example.domain.video.TextAnimationStyle
import com.example.domain.video.VideoEffectType
import com.example.domain.video.VideoFontOption
import com.example.domain.video.VideoFrameStyle
import com.example.domain.video.VideoProjectState
import com.example.domain.video.VisualOverlayKind
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueSoft
import com.example.ui.theme.LabViolet
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Live Media3 ExoPlayer video stage with real-time aspect ratio canvas framing,
 * LUT/color tint grading overlay, keyframe interpolation, PiP/sticker/PNG layers,
 * animated text/subtitles, chroma key badge, effects, frames, motion-tracking reticle,
 * and tap-to-play/pause.
 */
@Composable
fun VideoPreviewStage(
    project: VideoProjectState,
    activeLut: CubeLut?,
    playheadMs: Long,
    isPlaying: Boolean,
    showOriginal: Boolean,
    isIndonesian: Boolean,
    onPlayheadTick: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPickVideo: () -> Unit,
    onMoveTrackingTarget: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hit = project.clipAtTime(playheadMs)
    val activeClip = hit?.second
    val clipStartMs = hit?.third ?: 0L
    val localClipMs = (playheadMs - clipStartMs).coerceAtLeast(0L)

    // Empty state
    if (project.clips.isEmpty() || activeClip == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color(0xFF131A2D),
                border = BorderStroke(1.dp, LabBlueSoft.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .background(LabBlue.copy(alpha = 0.22f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = LabBlueSoft, modifier = Modifier.size(32.dp))
                    }
                    Text(
                        text = if (isIndonesian) "Mulai Edit Video" else "Start Video Editing",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isIndonesian) {
                            "Pilih satu atau beberapa klip untuk timeline multi-track, LUT sinematik & ekspor 4K."
                        } else {
                            "Pick one or more clips for multi-track timeline, cinematic LUTs & 4K export."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB5C0D8),
                        textAlign = TextAlign.Center
                    )
                    PrimaryGradientButton(
                        text = if (isIndonesian) "Pilih Video" else "Pick Video",
                        onClick = onPickVideo
                    )
                }
            }
        }
        return
    }

    // Build reusable Media3 ExoPlayer instance
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    var lastLoadedUri by remember { mutableStateOf<String?>(null) }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    // Load clip URI when switching active clip
    LaunchedEffect(activeClip.id, activeClip.uriString, activeClip.trimStartMs, activeClip.trimEndMs, activeClip.isFreezeFrame) {
        if (activeClip.isFreezeFrame) {
            exoPlayer.pause()
            return@LaunchedEffect
        }
        val key = "${activeClip.id}|${activeClip.uriString}|${activeClip.trimStartMs}|${activeClip.trimEndMs}"
        if (lastLoadedUri != key) {
            lastLoadedUri = key
            val item = MediaItem.Builder()
                .setUri(Uri.parse(activeClip.uriString))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(activeClip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(activeClip.trimEndMs.coerceAtLeast(activeClip.trimStartMs + 250L))
                        .build()
                )
                .build()
            exoPlayer.setMediaItem(item)
            exoPlayer.prepare()
            exoPlayer.seekTo(localClipMs.coerceAtMost(activeClip.trimmedSourceDurationMs))
        }
    }

    // Sync play/pause, speed, volume
    LaunchedEffect(isPlaying, activeClip.speed, activeClip.muted, activeClip.volume, activeClip.isFreezeFrame) {
        if (activeClip.isFreezeFrame) {
            exoPlayer.pause()
            return@LaunchedEffect
        }
        exoPlayer.playbackParameters = PlaybackParameters(activeClip.speed.coerceIn(0.25f, 4f))
        exoPlayer.volume = if (activeClip.muted) 0f else activeClip.volume.coerceIn(0f, 2f)
        if (isPlaying) exoPlayer.play() else exoPlayer.pause()
    }

    // Advance playhead when playing
    LaunchedEffect(isPlaying, activeClip.id, project.videoDurationMs) {
        if (!isPlaying) return@LaunchedEffect
        while (isPlaying) {
            if (activeClip.isFreezeFrame) {
                val next = playheadMs + 80L
                onPlayheadTick(if (next >= project.videoDurationMs) 0L else next)
            } else {
                val speed = activeClip.speed.coerceIn(0.25f, 4f)
                val posInClip = (exoPlayer.currentPosition / speed).toLong().coerceAtLeast(0L)
                val absPos = clipStartMs + posInClip
                if (exoPlayer.playbackState == Player.STATE_ENDED || absPos >= project.videoDurationMs - 40L) {
                    val hasNextClip = (hit.first < project.clips.lastIndex)
                    if (hasNextClip) {
                        onPlayheadTick(clipStartMs + activeClip.timelineDurationMs + 10L)
                    } else {
                        onPlayheadTick(0L)
                        exoPlayer.seekTo(0L)
                    }
                } else {
                    onPlayheadTick(absPos)
                }
            }
            delay(65L)
        }
    }

    // When paused and user scrubs timeline, seek player smoothly
    LaunchedEffect(playheadMs, isPlaying) {
        if (!isPlaying && !activeClip.isFreezeFrame) {
            val targetMs = (localClipMs * activeClip.speed).toLong().coerceIn(0L, activeClip.trimmedSourceDurationMs)
            if (abs(exoPlayer.currentPosition - targetMs) > 90L) {
                exoPlayer.seekTo(targetMs)
            }
        }
    }

    // Compute live keyframe-interpolated transforms for active clip
    val kfScale = activeClip.keyframes.sample(KeyframeTrackProperty.SCALE, localClipMs, activeClip.scale)
    val kfRot = activeClip.keyframes.sample(KeyframeTrackProperty.ROTATION, localClipMs, activeClip.rotationDeg.toFloat())
    val kfOp = activeClip.keyframes.sample(KeyframeTrackProperty.OPACITY, localClipMs, activeClip.opacity)
    val stabZoom = if (activeClip.stabilized) 1f + activeClip.stabilizationStrength * 0.14f else 1f
    val mirrorSx = if (activeClip.mirrorH) -1f else 1f
    val mirrorSy = if (activeClip.mirrorV) -1f else 1f

    // Derived preview color tint approximating active LUT + Adjust (non-destructive GPU preview)
    val lutTint = remember(activeLut, project.lutIntensity, project.adjustments, showOriginal) {
        if (showOriginal || activeLut == null || project.lutIntensity < 2f) {
            Color.Transparent
        } else {
            val mid = FloatArray(3)
            activeLut.sampleTrilinear(0.5f, 0.5f, 0.5f, mid)
            val r = (mid[0] * 255f).roundToInt().coerceIn(0, 255)
            val g = (mid[1] * 255f).roundToInt().coerceIn(0, 255)
            val b = (mid[2] * 255f).roundToInt().coerceIn(0, 255)
            val alpha = ((project.lutIntensity / 100f) * 0.22f).coerceIn(0f, 0.24f)
            Color(r, g, b).copy(alpha = alpha)
        }
    }

    val canvasBgColor = when (project.bgMode) {
        CanvasBackgroundMode.BLACK -> Color.Black
        CanvasBackgroundMode.WHITE -> Color.White
        CanvasBackgroundMode.GRADIENT_BLUE -> Color(0xFF0E1530)
        CanvasBackgroundMode.CUSTOM_COLOR -> Color(project.bgColorArgb)
        CanvasBackgroundMode.BLUR -> Color(0xFF14192A)
    }

    Box(
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .aspectRatio(project.aspectRatio.ratio)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (project.bgMode == CanvasBackgroundMode.GRADIENT_BLUE) {
                        Brush.verticalGradient(listOf(Color(0xFF0E1530), Color(0xFF1E3A8A)))
                    } else {
                        Brush.verticalGradient(listOf(canvasBgColor, canvasBgColor))
                    }
                )
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .pointerInput(activeClip.trackingActive) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (activeClip.trackingActive) {
                                onMoveTrackingTarget(
                                    (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.08f, 0.92f),
                                    (offset.y / size.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                                )
                            } else {
                                onTogglePlay()
                            }
                        }
                    )
                }
        ) {
            val stageW = constraints.maxWidth
            val stageH = constraints.maxHeight

            // Video layer (or freeze-frame image)
            val videoModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = kfScale * stabZoom * mirrorSx
                    scaleY = kfScale * stabZoom * mirrorSy
                    rotationZ = kfRot
                    alpha = kfOp.coerceIn(0.1f, 1f)
                }
                .let {
                    if (!showOriginal && activeClip.effectType == VideoEffectType.BLUR) {
                        it.blur((activeClip.effectIntensity * 14f).dp)
                    } else it
                }

            if (activeClip.isFreezeFrame && activeClip.freezeImagePath != null) {
                AsyncImage(
                    model = File(activeClip.freezeImagePath),
                    contentDescription = "Freeze Frame",
                    contentScale = ContentScale.Crop,
                    modifier = videoModifier
                )
            } else {
                AndroidView(
                    modifier = videoModifier,
                    factory = { ctx ->
                        TextureView(ctx).also { tv ->
                            exoPlayer.setVideoTextureView(tv)
                        }
                    },
                    update = { tv ->
                        exoPlayer.setVideoTextureView(tv)
                    }
                )
            }

            // Live LUT & Adjust tint overlay
            if (!showOriginal && lutTint != Color.Transparent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(lutTint)
                )
            }

            // Exposure / warmth visual preview wash
            if (!showOriginal && (abs(project.adjustments.exposure) > 0.05f || abs(project.adjustments.temperature) > 0.05f)) {
                val expAlpha = (abs(project.adjustments.exposure) * 0.18f).coerceIn(0f, 0.28f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (project.adjustments.exposure >= 0f) Color.White.copy(alpha = expAlpha) else Color.Black.copy(alpha = expAlpha))
                )
                if (abs(project.adjustments.temperature) > 0.05f) {
                    val tAlpha = (abs(project.adjustments.temperature) * 0.16f).coerceIn(0f, 0.20f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (project.adjustments.temperature > 0f) Color(0xFFFFA54F).copy(alpha = tAlpha) else Color(0xFF4F8DFF).copy(alpha = tAlpha))
                    )
                }
            }

            // Effects layer (Glitch, Glow, Light Leak, Retro)
            if (!showOriginal && activeClip.effectType != VideoEffectType.NONE) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val k = activeClip.effectIntensity.coerceIn(0f, 1f)
                    when (activeClip.effectType) {
                        VideoEffectType.LIGHT_LEAK -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFFA94D).copy(alpha = 0.42f * k), Color.Transparent),
                                    center = Offset(size.width * 0.18f, size.height * 0.22f),
                                    radius = size.maxDimension * 0.65f
                                )
                            )
                        }
                        VideoEffectType.GLOW -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.24f * k), Color.Transparent),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.maxDimension * 0.58f
                                ),
                                blendMode = BlendMode.Screen
                            )
                        }
                        VideoEffectType.GLITCH -> {
                            val shift = (sin(playheadMs / 45.0).toFloat() * 14f * k)
                            for (row in 0 until 6) {
                                val y = size.height * (0.12f + row * 0.14f)
                                drawRect(
                                    color = if (row % 2 == 0) Color(0xFF00E5FF).copy(alpha = 0.20f * k) else Color(0xFFFF2E63).copy(alpha = 0.18f * k),
                                    topLeft = Offset(shift, y),
                                    size = Size(size.width, 8f + row * 2f)
                                )
                            }
                        }
                        VideoEffectType.RETRO -> {
                            drawRect(color = Color(0xFF6B4C2A).copy(alpha = 0.16f * k))
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f * k)),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.maxDimension * 0.72f
                                )
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Frame style overlay (Minimal, Polaroid, Cinema 21:9)
            when (project.frameStyle) {
                VideoFrameStyle.CINEMA_BARS -> {
                    Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxSize(0.11f).background(Color.Black))
                    Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxSize(0.11f).background(Color.Black))
                }
                VideoFrameStyle.MINIMAL_WHITE -> {
                    Box(modifier = Modifier.fillMaxSize().border(10.dp, Color.White, RoundedCornerShape(18.dp)))
                }
                VideoFrameStyle.POLAROID -> {
                    Box(modifier = Modifier.fillMaxSize().border(12.dp, Color.White, RoundedCornerShape(18.dp)))
                    Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxSize(0.13f).background(Color.White))
                }
                VideoFrameStyle.NONE -> Unit
            }

            // Active Visual Overlays (PiP, Stickers, PNGs)
            project.overlayItems.filter { playheadMs in it.startMs..it.endMs }.forEach { ov ->
                val maskShape: Shape = when (ov.maskShape) {
                    OverlayMaskShape.CIRCLE -> CircleShape
                    OverlayMaskShape.ROUNDED -> RoundedCornerShape(16.dp)
                    OverlayMaskShape.OVAL -> CircleShape
                    OverlayMaskShape.LINEAR -> RoundedCornerShape(4.dp)
                    OverlayMaskShape.NONE -> RoundedCornerShape(6.dp)
                }
                val xOff = ((ov.posX - 0.5f) * stageW).roundToInt()
                val yOff = ((ov.posY - 0.5f) * stageH).roundToInt()
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(xOff, yOff) }
                        .scale(ov.scale.coerceIn(0.25f, 2.2f))
                        .rotate(ov.rotationDeg)
                        .alpha(ov.opacity.coerceIn(0.1f, 1f))
                ) {
                    if (ov.kind == VisualOverlayKind.STICKER) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(ov.colorArgb),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f))
                        ) {
                            Text(
                                text = ov.label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    } else if (ov.uriString != null) {
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .clip(maskShape)
                                .border(
                                    width = if (ov.chromaKeyEnabled) 2.dp else 1.dp,
                                    color = if (ov.chromaKeyEnabled) Color(0xFF22C55E) else Color.White.copy(alpha = 0.7f),
                                    shape = maskShape
                                )
                        ) {
                            AsyncImage(
                                model = Uri.parse(ov.uriString),
                                contentDescription = ov.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Active Text & Auto Subtitles
            project.textItems.filter { playheadMs in it.startMs..it.endMs }.forEach { txt ->
                val localT = ((playheadMs - txt.startMs).toFloat() / txt.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                val enterAlpha = if (txt.animation == TextAnimationStyle.FADE && localT < 0.2f) localT / 0.2f else 1f
                val popScale = if (txt.animation == TextAnimationStyle.POP && localT < 0.16f) 0.7f + (localT / 0.16f) * 0.35f else 1f
                val shownText = if (txt.animation == TextAnimationStyle.TYPEWRITER) {
                    val chars = (txt.text.length * (localT / 0.55f).coerceIn(0.1f, 1f)).roundToInt()
                    txt.text.take(chars.coerceAtLeast(1))
                } else txt.text
                val fontFam = when (txt.font) {
                    VideoFontOption.SERIF -> FontFamily.Serif
                    VideoFontOption.MONO -> FontFamily.Monospace
                    VideoFontOption.SANS -> FontFamily.SansSerif
                    VideoFontOption.PLUS_JAKARTA -> MaterialTheme.typography.titleMedium.fontFamily
                }
                val xOff = ((txt.posX - 0.5f) * stageW).roundToInt()
                val yOff = ((txt.posY - 0.5f) * stageH).roundToInt()
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(xOff, yOff) }
                        .scale(txt.scale * popScale)
                        .rotate(txt.rotationDeg)
                        .alpha((txt.opacity * enterAlpha).coerceIn(0f, 1f))
                        .background(Color(txt.bgColorArgb), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = shownText,
                        color = Color(txt.colorArgb),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = fontFam,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Motion Tracking target reticle
            if (activeClip.trackingActive) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * activeClip.trackingTargetX
                    val cy = size.height * activeClip.trackingTargetY
                    drawCircle(color = LabBlueSoft, radius = 26f, center = Offset(cx, cy), style = Stroke(3f))
                    drawLine(color = Color.White, start = Offset(cx - 34f, cy), end = Offset(cx + 34f, cy), strokeWidth = 2f)
                    drawLine(color = Color.White, start = Offset(cx, cy - 34f), end = Offset(cx, cy + 34f), strokeWidth = 2f)
                }
            }

            // Subtle Before/After indicator badge
            if (showOriginal) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = if (isIndonesian) "ASLI" else "ORIGINAL",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
