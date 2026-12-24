package com.example.domain.editor

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CropAspectRatio(val labelId: String, val labelEn: String, val ratio: Float?) {
    FREE("Bebas", "Free", null),
    SQUARE("1:1", "1:1", 1f),
    PORTRAIT_4_5("4:5", "4:5", 4f / 5f),
    CLASSIC_3_2("3:2", "3:2", 3f / 2f),
    WIDE_16_9("16:9", "16:9", 16f / 9f),
    STORY_9_16("9:16", "9:16", 9f / 16f)
}

@Immutable
data class CropTransformState(
    val aspectRatio: CropAspectRatio = CropAspectRatio.FREE,
    val rotate90Steps: Int = 0, // 0..3
    val straightenDeg: Float = 0f, // -15..15
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val perspectiveX: Float = 0f, // -0.25..0.25
    val perspectiveY: Float = 0f  // -0.25..0.25
) {
    val isNeutral: Boolean
        get() = aspectRatio == CropAspectRatio.FREE &&
            (rotate90Steps % 4) == 0 &&
            abs(straightenDeg) < 0.05f &&
            !flipHorizontal &&
            !flipVertical &&
            abs(perspectiveX) < 0.005f &&
            abs(perspectiveY) < 0.005f
}

enum class WhiteBalancePreset(
    val labelId: String,
    val labelEn: String,
    val temperature: Float,
    val tint: Float
) {
    AS_SHOT("Asli", "As Shot", 0f, 0f),
    DAYLIGHT("Siang", "Daylight", 0.12f, 0.0f),
    CLOUDY("Berawan", "Cloudy", 0.28f, 0.04f),
    TUNGSTEN("Lampu", "Tungsten", -0.34f, -0.05f),
    FLUORESCENT("Neon", "Fluorescent", -0.14f, 0.18f)
}

@Immutable
data class DetailEffectState(
    val clarity: Float = 0f,         // -1..1 (midtone punch)
    val texture: Float = 0f,         // -1..1 (fine local detail)
    val dehaze: Float = 0f,          // 0..1 (black point & contrast haze cut)
    val noiseReduction: Float = 0f,  // 0..1 (soft denoise)
    val blur: Float = 0f,            // 0..1 (creative soft blur)
    val glow: Float = 0f             // 0..1 (dreamy highlight bloom)
) {
    val isNeutral: Boolean
        get() = abs(clarity) < 0.01f &&
            abs(texture) < 0.01f &&
            dehaze < 0.01f &&
            noiseReduction < 0.01f &&
            blur < 0.01f &&
            glow < 0.01f
}

@Immutable
data class BlemishSpot(
    val x: Float, // normalized 0..1
    val y: Float, // normalized 0..1
    val radius: Float = 0.035f
)

@Immutable
data class RetouchState(
    val skinSmooth: Float = 0f, // 0..1
    val blemishModeActive: Boolean = false,
    val spots: List<BlemishSpot> = emptyList()
) {
    val isNeutral: Boolean
        get() = skinSmooth < 0.01f && spots.isEmpty()
}

enum class MaskType(val labelId: String, val labelEn: String) {
    NONE("Mati", "Off"),
    LINEAR("Linear", "Linear"),
    RADIAL("Radial", "Radial"),
    SUBJECT("Subjek", "Subject"),
    SKY("Langit", "Sky"),
    BRUSH("Brush", "Brush")
}

@Immutable
data class MaskState(
    val type: MaskType = MaskType.NONE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val feather: Float = 0.45f,
    val exposureDelta: Float = 0.25f, // -1..1
    val warmthDelta: Float = 0f,      // -1..1
    val inverted: Boolean = false
) {
    val isNeutral: Boolean
        get() = type == MaskType.NONE || (abs(exposureDelta) < 0.01f && abs(warmthDelta) < 0.01f)
}

enum class FrameStyle(val labelId: String, val labelEn: String) {
    NONE("Tanpa", "None"),
    MINIMAL_WHITE("Putih Tipis", "Minimal"),
    POLAROID("Polaroid", "Polaroid"),
    CINEMA_BARS("Sinema 21:9", "Cinema")
}

