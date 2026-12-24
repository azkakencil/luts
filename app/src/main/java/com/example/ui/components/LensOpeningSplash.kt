package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Konfigurasi durasi & palet untuk animasi pembuka "Lensa membuka warna".
 * Ubah angka di sini untuk menyesuaikan tempo animasi tanpa menyentuh logika gambar.
 */
object LensSplashConfig {
    /** Total durasi pembukaan pertama (ms). */
    const val FULL_DURATION_MS = 1800

    /** Total durasi pembukaan berikutnya (ms). */
    const val SHORT_DURATION_MS = 600

    /** Durasi fade sederhana saat mode "Kurangi Animasi" aktif (ms). */
    const val REDUCE_MOTION_DURATION_MS = 380

    /** Durasi fade keluar cepat saat pengguna mengetuk untuk melewati (ms). */
    const val SKIP_FADE_MS = 120

    // Palet resmi sesuai desain LutStudio
    val Background = Color(0xFFF4F7FC)
    val Blue = Color(0xFF3D6BFF)
    val LightBlue = Color(0xFF8FA9FF)
    val Navy = Color(0xFF0E1530)
    val White = Color(0xFFFFFFFF)

    // Rentang waktu ternormalisasi (basis 1800 ms)
    const val RING_START = 300f / 1800f       // 0.3 dtk
    const val RING_END = 900f / 1800f         // 0.9 dtk
    const val TEXT_START = 700f / 1800f       // 0.7 dtk
    const val TEXT_END = 1300f / 1800f        // 1.3 dtk
    const val COLOR_START = 1100f / 1800f     // 1.1 dtk
    const val COLOR_END = 1500f / 1800f       // 1.5 dtk
    const val EXIT_START = 1400f / 1800f      // 1.4 dtk
    const val EXIT_END = 1f                   // 1.8 dtk
}

private val EaseOutCubic = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseInOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val EaseInCubic = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)

private fun segmentProgress(t: Float, start: Float, end: Float): Float {
    if (end <= start) return if (t >= end) 1f else 0f
    return ((t - start) / (end - start)).coerceIn(0f, 1f)
}

/**
 * Overlay animasi pembuka "Lensa membuka warna" di atas halaman utama/Home.
 * - Berjalan mulus 60 fps menggunakan Compose Canvas + GPU graphicsLayer.
 * - Tidak menunda pemuatan data di belakangnya.
 * - Bisa dilewati dengan satu ketukan.
 */
@Composable
fun LensOpeningSplashOverlay(
    isFirstLaunch: Boolean,
    reduceMotion: Boolean,
    appName: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeline = remember { Animatable(0f) }
    val entryScale = remember { Animatable(if (reduceMotion) 1f else 0.8f) }
    val overlayAlpha = remember { Animatable(1f) }
    var isSkipping by remember { mutableStateOf(false) }

    LaunchedEffect(isFirstLaunch, reduceMotion, isSkipping) {
        if (isSkipping) {
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = LensSplashConfig.SKIP_FADE_MS, easing = EaseOutCubic)
            )
            onFinished()
            return@LaunchedEffect
        }

        if (reduceMotion) {
            // Mode "Kurangi Animasi": logo memudar halus tanpa rotasi, aperture, atau zoom
            overlayAlpha.snapTo(0f)
            overlayAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = LensSplashConfig.REDUCE_MOTION_DURATION_MS / 2, easing = EaseOutCubic)
            )
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = LensSplashConfig.REDUCE_MOTION_DURATION_MS / 2, easing = EaseInCubic)
            )
            onFinished()
        } else {
            val totalMs = if (isFirstLaunch) LensSplashConfig.FULL_DURATION_MS else LensSplashConfig.SHORT_DURATION_MS
            coroutineScope {
                launch {
                    entryScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = if (isFirstLaunch) 0.68f else Spring.DampingRatioNoBouncy,
                            stiffness = if (isFirstLaunch) 280f else Spring.StiffnessMedium
                        )
                    )
                }
                launch {
                    timeline.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = totalMs, easing = LinearEasing)
                    )
                }
            }
            onFinished()
        }
    }

    val t = timeline.value
    val exitP = if (reduceMotion) 0f else EaseInCubic.transform(segmentProgress(t, LensSplashConfig.EXIT_START, LensSplashConfig.EXIT_END))
    val containerAlpha = if (reduceMotion) overlayAlpha.value else (1f - exitP) * overlayAlpha.value
    val lensZoom = if (reduceMotion) 1f else entryScale.value * (1f + 3.6f * exitP)
    val colorP = if (reduceMotion) 1f else EaseInOutCubic.transform(segmentProgress(t, LensSplashConfig.COLOR_START, LensSplashConfig.COLOR_END))
    val ringP = if (reduceMotion) 1f else EaseInOutCubic.transform(segmentProgress(t, LensSplashConfig.RING_START, LensSplashConfig.RING_END))
    val textP = if (reduceMotion) 1f else segmentProgress(t, LensSplashConfig.TEXT_START, LensSplashConfig.TEXT_END)

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = containerAlpha.coerceIn(0f, 1f) }
            .background(LensSplashConfig.Background)
            .semantics { contentDescription = appName }
            .testTag("lens_splash_overlay")
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (!isSkipping) isSkipping = true
            },
        contentAlignment = Alignment.Center
    ) {
        if (reduceMotion) {
            Image(
                painter = painterResource(id = R.drawable.ic_lutstudio_fg),
                contentDescription = appName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(168.dp)
            )
        } else {
            LensSplashArtwork(
                size = 248.dp,
                ringProgress = ringP,
                textProgress = textP,
                colorProgress = colorP,
                modifier = Modifier.graphicsLayer {
                    scaleX = lensZoom
                    scaleY = lensZoom
                }
            )
        }
    }
}

