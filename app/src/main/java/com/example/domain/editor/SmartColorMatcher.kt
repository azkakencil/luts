package com.example.domain.editor

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.lut.CubeLut
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Section 3.8 — Smart Color Match (Reinhard statistical transfer in CIE Lab color space).
 *
 * Maps the mean and clamped standard deviation of L*, a*, b* from a [reference] photo onto
 * the [source] photo with soft gamut clamping so extreme color casts stay realistic.
 * Note: results are statistical approximations, not exact pixel-level copies.
 */
object SmartColorMatcher {

    data class LabStats(
        val meanL: Float,
        val stdL: Float,
        val meanA: Float,
        val stdA: Float,
        val meanB: Float,
        val stdB: Float
    )

    fun computeLabStats(bitmap: Bitmap): LabStats {
        val w = bitmap.width
        val h = bitmap.height
        val count = w * h
        if (count == 0) return LabStats(50f, 15f, 0f, 10f, 0f, 10f)
        val px = IntArray(count)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val step = max(1, count / 16_000)

        var n = 0
        var sL = 0.0
        var sL2 = 0.0
        var sA = 0.0
        var sA2 = 0.0
        var sB = 0.0
        var sB2 = 0.0
        val outLab = FloatArray(3)

        var i = 0
        while (i < count) {
            val c = px[i]
            rgbToLab((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, outLab)
            val l = outLab[0].toDouble()
            val a = outLab[1].toDouble()
            val b = outLab[2].toDouble()
            sL += l; sL2 += l * l
            sA += a; sA2 += a * a
            sB += b; sB2 += b * b
            n++
            i += step
        }

        val mL = sL / n
        val mA = sA / n
        val mB = sB / n
        return LabStats(
            meanL = mL.toFloat(),
            stdL = sqrt(max(1.0, sL2 / n - mL * mL)).toFloat(),
            meanA = mA.toFloat(),
            stdA = sqrt(max(1.0, sA2 / n - mA * mA)).toFloat(),
            meanB = mB.toFloat(),
            stdB = sqrt(max(1.0, sB2 / n - mB * mB)).toFloat()
        )
    }

    /**
     * Applies Reinhard Lab color transfer from [reference] to [source].
     * Uses clamped gain ratios (0.55..1.65) and optional Skin Tone Protection.
     */
    fun applyMatch(
        source: Bitmap,
        reference: Bitmap,
        strength: Float,
        protectSkin: Boolean,
        skinProtectionStrength: Float = 0.75f
    ): Bitmap {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.001f) return source

        val srcStats = computeLabStats(source)
        val refStats = computeLabStats(reference)

        val gainL = (refStats.stdL / srcStats.stdL).coerceIn(0.65f, 1.45f)
        val gainA = (refStats.stdA / srcStats.stdA).coerceIn(0.55f, 1.65f)
        val gainB = (refStats.stdB / srcStats.stdB).coerceIn(0.55f, 1.65f)

        val w = source.width
        val h = source.height
        val count = w * h
        val px = IntArray(count)
        source.getPixels(px, 0, w, 0, 0, w, h)
        val out = IntArray(count)
        val lab = FloatArray(3)
        val rgb = IntArray(3)

        for (i in 0 until count) {
            val c = px[i]
            val a = (c ushr 24) and 0xFF
            val r0 = (c ushr 16) and 0xFF
            val g0 = (c ushr 8) and 0xFF
            val b0 = c and 0xFF

            rgbToLab(r0, g0, b0, lab)
            val mL = ((lab[0] - srcStats.meanL) * gainL + refStats.meanL).coerceIn(0f, 100f)
            val mA = ((lab[1] - srcStats.meanA) * gainA + refStats.meanA).coerceIn(-96f, 96f)
            val mB = ((lab[2] - srcStats.meanB) * gainB + refStats.meanB).coerceIn(-96f, 96f)

            val localStrength = if (protectSkin) {
                val skinW = SkinToneProtector.skinMaskWeight(r0, g0, b0)
                s * (1f - skinW * skinProtectionStrength.coerceIn(0f, 1f))
            } else s

            labToRgb(
                lab[0] + (mL - lab[0]) * localStrength,
                lab[1] + (mA - lab[1]) * localStrength,
                lab[2] + (mB - lab[2]) * localStrength,
                rgb
            )
            out[i] = Color.argb(a, rgb[0], rgb[1], rgb[2])
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            it.setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Bakes the computed Lab color transfer into a reusable 33-point `.cube` 3D LUT.
     */
    fun bakeToCubeLut(
        source: Bitmap,
        reference: Bitmap,
        strength: Float,
        title: String,
        gridSize: Int = 33
    ): CubeLut {
        val srcStats = computeLabStats(source)
        val refStats = computeLabStats(reference)
        val gainL = (refStats.stdL / srcStats.stdL).coerceIn(0.65f, 1.45f)
        val gainA = (refStats.stdA / srcStats.stdA).coerceIn(0.55f, 1.65f)
        val gainB = (refStats.stdB / srcStats.stdB).coerceIn(0.55f, 1.65f)
        val s = strength.coerceIn(0f, 1f)

        val n = gridSize.coerceIn(17, 33)
        val table = FloatArray(n * n * n * 3)
        val lab = FloatArray(3)
        val rgb = IntArray(3)
        var idx = 0

        for (bi in 0 until n) {
            val bVal = bi * 255 / (n - 1)
            for (gi in 0 until n) {
                val gVal = gi * 255 / (n - 1)
                for (ri in 0 until n) {
                    val rVal = ri * 255 / (n - 1)
                    rgbToLab(rVal, gVal, bVal, lab)
                    val mL = ((lab[0] - srcStats.meanL) * gainL + refStats.meanL).coerceIn(0f, 100f)
                    val mA = ((lab[1] - srcStats.meanA) * gainA + refStats.meanA).coerceIn(-96f, 96f)
                    val mB = ((lab[2] - srcStats.meanB) * gainB + refStats.meanB).coerceIn(-96f, 96f)
                    labToRgb(
                        lab[0] + (mL - lab[0]) * s,
                        lab[1] + (mA - lab[1]) * s,
                        lab[2] + (mB - lab[2]) * s,
                        rgb
                    )
                    table[idx++] = rgb[0] / 255f
                    table[idx++] = rgb[1] / 255f
                    table[idx++] = rgb[2] / 255f
                }
            }
        }
        return CubeLut(title = title, size = n, data = table)
    }

    private fun rgbToLab(r: Int, g: Int, b: Int, out: FloatArray) {
        val lr = srgbToLinear(r / 255f)
        val lg = srgbToLinear(g / 255f)
        val lb = srgbToLinear(b / 255f)

        // D65 sRGB -> XYZ
        val x = (lr * 0.4124564f + lg * 0.3575761f + lb * 0.1804375f) / 0.95047f
        val y = (lr * 0.2126729f + lg * 0.7151522f + lb * 0.0721750f) / 1.00000f
        val z = (lr * 0.0193339f + lg * 0.1191920f + lb * 0.9503041f) / 1.08883f

        val fx = xyzToLabF(x)
        val fy = xyzToLabF(y)
        val fz = xyzToLabF(z)

        out[0] = 116f * fy - 16f
        out[1] = 500f * (fx - fy)
        out[2] = 200f * (fy - fz)
    }

    private fun labToRgb(l: Float, a: Float, b: Float, out: IntArray) {
        val fy = (l + 16f) / 116f
        val fx = a / 500f + fy
        val fz = fy - b / 200f

        val x = 0.95047f * labFToXyz(fx)
        val y = 1.00000f * labFToXyz(fy)
        val z = 1.08883f * labFToXyz(fz)

        val lr = x * 3.2404542f + y * -1.5371385f + z * -0.4985314f
        val lg = x * -0.9692660f + y * 1.8760108f + z * 0.0415560f
        val lb = x * 0.0556434f + y * -0.2040259f + z * 1.0572252f

        out[0] = (linearToSrgb(lr.coerceIn(0f, 1f)) * 255f).toInt().coerceIn(0, 255)
        out[1] = (linearToSrgb(lg.coerceIn(0f, 1f)) * 255f).toInt().coerceIn(0, 255)
        out[2] = (linearToSrgb(lb.coerceIn(0f, 1f)) * 255f).toInt().coerceIn(0, 255)
    }

    private fun srgbToLinear(v: Float): Float =
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    private fun linearToSrgb(v: Float): Float =
        if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f

    private fun xyzToLabF(t: Float): Float =
        if (t > 0.008856f) t.pow(1f / 3f) else (7.787f * t) + (16f / 116f)

    private fun labFToXyz(f: Float): Float {
        val f3 = f * f * f
        return if (f3 > 0.008856f) f3 else (f - 16f / 116f) / 7.787f
    }
}
