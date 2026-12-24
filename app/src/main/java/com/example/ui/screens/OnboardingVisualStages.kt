package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabInkPrimary
import com.example.ui.theme.LabViolet
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private data class MoodPreset(
    val labelId: String,
    val labelEn: String,
    val accent: Color,
    val matrixValues: FloatArray
)

private val OnboardingMoods = listOf(
    MoodPreset(
        labelId = "Teal Gold",
        labelEn = "Teal Gold",
        accent = LabCyan,
        matrixValues = floatArrayOf(
            1.16f, 0.04f, -0.04f, 0f, 10f,
            0.02f, 1.08f, 0.02f, 0f, 4f,
            -0.06f, 0.08f, 1.18f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    MoodPreset(
        labelId = "Film Hangat",
        labelEn = "Warm Film",
        accent = LabBlue,
        matrixValues = floatArrayOf(
            1.14f, 0.06f, 0.00f, 0f, 14f,
            0.02f, 1.02f, 0.02f, 0f, 6f,
            -0.04f, 0.00f, 0.88f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    MoodPreset(
        labelId = "Vivid Pro",
        labelEn = "Vivid Pro",
        accent = LabViolet,
        matrixValues = floatArrayOf(
            1.28f, -0.10f, -0.08f, 0f, 4f,
            -0.06f, 1.24f, -0.08f, 0f, 2f,
            -0.04f, -0.06f, 1.28f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private fun buildRawMutedMatrix(): ColorMatrix {
    return ColorMatrix(
        floatArrayOf(
            0.52f, 0.34f, 0.14f, 0f, -6f,
            0.22f, 0.62f, 0.16f, 0f, -4f,
            0.18f, 0.28f, 0.54f, 0f, -2f,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

private fun blendMatrix(target: FloatArray, strength: Float): ColorMatrix {
    val s = strength.coerceIn(0f, 1f)
    val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
    val out = FloatArray(20) { i ->
        identity[i] + (target[i] - identity[i]) * s
    }
    return ColorMatrix(out)
}

/**
 * Page 1 Stage: Interactive Before / After split curtain + live LUT mood chips.
 */
@Composable
internal fun BeforeAfterShowcaseStage(
    isIndonesian: Boolean,
    pageOffset: Float,
    onDragActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val isDark = LocalIsDarkMode.current
    var selectedMood by remember { mutableIntStateOf(0) }
    var hasUserDragged by remember { mutableStateOf(false) }
    val splitFraction = remember { Animatable(0.50f) }
    var liveSplit by remember { mutableFloatStateOf(0.50f) }
    var pendingTarget by remember { mutableFloatStateOf(0.50f) }
    val activeMood = OnboardingMoods[selectedMood]

    // Gentle intro sweep inviting the user to drag the divider
    LaunchedEffect(reduceMotion) {
        if (!reduceMotion && !hasUserDragged) {
            delay(500)
            if (!hasUserDragged) {
                splitFraction.animateTo(0.28f, tween(650, easing = FastOutSlowInEasing))
                liveSplit = splitFraction.value
            }
            if (!hasUserDragged) {
                splitFraction.animateTo(0.68f, tween(800, easing = FastOutSlowInEasing))
                liveSplit = splitFraction.value
            }
            if (!hasUserDragged) {
                splitFraction.animateTo(0.48f, spring(dampingRatio = 0.78f, stiffness = 240f))
                liveSplit = splitFraction.value
            }
        }
    }

    LaunchedEffect(pendingTarget, hasUserDragged) {
        if (hasUserDragged) {
            splitFraction.snapTo(pendingTarget)
            liveSplit = pendingTarget
        }
    }

    val rawMatrix = remember { buildRawMutedMatrix() }
    val gradedMatrix = remember(selectedMood) { ColorMatrix(activeMood.matrixValues) }
    val pillAccent by animateColorAsState(
        targetValue = activeMood.accent,
        animationSpec = tween(260),
        label = "mood_accent"
    )
    val parallaxX = pageOffset * -32f
    val chipSurface = if (isDark) Color(0xCC151B27) else Color(0xECFFFFFF)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = pillAccent.copy(alpha = 0.25f),
                    spotColor = LabBlue.copy(alpha = 0.20f)
                )
                .clip(RoundedCornerShape(30.dp))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.90f), pillAccent.copy(alpha = 0.45f))
                    ),
                    shape = RoundedCornerShape(30.dp)
                )
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        hasUserDragged = true
                        pendingTarget = (offset.x / size.width.toFloat()).coerceIn(0.10f, 0.90f)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            hasUserDragged = true
                            pendingTarget = splitFraction.value
                            liveSplit = splitFraction.value
                            onDragActiveChange(true)
                        },
                        onDragEnd = { onDragActiveChange(false) },
                        onDragCancel = { onDragActiveChange(false) },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (pendingTarget + dragAmount / size.width.toFloat()).coerceIn(0.08f, 0.92f)
                            pendingTarget = next
                            liveSplit = next
                        }
                    )
                }
        ) {
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
            val currentSplit = if (hasUserDragged) liveSplit else splitFraction.value
            val splitPx = widthPx * currentSplit

            // Graded right/full background layer
            Image(
                painter = painterResource(id = R.drawable.img_sample_landscape),
                contentDescription = if (isIndonesian) "Foto setelah color grading" else "Photo after color grading",
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(gradedMatrix),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                        translationX = parallaxX
                    }
            )

            // Un-graded raw muted left clipped layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(right = size.width * currentSplit) {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sample_landscape),
                    contentDescription = if (isIndonesian) "Foto asli sebelum LUT" else "Original photo before LUT",
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(rawMatrix),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.06f
                            scaleY = 1.06f
                            translationX = parallaxX
                        }
                )
            }

            // Soft edge scrims solely for legible corner badges
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent)))
            )

            // Divider line + glowing handle
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(2.dp)
                    .offset { IntOffset((splitPx - 1.dp.toPx()).roundToInt(), 0) }
                    .background(Color.White.copy(alpha = 0.94f))
            )

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((splitPx - 24.dp.toPx()).roundToInt(), 0) }
                    .size(48.dp)
                    .shadow(10.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.3f))
                    .background(Color.White, CircleShape)
                    .border(2.dp, pillAccent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CompareArrows,
                    contentDescription = if (isIndonesian) "Geser perbandingan" else "Drag comparison",
                    tint = LabInkPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Top corner labels
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = if (isIndonesian) "Asli" else "Before",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = pillAccent.copy(alpha = 0.90f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isIndonesian) activeMood.labelId else activeMood.labelEn,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            // Bottom subtle drag hint pill
            Surface(
                shape = CircleShape,
                color = chipSurface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = if (isIndonesian) "Geser garis atau pilih mood di bawah" else "Drag divider or tap a mood below",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Interactive LUT mood pills row (48dp touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OnboardingMoods.forEachIndexed { idx, mood ->
                val active = selectedMood == idx
                val bg by animateColorAsState(
                    targetValue = if (active) mood.accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    animationSpec = tween(220),
                    label = "chip_bg_$idx"
                )
                val fg by animateColorAsState(
                    targetValue = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(220),
                    label = "chip_fg_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(bg)
                        .border(
                            width = 1.dp,
                            color = if (active) mood.accent else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { selectedMood = idx }
                        .testTag("onboarding_mood_chip_$idx")
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isIndonesian) mood.labelId else mood.labelEn,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Page 2 Stage: Portrait preview with interactive live Intensity slider + animated RGB histogram.
 */
@Composable
internal fun LiveGradeShowcaseStage(
    isIndonesian: Boolean,
    pageOffset: Float,
    onDragActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val isDark = LocalIsDarkMode.current
    var intensity by remember { mutableFloatStateOf(0.76f) }

    val warmTarget = remember {
        floatArrayOf(
            1.15f, 0.04f, 0f, 0f, 12f,
            0.02f, 1.04f, 0.02f, 0f, 5f,
            -0.05f, 0.02f, 0.92f, 0f, 4f,
            0f, 0f, 0f, 1f, 0f
        )
    }
    val smoothIntensity by animateFloatAsState(
        targetValue = intensity,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "grade_intensity"
    )
    val filter = remember(smoothIntensity) { ColorFilter.colorMatrix(blendMatrix(warmTarget, smoothIntensity)) }

    val wavePhase = if (reduceMotion) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "histogram_wave")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "wave_p"
        )
        p
    }

    val panelColor = if (isDark) Color(0xD9151B27) else Color(0xE8FFFFFF)
    val parallaxX = pageOffset * -28f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = LabBlue.copy(alpha = 0.24f),
                spotColor = LabViolet.copy(alpha = 0.20f)
            )
            .clip(RoundedCornerShape(30.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), LabBlue.copy(alpha = 0.42f))),
                shape = RoundedCornerShape(30.dp)
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_sample_portrait),
            contentDescription = if (isIndonesian) "Contoh potret dengan Skin Guard" else "Sample portrait with Skin Guard",
            contentScale = ContentScale.Crop,
            colorFilter = filter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.05f
                    scaleY = 1.05f
                    translationX = parallaxX
                }
        )

        // Subtle Skin Guard status pill at top-start
        Surface(
            shape = CircleShape,
            color = panelColor,
            border = BorderStroke(1.dp, LabEmerald.copy(alpha = 0.45f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FaceRetouchingNatural,
                    contentDescription = null,
                    tint = LabEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isIndonesian) "Kulit Alami Aktif" else "Skin Guard On",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        // Docked glass control panel at bottom with live RGB histogram + interactive slider
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = panelColor,
            border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.16f else 0.78f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isIndonesian) "Histogram RGB Live" else "Live RGB Histogram",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "${(intensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = LabBlue
                    )
                }

                // Live procedural RGB curves responding to slider value
                LiveRgbHistogramCanvas(
                    intensity = smoothIntensity,
                    wavePhase = wavePhase,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                )

                Slider(
                    value = intensity,
                    onValueChange = {
                        onDragActiveChange(true)
                        intensity = it
                    },
                    onValueChangeFinished = { onDragActiveChange(false) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = LabBlue,
                        activeTrackColor = LabBlue,
                        inactiveTrackColor = LabBlue.copy(alpha = 0.20f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("onboarding_intensity_slider")
                )
            }
        }
    }
}