@Composable
private fun LensSplashArtwork(
    size: Dp,
    ringProgress: Float,
    textProgress: Float,
    colorProgress: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val lensCirclePath = remember { Path() }
    val bladePath = remember { Path() }
    val shimmerPath = remember { Path() }
    val colorMatrix = remember { ColorMatrix() }
    val textPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LensSplashConfig.Navy.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isSubpixelText = true
        }
    }
    val curvedTitle = "LUT STUDIO"

    // Inner photo inside the lens transitions smoothly from grayscale (0f) to full color (1f)
    colorMatrix.setToSaturation(colorProgress.coerceIn(0f, 1f))
    val photoFilter = ColorFilter.colorMatrix(colorMatrix)
    // Match pupil diameter (2 * pupilR = 2 * 0.104f = 0.208f) offset down to cy = 0.54f * h
    val pupilSize = size * 0.214f
    val pupilOffsetY = size * 0.04f

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Layer 0: Camera body outline, shutter button, viewfinder hump, flash dot & white lens barrel
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.54f
            val center = Offset(cx, cy)
            val strokeHeavy = w * 0.036f

            val bodyW = w * 0.80f
            val bodyH = h * 0.56f
            val bodyLeft = (w - bodyW) * 0.5f
            val bodyTop = h * 0.25f
            val bodyCorner = w * 0.13f

            // Top shutter button (left)
            drawRoundRect(
                color = LensSplashConfig.Navy,
                topLeft = Offset(bodyLeft + bodyW * 0.14f, bodyTop - h * 0.048f),
                size = Size(bodyW * 0.19f, h * 0.068f),
                cornerRadius = CornerRadius(w * 0.025f, w * 0.025f)
            )
            // Top viewfinder trapezoid hump (center)
            val humpTop = bodyTop - h * 0.092f
            bladePath.reset()
            bladePath.moveTo(cx - bodyW * 0.16f, bodyTop + strokeHeavy * 0.25f)
            bladePath.lineTo(cx - bodyW * 0.105f, humpTop)
            bladePath.lineTo(cx + bodyW * 0.105f, humpTop)
            bladePath.lineTo(cx + bodyW * 0.16f, bodyTop + strokeHeavy * 0.25f)
            bladePath.close()
            drawPath(path = bladePath, color = LensSplashConfig.Navy)

            // Main rounded white body + thick navy stroke
            drawRoundRect(
                color = LensSplashConfig.White,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(bodyCorner, bodyCorner)
            )
            drawRoundRect(
                color = LensSplashConfig.Navy,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(bodyCorner, bodyCorner),
                style = Stroke(width = strokeHeavy)
            )

            // Flash indicator dot (light blue #8FA9FF, top right)
            drawCircle(
                color = LensSplashConfig.LightBlue,
                radius = w * 0.036f,
                center = Offset(bodyLeft + bodyW * 0.855f, bodyTop + bodyH * 0.18f)
            )

            // White lens face disk
            drawCircle(color = LensSplashConfig.White, radius = w * 0.268f, center = center)
        }

        // Layer 1: Circular photo preview inside the lens pupil (grayscale -> full color)
        Box(
            modifier = Modifier
                .size(pupilSize)
                .graphicsLayer { translationY = with(density) { pupilOffsetY.toPx() } }
                .clip(CircleShape)
                .background(LensSplashConfig.Blue),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_sample_landscape),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = photoFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.12f - 0.12f * colorProgress
                        scaleX = s
                        scaleY = s
                    }
            )
        }

        // Layer 2: Aperture blades, bezel rings, rotating #8FA9FF ring, curved text & glass shimmer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.54f
            val center = Offset(cx, cy)

            val strokeHeavy = w * 0.036f
            val strokeRing = w * 0.018f
            val outerR = w * 0.268f
            val innerRingR = w * 0.228f
            val faceR = w * 0.198f
            val pupilR = w * 0.104f
            val apertureOpenR = faceR * 0.99f

            // Clip inside the lens face for aperture blades + glass shimmer
            lensCirclePath.reset()
            lensCirclePath.addOval(
                androidx.compose.ui.geometry.Rect(
                    left = cx - faceR,
                    top = cy - faceR,
                    right = cx + faceR,
                    bottom = cy + faceR
                )
            )
            clipPath(lensCirclePath) {
                // Draw subtle inner iris glass ring fading into open photo
                val openFactor = EaseOutCubic.transform(ringProgress)
                val clearR = pupilR * (0.18f + 0.82f * openFactor)

                // Ring behind curved text (white annulus so "LUT STUDIO" stays crisp above the pupil)
                val textBandAlpha = (1f - colorProgress * 0.12f).coerceIn(0.88f, 1f)
                drawCircle(
                    color = LensSplashConfig.White.copy(alpha = textBandAlpha),
                    radius = faceR,
                    center = center,
                    style = Stroke(width = (faceR - clearR) * 2f)
                )

                // 7 rotating & retracting aperture blades (Navy #0E1530 with subtle Blue #3D6BFF bevel)
                val bladeCount = 7
                val bladeFade = (1f - segmentProgress(ringProgress, 0.72f, 1f)).coerceIn(0f, 1f)
                if (bladeFade > 0.01f) {
                    val irisR = faceR * (0.04f + 0.96f * openFactor)
                    val bladeRotationDeg = -40f + 105f * openFactor
                    for (i in 0 until bladeCount) {
                        val angle = bladeRotationDeg + (360f / bladeCount) * i
                        rotate(degrees = angle, pivot = center) {
                            bladePath.reset()
                            bladePath.moveTo(cx + irisR * 0.55f, cy - irisR * 0.05f)
                            bladePath.lineTo(cx + faceR * 1.45f, cy - faceR * 0.92f)
                            bladePath.lineTo(cx + faceR * 1.45f, cy + faceR * 1.15f)
                            bladePath.lineTo(cx + irisR * 0.25f, cy + faceR * 0.82f)
                            bladePath.close()
                            drawPath(
                                path = bladePath,
                                color = LensSplashConfig.Navy.copy(alpha = 0.92f * bladeFade)
                            )
                            drawPath(
                                path = bladePath,
                                color = LensSplashConfig.Blue.copy(alpha = 0.35f * bladeFade),
                                style = Stroke(width = w * 0.004f)
                            )
                        }
                    }
                }

                // Crisp pupil bezel ring matching the logo (#0E1530) with tiny blue tint accent
                drawCircle(
                    color = LensSplashConfig.Navy,
                    radius = pupilR + strokeHeavy * 0.42f,
                    center = center,
                    style = Stroke(width = strokeHeavy * 0.85f)
                )
                drawCircle(
                    color = LensSplashConfig.Blue.copy(alpha = 0.35f * (1f - colorProgress)),
                    radius = pupilR,
                    center = center
                )

                // Specular glass dot inside pupil (fades slightly as full photo reveals)
                drawCircle(
                    color = LensSplashConfig.White.copy(alpha = 0.92f - 0.55f * colorProgress),
                    radius = w * 0.019f,
                    center = Offset(cx - pupilR * 0.34f, cy - pupilR * 0.34f)
                )

                // Diagonal glass shimmer sweep during phase 4 (1.1–1.5s)
                val shimmerP = segmentProgress(colorProgress, 0.0f, 1.0f)
                if (shimmerP in 0.01f..0.99f) {
                    val travel = (shimmerP - 0.5f) * faceR * 3.1f
                    val bandW = faceR * 0.42f
                    val startX = cx + travel - bandW
                    shimmerPath.reset()
                    shimmerPath.moveTo(startX, cy - faceR)
                    shimmerPath.lineTo(startX + bandW, cy - faceR)
                    shimmerPath.lineTo(startX + bandW - faceR * 0.85f, cy + faceR)
                    shimmerPath.lineTo(startX - faceR * 0.85f, cy + faceR)
                    shimmerPath.close()
                    drawPath(
                        path = shimmerPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                LensSplashConfig.White.copy(alpha = 0.65f),
                                LensSplashConfig.LightBlue.copy(alpha = 0.32f),
                                Color.Transparent
                            ),
                            start = Offset(startX - faceR * 0.4f, cy - faceR * 0.5f),
                            end = Offset(startX + bandW, cy + faceR * 0.5f)
                        )
                    )
                }
            }

            // Outer navy lens ring
            drawCircle(
                color = LensSplashConfig.Navy,
                radius = outerR,
                center = center,
                style = Stroke(width = strokeHeavy * 0.95f)
            )

            // Rotating light-blue lens ring (#8FA9FF) + subtle calibration arc ticks
            val ringAngle = -60f + 180f * EaseInOutCubic.transform(ringProgress)
            rotate(degrees = ringAngle, pivot = center) {
                drawCircle(
                    color = LensSplashConfig.LightBlue,
                    radius = innerRingR,
                    center = center,
                    style = Stroke(width = strokeRing)
                )
                drawArc(
                    color = LensSplashConfig.Blue.copy(alpha = 0.88f),
                    startAngle = -35f,
                    sweepAngle = 58f,
                    useCenter = false,
                    topLeft = Offset(cx - innerRingR, cy - innerRingR),
                    size = Size(innerRingR * 2f, innerRingR * 2f),
                    style = Stroke(width = strokeRing * 1.15f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = LensSplashConfig.White.copy(alpha = 0.85f),
                    startAngle = 140f,
                    sweepAngle = 32f,
                    useCenter = false,
                    topLeft = Offset(cx - innerRingR, cy - innerRingR),
                    size = Size(innerRingR * 2f, innerRingR * 2f),
                    style = Stroke(width = strokeRing * 0.6f, cap = StrokeCap.Round)
                )
            }

            // Thin inner navy border framing the aperture area
            drawCircle(
                color = LensSplashConfig.Navy,
                radius = apertureOpenR,
                center = center,
                style = Stroke(width = strokeRing * 0.7f)
            )

            // Curved "LUT STUDIO" text letter-by-letter along the upper inside ring of the lens
            if (textProgress > 0.01f) {
                textPaint.textSize = w * 0.044f
                textPaint.letterSpacing = 0.04f
                val textR = faceR * 0.785f
                val totalSpreadDeg = 124f
                val startAngleDeg = -90f - totalSpreadDeg / 2f
                val count = curvedTitle.length
                val stepDeg = totalSpreadDeg / (count - 1).coerceAtLeast(1)
                val native = drawContext.canvas.nativeCanvas

                for (i in 0 until count) {
                    val ch = curvedTitle[i]
                    if (ch == ' ') continue
                    val charStart = i.toFloat() / (count + 1.5f)
                    val charEnd = (i + 2.2f) / (count + 1.5f)
                    val localAlpha = EaseOutCubic.transform(segmentProgress(textProgress, charStart, charEnd))
                    if (localAlpha <= 0.01f) continue

                    val deg = startAngleDeg + stepDeg * i
                    val rad = deg * (PI / 180.0)
                    val x = cx + (textR * cos(rad)).toFloat()
                    val y = cy + (textR * sin(rad)).toFloat()
                    val liftOffset = (1f - localAlpha) * w * 0.018f

                    textPaint.alpha = (localAlpha * 255f).toInt().coerceIn(0, 255)
                    native.save()
                    native.translate(x, y + liftOffset)
                    native.rotate(deg + 90f)
                    native.drawText(ch.toString(), 0f, 0f, textPaint)
                    native.restore()
                }
            }
        }
    }
}

@Preview(name = "Lens Opening - Mid Reveal", widthDp = 360, heightDp = 780, showBackground = true)
@Composable
private fun PreviewLensOpeningMid() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LensSplashConfig.Background),
        contentAlignment = Alignment.Center
    ) {
        LensSplashArtwork(
            size = 248.dp,
            ringProgress = 0.75f,
            textProgress = 1f,
            colorProgress = 0.55f
        )
    }
}
