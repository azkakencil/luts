package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LabBlue
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabViolet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

/**
 * Silky ease-out curve that gently blooms from a tiny dot,
 * sweeps smoothly outward, and decelerates softly into the screen corners.
 */
private val CenterRevealEasing = CubicBezierEasing(0.32f, 0.0f, 0.16f, 1.0f)

private fun computeRevealCenter(size: Size, originFraction: Offset?): Offset {
    return if (originFraction == null) {
        Offset(size.width / 2f, size.height / 2f)
    } else {
        Offset(
            x = (originFraction.x.coerceIn(0f, 1f)) * size.width,
            y = (originFraction.y.coerceIn(0f, 1f)) * size.height
        )
    }
}

private fun computeMaxCornerRadius(size: Size, center: Offset): Float {
    val dx = maxOf(center.x, size.width - center.x)
    val dy = maxOf(center.y, size.height - center.y)
    return hypot(dx, dy) * 1.05f
}

@Immutable
private class CircularRevealShape(
    private val progress: Float,
    private val originFraction: Offset?
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val center = computeRevealCenter(size, originFraction)
        val maxRadius = computeMaxCornerRadius(size, center)
        val currentRadius = (maxRadius * progress).coerceAtLeast(0f)
        val path = Path().apply {
            addOval(
                Rect(
                    left = center.x - currentRadius,
                    top = center.y - currentRadius,
                    right = center.x + currentRadius,
                    bottom = center.y + currentRadius
                )
            )
        }
        return Outline.Generic(path)
    }
}

class ThemeRevealState(
    private val scope: CoroutineScope,
    private val captureLayer: GraphicsLayer
) {
    val progress = Animatable(1f)
    var isAnimating by mutableStateOf(false)
        private set
    var snapshot by mutableStateOf<ImageBitmap?>(null)
        private set
    var fallbackColor by mutableStateOf(Color(0xFFF4F7FC))
        private set
    var targetIsDark by mutableStateOf(false)
        private set
    var originFraction by mutableStateOf<Offset?>(null)
        private set
    var useBrandRing by mutableStateOf(false)
        private set

    private var isCapturing = false

    fun revealThemeChange(
        fromDark: Boolean,
        toDark: Boolean,
        reduceMotion: Boolean,
        onApplyTheme: () -> Unit
    ) {
        if (fromDark == toDark || isAnimating || isCapturing) return

        targetIsDark = toDark
        originFraction = null
        useBrandRing = false
        fallbackColor = if (fromDark) Color(0xFF0D1017) else Color(0xFFF4F7FC)

        runReveal(
            reduceMotion = reduceMotion,
            durationMs = 720,
            onApply = onApplyTheme
        )
    }

    /**
     * Responsive dot-to-fullscreen circular iris reveal anchored to [originFraction]
     * (normalized 0..1 coordinates inside the root layout, or null for exact center).
     */
    fun revealFromPoint(
        originFraction: Offset?,
        isDarkBackdrop: Boolean,
        reduceMotion: Boolean,
        durationMs: Int = 780,
        onApply: () -> Unit
    ) {
        if (isAnimating || isCapturing) {
            onApply()
            return
        }

        targetIsDark = isDarkBackdrop
        this.originFraction = originFraction
        useBrandRing = true
        fallbackColor = if (isDarkBackdrop) Color(0xFF0D1017) else Color(0xFFF4F7FC)

        runReveal(
            reduceMotion = reduceMotion,
            durationMs = durationMs,
            onApply = onApply
        )
    }

    private fun runReveal(
        reduceMotion: Boolean,
        durationMs: Int,
        onApply: () -> Unit
    ) {
        if (reduceMotion) {
            onApply()
            return
        }

        scope.launch {
            isCapturing = true
            // Capture the exact rendered previous frame FIRST so there is zero flash.
            val captured = runCatching {
                captureLayer.toImageBitmap()
            }.getOrNull()

            snapshot = captured
            progress.snapTo(0f)
            isAnimating = true
            isCapturing = false
            onApply()

            withContext(Dispatchers.Main) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = durationMs,
                        easing = CenterRevealEasing
                    )
                )
            }

            snapshot = null
            originFraction = null
            useBrandRing = false
            isAnimating = false
        }
    }
}