enum class OverlayLayerType { TEXT, WATERMARK, IMAGE_ELEMENT, STICKER }

@Immutable
data class OverlayLayer(
    val id: String,
    val type: OverlayLayerType,
    val label: String,
    val text: String = "",
    val imageUri: Uri? = null,
    val colorArgb: Int = Color.WHITE,
    val x: Float = 0.5f,          // normalized 0..1
    val y: Float = 0.5f,          // normalized 0..1
    val scale: Float = 1f,        // 0.35..2.5
    val rotationDeg: Float = 0f,  // -180..180
    val opacity: Float = 1f,      // 0.1..1.0
    val shadowEnabled: Boolean = true,
    val bgRemoveThreshold: Float = 0f // 0 = off, >0 removes near-white bg on imported PNG elements
)

/**
 * Pure non-destructive photo editing container combining all Stages 1–6 controls.
 */
@Immutable
data class FullPhotoEditState(
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val crop: CropTransformState = CropTransformState(),
    val detail: DetailEffectState = DetailEffectState(),
    val retouch: RetouchState = RetouchState(),
    val mask: MaskState = MaskState(),
    val frameStyle: FrameStyle = FrameStyle.NONE,
    val layers: List<OverlayLayer> = emptyList(),
    val showWatermark: Boolean = false,
    val skinGuardEnabled: Boolean = false,
    val skinGuardStrength: Float = 0.65f,
    val showSkinMask: Boolean = false,
    val whiteBalancePreset: WhiteBalancePreset = WhiteBalancePreset.AS_SHOT
) {
    val hasAnyEdits: Boolean
        get() = !adjustments.isNeutral ||
            !crop.isNeutral ||
            !detail.isNeutral ||
            !retouch.isNeutral ||
            !mask.isNeutral ||
            frameStyle != FrameStyle.NONE ||
            layers.isNotEmpty() ||
            showWatermark
}

/**
 * Real off-main-thread processor for Crop, Rotate/Flip/Perspective, Detail/Effect, Retouch,
 * Selective Masking, Frames, Watermarks, and Overlay layers.
 */
object ExtendedEditProcessor {

