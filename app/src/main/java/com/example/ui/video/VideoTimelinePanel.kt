package com.example.ui.video

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.video.VideoClip
import com.example.domain.video.VideoProjectState
import com.example.domain.video.VideoTransitionType
import com.example.domain.video.VisualOverlayKind
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabBlueSoft
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import kotlin.math.roundToInt

/**
 * CapCut-class Multi-Track Video Timeline:
 * - Pinch-to-zoom ruler (pxPerSec)
 * - Synchronized horizontal scroll with centered playhead needle
 * - Video track with thumbnail filmstrips, left/right trim drag handles, transition pills, keyframe diamonds
 * - Overlay/PiP track, Text/Subtitle track, Sticker/Element track, Audio waveform track
 * - Beat marker diamonds & snap feedback
 */
@Composable
fun VideoTimelinePanel(
    project: VideoProjectState,
    playheadMs: Long,
    clipThumbnails: Map<String, List<Bitmap>>,
    isPlaying: Boolean,
    isIndonesian: Boolean,
    onSeek: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onTrimClip: (clipId: String, startDeltaMs: Long, endDeltaMs: Long) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onSelectText: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onAddClipClick: () -> Unit,
    onOpenTransitionTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pxPerSec by remember { mutableFloatStateOf(72f) }
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val leadPadDp = 120.dp
    val totalMs = project.totalDurationMs.coerceAtLeast(6000L)
    val trackWidthDp: Dp = remember(totalMs, pxPerSec) {
        ((totalMs / 1000f) * pxPerSec).coerceAtLeast(240f).dp
    }

    // Keep scroll synced softly with playhead while playing
    LaunchedEffect(playheadMs, isPlaying, pxPerSec) {
        if (isPlaying) {
            val targetPx = with(density) { (((playheadMs / 1000f) * pxPerSec).dp).toPx() }.toInt()
            scrollState.scrollTo(targetPx.coerceIn(0, scrollState.maxValue))
        }
    }

    val msPerPx = 1000f / pxPerSec.coerceAtLeast(24f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0C1222))
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) {
                        pxPerSec = (pxPerSec * zoom).coerceIn(28f, 180f)
                    }
                }
            }
            .testTag("video_multi_track_timeline")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState)
                .padding(horizontal = leadPadDp)
        ) {
            Column(
                modifier = Modifier
                    .width(trackWidthDp + 96.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 1. Time Ruler + Beat Marker Diamonds
                TimelineRulerRow(
                    totalMs = totalMs,
                    pxPerSec = pxPerSec,
                    trackWidth = trackWidthDp,
                    beatMarkers = project.beatMarkers.map { it.timeMs },
                    onTapTime = { raw -> onSeek(project.snapTime(raw)) }
                )

                // 2. Main Video Track
                Row(
                    modifier = Modifier.height(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var clipOffsetCursor = 0L
                    project.clips.forEachIndexed { idx, clip ->
                        val widthDp = ((clip.timelineDurationMs / 1000f) * pxPerSec).coerceAtLeast(48f).dp
                        val selected = clip.id == project.selectedClipId
                        val thumbs = clipThumbnails[clip.uriString].orEmpty()
                        TimelineVideoClipBox(
                            clip = clip,
                            widthDp = widthDp,
                            selected = selected,
                            thumbnails = thumbs,
                            msPerPx = msPerPx,
                            onSelect = { onSelectClip(clip.id) },
                            onTrimStart = { deltaPx ->
                                val deltaMs = (deltaPx * msPerPx / density.density).toLong()
                                onTrimClip(clip.id, deltaMs, 0L)
                            },
                            onTrimEnd = { deltaPx ->
                                val deltaMs = (deltaPx * msPerPx / density.density).toLong()
                                onTrimClip(clip.id, 0L, deltaMs)
                            }
                        )
                        // Transition badge between clips
                        if (idx < project.clips.lastIndex) {
                            val hasTrans = clip.transitionOut != VideoTransitionType.NONE
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (hasTrans) LabBlue else Color(0xFF1E2942))
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable { onOpenTransitionTab(clip.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.SwapHoriz,
                                    contentDescription = "Transition",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        clipOffsetCursor += clip.timelineDurationMs
                    }

                    Spacer(Modifier.width(8.dp))
                    // Add clip "+" button (48dp touch target)
                    Surface(
                        onClick = onAddClipClick,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1D2A46),
                        border = BorderStroke(1.dp, LabBlueSoft.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .size(width = 48.dp, height = 48.dp)
                            .testTag("timeline_add_clip_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = if (isIndonesian) "Tambah Klip" else "Add Clip", tint = Color.White)
                        }
                    }
                }

                // 3. Overlay / PiP / Sticker Track
                val visualOverlays = project.overlayItems
                if (visualOverlays.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(trackWidthDp)
                            .height(26.dp)
                    ) {
                        visualOverlays.forEach { ov ->
                            val startDp = ((ov.startMs / 1000f) * pxPerSec).dp
                            val wDp = ((ov.durationMs / 1000f) * pxPerSec).coerceAtLeast(52f).dp
                            val active = ov.id == project.selectedOverlayId
                            val tint = if (ov.kind == VisualOverlayKind.PIP) Color(0xFF7C3AED) else Color(0xFF0EA5E9)
                            Row(
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(wDp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tint.copy(alpha = if (active) 0.92f else 0.56f))
                                    .border(
                                        width = if (active) 1.5.dp else 0.dp,
                                        color = if (active) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectOverlay(ov.id) }
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (ov.kind == VisualOverlayKind.PIP) Icons.Rounded.Layers else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = ov.label,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 4. Text / Subtitle Track
                if (project.textItems.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(trackWidthDp)
                            .height(26.dp)
                    ) {
                        project.textItems.forEach { txt ->
                            val startDp = ((txt.startMs / 1000f) * pxPerSec).dp
                            val wDp = ((txt.durationMs / 1000f) * pxPerSec).coerceAtLeast(52f).dp
                            val active = txt.id == project.selectedTextId
                            Row(
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(wDp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF59E0B).copy(alpha = if (active) 0.94f else 0.62f))
                                    .border(
                                        width = if (active) 1.5.dp else 0.dp,
                                        color = if (active) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectText(txt.id) }
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.TextFields, contentDescription = null, tint = Color(0xFF0E1530), modifier = Modifier.size(12.dp))
                                Text(
                                    text = txt.text,
                                    color = Color(0xFF0E1530),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 5. Audio Waveform Track
                if (project.audioItems.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(trackWidthDp)
                            .height(28.dp)
                    ) {
                        project.audioItems.forEach { aud ->
                            val startDp = ((aud.startMs / 1000f) * pxPerSec).dp
                            val wDp = ((aud.durationMs / 1000f) * pxPerSec).coerceAtLeast(58f).dp
                            val active = aud.id == project.selectedAudioId
                            Box(
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(wDp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                LabEmerald.copy(alpha = if (active) 0.92f else 0.54f),
                                                LabBlue.copy(alpha = if (active) 0.88f else 0.48f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = if (active) 1.5.dp else 0.dp,
                                        color = if (active) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectAudio(aud.id) }
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
                                    val bars = aud.waveformBars.ifEmpty { List(20) { 0.45f } }
                                    val barW = (size.width / bars.size).coerceAtLeast(2f)
                                    bars.forEachIndexed { idx, amp ->
                                        val h = (size.height * amp.coerceIn(0.15f, 1f))
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.72f),
                                            topLeft = Offset(idx * barW + 1f, (size.height - h) / 2f),
                                            size = Size((barW - 2f).coerceAtLeast(1.5f), h),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                    Text(
                                        text = aud.label,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fixed playhead indicator line synced with scroll offset
        val playheadX = with(density) {
            (leadPadDp.toPx() + ((playheadMs / 1000f) * pxPerSec).dp.toPx() - scrollState.value).roundToInt()
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(playheadX.coerceIn(8, 2200), 0) }
                .fillMaxHeight()
                .width(2.5.dp)
                .background(Color.White)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((playheadX - 5).coerceIn(3, 2195), 0) }
                .size(12.dp)
                .clip(CircleShape)
                .background(LabBlueSoft)
                .border(1.5.dp, Color.White, CircleShape)
        )

        // Subtle zoom & snap hint pill in bottom-right
        Surface(
            color = Color(0xBB0E1530),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "${pxPerSec.roundToInt()} px/s" + if (project.snapEnabled) " · SNAP" else "",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun TimelineRulerRow(
    totalMs: Long,
    pxPerSec: Float,
    trackWidth: Dp,
    beatMarkers: List<Long>,
    onTapTime: (Long) -> Unit
) {
    val totalSec = (totalMs / 1000f).toInt().coerceAtLeast(1)
    Box(
        modifier = Modifier
            .width(trackWidth)
            .height(22.dp)
            .pointerInput(totalMs, pxPerSec) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val t = ((change.position.x / size.width.coerceAtLeast(1)) * totalMs).toLong().coerceIn(0L, totalMs)
                    onTapTime(t)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val secStep = if (pxPerSec < 48f) 2 else 1
            for (s in 0..totalSec step secStep) {
                val x = (s * pxPerSec) * density
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(x, size.height * 0.45f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.5f
                )
            }
            beatMarkers.forEach { bMs ->
                val x = ((bMs / 1000f) * pxPerSec) * density
                val p = Path().apply {
                    moveTo(x, size.height * 0.15f)
                    lineTo(x + 6f, size.height * 0.50f)
                    lineTo(x, size.height * 0.85f)
                    lineTo(x - 6f, size.height * 0.50f)
                    close()
                }
                drawPath(p, color = Color(0xFFFBBF24))
            }
        }
        val secStep = if (pxPerSec < 48f) 2 else 1
        for (s in 0..totalSec step secStep) {
            Text(
                text = String.format("%d:%02d", s / 60, s % 60),
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 9.sp,
                modifier = Modifier
                    .offset(x = (s * pxPerSec).dp + 2.dp)
                    .align(Alignment.TopStart)
            )
        }
    }
}

@Composable
private fun TimelineVideoClipBox(
    clip: VideoClip,
    widthDp: Dp,
    selected: Boolean,
    thumbnails: List<Bitmap>,
    msPerPx: Float,
    onSelect: () -> Unit,
    onTrimStart: (Float) -> Unit,
    onTrimEnd: (Float) -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .clip(shape)
            .background(Color(0xFF1E2942))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                shape = shape
            )
            .clickable(onClick = onSelect)
    ) {
        if (thumbnails.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxSize()) {
                val count = ((widthDp.value / 42f).toInt()).coerceIn(1, thumbnails.size)
                for (i in 0 until count) {
                    val bmp = thumbnails[(i * thumbnails.size) / count]
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
            }
        }

        // Clip label & keyframe indicator strip
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (clip.speed != 1f) "${String.format("%.1f", clip.speed)}x" else clip.label.take(12),
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!clip.keyframes.isEmpty) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(LabBlueSoft, CircleShape)
                )
            }
        }

        // Keyframe diamonds on clip bottom
        clip.keyframes.allTimesMs.forEach { kfMs ->
            val frac = (kfMs.toFloat() / clip.timelineDurationMs.coerceAtLeast(1L)).coerceIn(0.05f, 0.95f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = widthDp * frac - 4.dp, y = (-3).dp)
                    .size(7.dp)
                    .background(Color(0xFF38BDF8), CircleShape)
                    .border(1.dp, Color.White, CircleShape)
            )
        }

        // Draggable left & right trim handles when selected
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(LabBlue)
                    .pointerInput(clip.id, msPerPx) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            onTrimStart(dragAmount)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(22.dp)
                        .background(Color.White, RoundedCornerShape(2.dp))
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(LabBlue)
                    .pointerInput(clip.id, msPerPx) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            onTrimEnd(dragAmount)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(22.dp)
                        .background(Color.White, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}