@Composable
fun rememberThemeRevealState(): Pair<ThemeRevealState, GraphicsLayer> {
    val scope = rememberCoroutineScope()
    val captureLayer = rememberGraphicsLayer()
    val state = remember(scope, captureLayer) {
        ThemeRevealState(scope = scope, captureLayer = captureLayer)
    }
    return state to captureLayer
}

/**
 * Wraps the entire app root so Light/Dark mode and Onboarding->Home transitions bloom
 * smoothly outward from a tiny point to full screen over a frozen snapshot of the previous screen.
 */
@Composable
fun ThemeRevealHost(
    state: ThemeRevealState,
    captureLayer: GraphicsLayer,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val animating = state.isAnimating
    val revealProgress = state.progress.value
    val oldSnapshot = state.snapshot
    val origin = state.originFraction
    val brandRing = state.useBrandRing

    Box(modifier = modifier.fillMaxSize()) {
        // Frozen previous-screen backdrop visible outside the expanding circle.
        if (animating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(state.fallbackColor)
            ) {
                if (oldSnapshot != null) {
                    Image(
                        bitmap = oldSnapshot,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Live app content: recorded into GPU layer while idle, circular-clipped while revealing.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (animating) {
                        clip = true
                        shape = CircularRevealShape(revealProgress, origin)
                        if (brandRing) {
                            // Subtle scale-bloom locked to the exact tap point into crisp 1.0x full screen
                            val bloomScale = 0.94f + 0.06f * revealProgress
                            transformOrigin = TransformOrigin(origin?.x ?: 0.5f, origin?.y ?: 0.5f)
                            scaleX = bloomScale
                            scaleY = bloomScale
                        } else {
                            transformOrigin = TransformOrigin.Center
                            scaleX = 1f
                            scaleY = 1f
                        }
                    } else {
                        clip = false
                        transformOrigin = TransformOrigin.Center
                        scaleX = 1f
                        scaleY = 1f
                    }
                }
                .drawWithContent {
                    if (!animating) {
                        captureLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(captureLayer)
                    } else {
                        drawContent()
                    }
                }
        ) {
            content()
        }

        // Expanding seed dot & luminous edge ring tracking the circular wipe boundary.
        if (animating && revealProgress < 0.995f) {
            val brandBrush = remember {
                Brush.linearGradient(listOf(LabCyan, LabBlue, LabViolet))
            }
            val monoRingColor = if (state.targetIsDark) {
                Color(0xFFFFFFFF)
            } else {
                Color(0xFF0B0B0F)
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = computeRevealCenter(size, origin)
                val maxRadius = computeMaxCornerRadius(size, center)
                val currentRadius = maxRadius * revealProgress

                if (brandRing) {
                    // Luminous expanding seed droplet that opens into Home
                    if (revealProgress < 0.28f) {
                        val dotAlpha = (1f - (revealProgress / 0.28f)).coerceIn(0f, 1f) * 0.85f
                        val dotRadius = 8.dp.toPx() + currentRadius * 0.16f
                        drawCircle(
                            brush = brandBrush,
                            radius = dotRadius.coerceAtMost(32.dp.toPx()),
                            center = center,
                            alpha = dotAlpha
                        )
                    }

                    // Soft halo + crisp gradient rim following the expanding circle
                    val rimAlpha = (1f - revealProgress).coerceIn(0f, 1f)
                    if (currentRadius > 2f && rimAlpha > 0.01f) {
                        drawCircle(
                            brush = brandBrush,
                            radius = currentRadius,
                            center = center,
                            alpha = rimAlpha * 0.24f,
                            style = Stroke(width = 14.dp.toPx())
                        )
                        drawCircle(
                            brush = brandBrush,
                            radius = currentRadius,
                            center = center,
                            alpha = rimAlpha * 0.72f,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                } else {
                    if (revealProgress < 0.22f) {
                        val dotAlpha = (1f - (revealProgress / 0.22f)).coerceIn(0f, 1f) * 0.65f
                        val dotRadius = 6.dp.toPx() + currentRadius * 0.25f
                        drawCircle(
                            color = monoRingColor.copy(alpha = dotAlpha),
                            radius = dotRadius.coerceAtMost(24.dp.toPx()),
                            center = center
                        )
                    }

                    val edgeAlpha = (1f - revealProgress).coerceIn(0f, 1f) * 0.36f
                    if (currentRadius > 2f && edgeAlpha > 0.01f) {
                        drawCircle(
                            color = monoRingColor.copy(alpha = edgeAlpha),
                            radius = currentRadius,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}