    /**
     * Computes a sensible histogram-based Auto Enhance adjustment for the Light tab.
     */
    fun computeAutoEnhance(bitmap: Bitmap, base: PhotoAdjustments): PhotoAdjustments {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return base
        val step = max(1, max(bitmap.width, bitmap.height) / 96)
        var lumSum = 0.0
        var count = 0
        var darkCount = 0
        var brightCount = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val lum = (0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p)) / 255.0
                lumSum += lum
                if (lum < 0.22) darkCount++
                if (lum > 0.80) brightCount++
                count++
                x += step
            }
            y += step
        }
        if (count == 0) return base
        val meanLum = (lumSum / count).toFloat()
        val targetExp = ((0.50f - meanLum) * 1.15f).coerceIn(-0.45f, 0.55f)
        val shadowLift = if (darkCount.toFloat() / count > 0.18f) 0.24f else 0.10f
        val highlightDrop = if (brightCount.toFloat() / count > 0.14f) -0.22f else -0.08f
        return base.copy(
            exposure = targetExp,
            contrast = 0.14f,
            shadows = shadowLift,
            highlights = highlightDrop,
            vibrance = 0.16f
        )
    }

    /**
     * Removes bright near-white background pixels cleanly (with soft edge feathering)
     * for imported element cutouts inside the Elements tab.
     */
    fun removeBrightBackground(src: Bitmap, threshold: Float): Bitmap {
        val t = threshold.coerceIn(0f, 1f)
        if (t < 0.02f || src.isRecycled) return src
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val cutoff = (255f - t * 145f).coerceIn(90f, 252f)
        val softBand = 26f
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            if (a == 0) continue
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            val chroma = max(r, max(g, b)) - min(r, min(g, b))
            if (lum > cutoff && chroma < 48) {
                val factor = ((lum - cutoff) / softBand).coerceIn(0f, 1f)
                val newAlpha = (a * (1f - factor)).roundToInt().coerceIn(0, 255)
                pixels[i] = Color.argb(newAlpha, r, g, b)
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    fun applyTransformCrop(src: Bitmap, crop: CropTransformState): Bitmap {
        if (crop.isNeutral || src.isRecycled) return src
        val w = src.width.toFloat()
        val h = src.height.toFloat()
        val matrix = Matrix().apply {
            val sx = if (crop.flipHorizontal) -1f else 1f
            val sy = if (crop.flipVertical) -1f else 1f
            postScale(sx, sy, w / 2f, h / 2f)
            val deg = (crop.rotate90Steps % 4) * 90f + crop.straightenDeg
            if (abs(deg) > 0.01f) {
                postRotate(deg, w / 2f, h / 2f)
            }
            if (abs(crop.perspectiveX) > 0.005f || abs(crop.perspectiveY) > 0.005f) {
                postSkew(crop.perspectiveX, crop.perspectiveY, w / 2f, h / 2f)
            }
        }
        val transformed = runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        }.getOrDefault(src)

        val targetRatio = crop.aspectRatio.ratio ?: return transformed
        val tw = transformed.width
        val th = transformed.height
        val currentRatio = tw.toFloat() / th.coerceAtLeast(1)
        val cropRect = if (currentRatio > targetRatio) {
            val newW = (th * targetRatio).roundToInt().coerceIn(1, tw)
            val left = (tw - newW) / 2
            Rect(left, 0, left + newW, th)
        } else {
            val newH = (tw / targetRatio).roundToInt().coerceIn(1, th)
            val top = (th - newH) / 2
            Rect(0, top, tw, top + newH)
        }
        return runCatching {
            Bitmap.createBitmap(transformed, cropRect.left, cropRect.top, cropRect.width(), cropRect.height())
        }.getOrDefault(transformed)
    }

    fun applyDetailEffectsRetouchMask(
        src: Bitmap,
        detail: DetailEffectState,
        retouch: RetouchState,
        mask: MaskState
    ): Bitmap {
        if (src.isRecycled) return src
        if (detail.isNeutral && retouch.isNeutral && mask.isNeutral) return src

        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // 1. Clarity / Texture / Dehaze tonal boost via ColorMatrix
        val cm = ColorMatrix()
        val contrastBoost = 1f + detail.clarity * 0.24f + detail.texture * 0.10f + detail.dehaze * 0.34f
        val blackShift = -detail.dehaze * 28f
        val translate = 128f * (1f - contrastBoost) + blackShift
        cm.set(
            floatArrayOf(
                contrastBoost, 0f, 0f, 0f, translate,
                0f, contrastBoost, 0f, 0f, translate,
                0f, 0f, contrastBoost, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        if (detail.dehaze > 0.01f) {
            val satCm = ColorMatrix().apply { setSaturation(1f + detail.dehaze * 0.22f) }
            cm.postConcat(satCm)
        }
        basePaint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(src, 0f, 0f, basePaint)

        // 2. Soft denoise / skin smooth / creative blur using lightweight downscale-upscale pass
        val smoothAmount = max(detail.blur, max(detail.noiseReduction * 0.45f, retouch.skinSmooth * 0.42f))
        if (smoothAmount > 0.02f) {
            val factor = (1f + smoothAmount * 14f).coerceIn(1.2f, 16f)
            val sw = max(8, (w / factor).roundToInt())
            val sh = max(8, (h / factor).roundToInt())
            val blurred = Bitmap.createScaledBitmap(out, sw, sh, true)
            val softPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (smoothAmount * 210f).roundToInt().coerceIn(0, 220)
            }
            canvas.drawBitmap(blurred, Rect(0, 0, sw, sh), Rect(0, 0, w, h), softPaint)
            if (blurred !== out) blurred.recycle()
        }

        // 3. Glow highlight bloom
        if (detail.glow > 0.02f) {
            val sw = max(12, w / 8)
            val sh = max(12, h / 8)
            val bloom = Bitmap.createScaledBitmap(out, sw, sh, true)
            val glowPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (detail.glow * 125f).roundToInt().coerceIn(0, 145)
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            1.12f, 0f, 0f, 0f, 14f,
                            0f, 1.12f, 0f, 0f, 14f,
                            0f, 0f, 1.12f, 0f, 14f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            canvas.drawBitmap(bloom, Rect(0, 0, sw, sh), Rect(0, 0, w, h), glowPaint)
            if (bloom !== out) bloom.recycle()
        }

        // 4. Blemish healing spots (sampled neighbor tone feathered blend)
        if (retouch.spots.isNotEmpty()) {
            val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val minSide = min(w, h).toFloat()
            retouch.spots.forEach { spot ->
                val cx = (spot.x * w).roundToInt().coerceIn(0, w - 1)
                val cy = (spot.y * h).roundToInt().coerceIn(0, h - 1)
                val r = (spot.radius * minSide).coerceAtLeast(8f)
                val sampleX = (cx + (r * 1.15f).roundToInt()).coerceIn(0, w - 1)
                val sampleY = (cy - (r * 0.85f).roundToInt()).coerceIn(0, h - 1)
                val patchColor = out.getPixel(sampleX, sampleY)
                spotPaint.shader = RadialGradient(
                    cx.toFloat(), cy.toFloat(), r,
                    intArrayOf(
                        Color.argb(210, Color.red(patchColor), Color.green(patchColor), Color.blue(patchColor)),
                        Color.argb(120, Color.red(patchColor), Color.green(patchColor), Color.blue(patchColor)),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx.toFloat(), cy.toFloat(), r, spotPaint)
            }
        }

        // 5. Selective masking tone wash (Linear, Radial, Sky, Subject, Brush)
        if (!mask.isNeutral) {
            val isWarm = mask.warmthDelta > 0.02f
            val baseR = when {
                isWarm -> 255
                mask.warmthDelta < -0.02f -> 96
                mask.exposureDelta >= 0f -> 255
                else -> 14
            }
            val baseG = when {
                isWarm -> 196
                mask.warmthDelta < -0.02f -> 158
                mask.exposureDelta >= 0f -> 255
                else -> 21
            }
            val baseB = when {
                isWarm -> 118
                mask.warmthDelta < -0.02f -> 255
                mask.exposureDelta >= 0f -> 255
                else -> 48
            }
            val strengthAlpha = (max(abs(mask.exposureDelta), abs(mask.warmthDelta)) * 120f)
                .roundToInt().coerceIn(0, 140)
            val tintStrong = Color.argb(strengthAlpha, baseR, baseG, baseB)
            val innerCol = if (mask.inverted) Color.TRANSPARENT else tintStrong
            val outerCol = if (mask.inverted) tintStrong else Color.TRANSPARENT
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            when (mask.type) {
                MaskType.LINEAR, MaskType.SKY -> {
                    val splitY = (if (mask.type == MaskType.SKY) 0.48f else mask.centerY) * h
                    val featherPx = (mask.feather * h * 0.45f).coerceAtLeast(24f)
                    maskPaint.shader = LinearGradient(
                        0f, (splitY - featherPx).coerceAtLeast(0f),
                        0f, (splitY + featherPx).coerceAtMost(h.toFloat()),
                        innerCol, outerCol, Shader.TileMode.CLAMP
                    )
                }
                MaskType.RADIAL, MaskType.SUBJECT, MaskType.BRUSH -> {
                    val cx = mask.centerX * w
                    val cy = mask.centerY * h
                    val radius = (min(w, h) * (if (mask.type == MaskType.BRUSH) 0.28f else 0.46f + mask.feather * 0.22f))
                        .coerceAtLeast(28f)
                    maskPaint.shader = RadialGradient(
                        cx, cy, radius,
                        intArrayOf(innerCol, innerCol, outerCol),
                        floatArrayOf(0f, (1f - mask.feather).coerceIn(0.15f, 0.72f), 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                MaskType.NONE -> Unit
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), maskPaint)
        }

        return out
    }

    fun applyOverlaysAndFrame(
        src: Bitmap,
        frameStyle: FrameStyle,
        layers: List<OverlayLayer>,
        showWatermark: Boolean,
        elementBitmaps: Map<String, Bitmap>
    ): Bitmap {
        if (src.isRecycled) return src
        if (frameStyle == FrameStyle.NONE && layers.isEmpty() && !showWatermark) return src

        val w = src.width
        val h = src.height
        val pad = when (frameStyle) {
            FrameStyle.MINIMAL_WHITE -> (min(w, h) * 0.045f).roundToInt()
            FrameStyle.POLAROID -> (min(w, h) * 0.06f).roundToInt()
            else -> 0
        }
        val extraBottom = if (frameStyle == FrameStyle.POLAROID) (min(w, h) * 0.14f).roundToInt() else 0
        val outW = w + pad * 2
        val outH = h + pad * 2 + extraBottom
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        if (frameStyle == FrameStyle.MINIMAL_WHITE || frameStyle == FrameStyle.POLAROID) {
            canvas.drawColor(Color.WHITE)
        }
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))

        if (frameStyle == FrameStyle.CINEMA_BARS) {
            val barH = (outH * 0.11f)
            val barPaint = Paint().apply { color = Color.BLACK }
            canvas.drawRect(0f, 0f, outW.toFloat(), barH, barPaint)
            canvas.drawRect(0f, outH - barH, outW.toFloat(), outH.toFloat(), barPaint)
        }

        // Draw user overlay layers (text, sticker, imported element PNG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        layers.forEach { layer ->
            val cx = pad + layer.x * w
            val cy = pad + layer.y * h
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(layer.rotationDeg)
            val alphaInt = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
            when (layer.type) {
                OverlayLayerType.TEXT, OverlayLayerType.WATERMARK -> {
                    textPaint.textSize = (min(w, h) * 0.07f * layer.scale).coerceAtLeast(18f)
                    textPaint.color = layer.colorArgb
                    textPaint.alpha = alphaInt
                    if (layer.shadowEnabled) {
                        textPaint.setShadowLayer(8f, 0f, 3f, Color.argb(140, 0, 0, 0))
                    } else {
                        textPaint.clearShadowLayer()
                    }
                    canvas.drawText(layer.text.ifBlank { layer.label }, 0f, textPaint.textSize * 0.35f, textPaint)
                }
                OverlayLayerType.STICKER -> {
                    val r = (min(w, h) * 0.075f * layer.scale).coerceAtLeast(18f)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = layer.colorArgb
                        alpha = alphaInt
                        if (layer.shadowEnabled) {
                            maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.SOLID)
                        }
                    }
                    canvas.drawRoundRect(RectF(-r * 1.4f, -r * 0.65f, r * 1.4f, r * 0.65f), r * 0.65f, r * 0.65f, p)
                    textPaint.textSize = r * 0.56f
                    textPaint.color = Color.WHITE
                    textPaint.alpha = alphaInt
                    textPaint.clearShadowLayer()
                    canvas.drawText(layer.text.ifBlank { layer.label }, 0f, r * 0.20f, textPaint)
                }
                OverlayLayerType.IMAGE_ELEMENT -> {
                    val rawEl = elementBitmaps[layer.id]
                    if (rawEl != null && !rawEl.isRecycled) {
                        val el = if (layer.bgRemoveThreshold > 0.02f) {
                            removeBrightBackground(rawEl, layer.bgRemoveThreshold)
                        } else rawEl
                        val targetSize = min(w, h) * 0.28f * layer.scale
                        val ratio = el.width.toFloat() / el.height.coerceAtLeast(1)
                        val drawW = if (ratio >= 1f) targetSize else targetSize * ratio
                        val drawH = if (ratio >= 1f) targetSize / ratio else targetSize
                        val elPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = alphaInt
                        }
                        canvas.drawBitmap(
                            el,
                            Rect(0, 0, el.width, el.height),
                            RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f),
                            elPaint
                        )
                        if (el !== rawEl) el.recycle()
                    }
                }
            }
            canvas.restore()
        }

        // Subtle LutStudio signature watermark if enabled
        if (showWatermark) {
            val wmSize = (min(w, h) * 0.036f).coerceAtLeast(14f)
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 255, 255, 255)
                textSize = wmSize
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(6f, 0f, 2f, Color.argb(140, 0, 0, 0))
            }
            canvas.drawText(
                "LutStudio",
                (pad + w - wmSize * 0.9f),
                (pad + h - wmSize * 0.8f),
                wmPaint
            )
        }

        return out
    }
}