@Composable
private fun LiveRgbHistogramCanvas(
    intensity: Float,
    wavePhase: Float,
    modifier: Modifier = Modifier
) {
    val redPath = remember { Path() }
    val greenPath = remember { Path() }
    val bluePath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val steps = 28
        val shift = (intensity - 0.5f) * 0.14f

        fun buildCurve(path: Path, peak: Float, spread: Float, gain: Float, phaseShift: Float) {
            path.reset()
            path.moveTo(0f, h)
            for (i in 0..steps) {
                val xNorm = i.toFloat() / steps
                val wob = sin(wavePhase + phaseShift + xNorm * 4.5f) * 0.04f
                val d = xNorm - (peak + wob)
                val v = exp(-(d * d) / (2f * spread * spread)) * gain
                val secondary = exp(-((xNorm - 0.24f) * (xNorm - 0.24f)) / 0.025f) * 0.28f
                val y = h - ((v + secondary).coerceIn(0f, 0.96f) * h)
                path.lineTo(xNorm * w, y)
            }
            path.lineTo(w, h)
            path.close()
        }

        // Subtle baseline grid
        drawLine(
            color = Color(0x220E1530),
            start = Offset(0f, h - 1f),
            end = Offset(w, h - 1f),
            strokeWidth = 1f
        )

        buildCurve(redPath, peak = 0.62f + shift, spread = 0.17f, gain = 0.72f + 0.18f * intensity, phaseShift = 0f)
        buildCurve(greenPath, peak = 0.50f + shift * 0.4f, spread = 0.19f, gain = 0.68f, phaseShift = 1.4f)
        buildCurve(bluePath, peak = 0.38f - shift, spread = 0.18f, gain = 0.76f - 0.15f * intensity, phaseShift = 2.8f)

        drawPath(redPath, color = Color(0xFFFF6B8A).copy(alpha = 0.28f))
        drawPath(greenPath, color = LabEmerald.copy(alpha = 0.26f))
        drawPath(bluePath, color = LabBlue.copy(alpha = 0.30f))

        drawPath(redPath, color = Color(0xFFFF6B8A), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        drawPath(greenPath, color = LabEmerald, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        drawPath(bluePath, color = LabBlue, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
    }
}

/**
 * Page 3 Stage: Night neon showcase with softly floating .cube / SmoothCam export cards.
 */
@Composable
internal fun SmoothCamExportStage(
    isIndonesian: Boolean,
    pageOffset: Float,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val isDark = LocalIsDarkMode.current

    val floatOffset = if (reduceMotion) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "export_float")
        val f by inf.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "float_y"
        )
        f
    }

    val panelBg = if (isDark) Color(0xEB161C29) else Color(0xF2FFFFFF)
    val parallaxX = pageOffset * -28f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = LabViolet.copy(alpha = 0.26f),
                spotColor = LabBlue.copy(alpha = 0.22f)
            )
            .clip(RoundedCornerShape(30.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), LabViolet.copy(alpha = 0.50f))),
                shape = RoundedCornerShape(30.dp)
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_sample_night),
            contentDescription = if (isIndonesian) "Contoh foto malam sinematik" else "Sample cinematic night photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.06f
                    scaleY = 1.06f
                    translationX = parallaxX
                }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.42f))
                    )
                )
        )

        // Floating top-right status badge
        Surface(
            shape = CircleShape,
            color = panelBg,
            border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .graphicsLayer { translationY = floatOffset * 0.7f }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = LabEmerald,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isIndonesian) "100% Di Perangkat" else "100% On-Device",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Stacked floating export cards at the bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp)
                .graphicsLayer { translationY = -floatOffset * 0.6f },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExportChipCard(
                icon = Icons.Rounded.FileDownload,
                accent = LabBlue,
                title = "TokyoNight_33.cube",
                subtitle = if (isIndonesian) "Siap di Download/LutStudio/" else "Ready in Download/LutStudio/",
                bg = panelBg
            )
            ExportChipCard(
                icon = Icons.Rounded.Share,
                accent = LabViolet,
                title = if (isIndonesian) "Kirim ke SmoothCam" else "Send to SmoothCam",
                subtitle = if (isIndonesian) "Share Sheet • Folder SAF • Panduan" else "Share Sheet • SAF Folder • Guide",
                bg = panelBg
            )
        }
    }
}

@Composable
private fun ExportChipCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    bg: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
