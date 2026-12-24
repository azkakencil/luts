package com.example.domain.editor

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Section 3.4 — Skin Tone Protection Engine.
 *
 * Uses an inclusive, perceptually grounded YCbCr + HSV hue-band soft mask
 * designed to cover diverse human skin tones (fair, olive, tan, brown, deep)
 * WITHOUT brightening, whitening, or homogenizing skin tones.
 *
 * It strictly blends back toward the *original ungraded* pixel color only inside
 * the feathered mask region according to [strength] (0..1).
 */
object SkinToneProtector {

    /**
     * Returns a soft skin probability in [0f, 1f] for an sRGB pixel (0..255).
     */
    fun skinMaskWeight(r: Int, g: Int, b: Int): Float {
        // YCbCr (BT.601) — robust across broad luminance/melanin levels
        val y = 0.299f * r + 0.587f * g + 0.114f * b
        val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b

        // Inclusive luminance floor (avoid pure black noise) and ceiling (avoid blown white sky)
        if (y < 24f || y > 246f) return 0f

        // Smooth tent around typical skin chrominance band (Cb 76..128, Cr 130..176)
        val cbWeight = featheredRange(cb, minVal = 74f, innerMin = 84f, innerMax = 120f, maxVal = 130f)
        val crWeight = featheredRange(cr, minVal = 129f, innerMin = 138f, innerMax = 166f, maxVal = 178f)
        val yWeight = featheredRange(y, minVal = 24f, innerMin = 44f, innerMax = 228f, maxVal = 246f)
        val ycbcrScore = cbWeight * crWeight * yWeight
        if (ycbcrScore <= 0.001f) return 0f

        // Secondary hue gate in HSV (approx 0°..50° / 345°..360°) to reject yellow foliage/red signage edges
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        if (delta < 0.03f) return 0f
        val sat = delta / maxC
        // Exclude ultra-neon red/orange graphics while keeping subtle & rich natural skin tones
        val satWeight = featheredRange(sat, minVal = 0.05f, innerMin = 0.11f, innerMax = 0.68f, maxVal = 0.85f)

        val hueDeg = when {
            maxC == rf -> ((gf - bf) / delta).let { h -> ((h * 60f) + 360f) % 360f }
            maxC == gf -> (((bf - rf) / delta) + 2f) * 60f
            else -> (((rf - gf) / delta) + 4f) * 60f
        }
        val wrappedHue = if (hueDeg > 180f) hueDeg - 360f else hueDeg // -180..+180
        val hueWeight = featheredRange(wrappedHue, minVal = -18f, innerMin = 0f, innerMax = 44f, maxVal = 58f)

        return (ycbcrScore * satWeight * hueWeight).coerceIn(0f, 1f)
    }

    /**
     * Blends [original] back into [graded] inside detected skin areas scaled by [strength] (0..1).
     * When [showMask] is true, overlays a soft translucent highlight so the user can verify the mask.
     */
    fun applyProtection(
        original: Bitmap,
        graded: Bitmap,
        strength: Float,
        showMask: Boolean
    ): Bitmap {
        val w = min(original.width, graded.width)
        val h = min(original.height, graded.height)
        val s = strength.coerceIn(0f, 1f)
        if (w <= 0 || h <= 0) return graded
        if (s <= 0.001f && !showMask) return graded

        val count = w * h
        val origPx = IntArray(count)
        val gradPx = IntArray(count)
        original.getPixels(origPx, 0, w, 0, 0, w, h)
        graded.getPixels(gradPx, 0, w, 0, 0, w, h)

        val outPx = IntArray(count)
        for (i in 0 until count) {
            val op = origPx[i]
            val gp = gradPx[i]
            val or = (op ushr 16) and 0xFF
            val og = (op ushr 8) and 0xFF
            val ob = op and 0xFF
            val gr = (gp ushr 16) and 0xFF
            val gg = (gp ushr 8) and 0xFF
            val gb = gp and 0xFF
            val a = (gp ushr 24) and 0xFF

            val mask = skinMaskWeight(or, og, ob)
            val blend = mask * s

            var rr = (gr + (or - gr) * blend)
            var rg = (gg + (og - gg) * blend)
            var rb = (gb + (ob - gb) * blend)

            if (showMask && mask > 0.05f) {
                // Soft translucent coral-rose mask visualization overlay
                val overlay = mask * 0.58f
                rr = rr * (1f - overlay) + 255f * overlay
                rg = rg * (1f - overlay) + 74f * overlay
                rb = rb * (1f - overlay) + 128f * overlay
            }

            outPx[i] = Color.argb(
                a,
                rr.toInt().coerceIn(0, 255),
                rg.toInt().coerceIn(0, 255),
                rb.toInt().coerceIn(0, 255)
            )
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Measures average skin chrominance delta between [before] and [after] for Smart LUT Analyzer.
     * Returns Pair(skinPixelRatio, averageSkinShiftNormalized).
     */
    fun measureSkinShift(before: Bitmap, after: Bitmap): Pair<Float, Float> {
        val w = min(before.width, after.width)
        val h = min(before.height, after.height)
        if (w <= 0 || h <= 0) return 0f to 0f
        val step = max(1, (w * h) / 20_000)
        val bp = IntArray(w * h)
        val ap = IntArray(w * h)
        before.getPixels(bp, 0, w, 0, 0, w, h)
        after.getPixels(ap, 0, w, 0, 0, w, h)

        var skinCount = 0
        var totalSamples = 0
        var diffSum = 0f

        var i = 0
        while (i < bp.size) {
            totalSamples++
            val p0 = bp[i]
            val r0 = (p0 ushr 16) and 0xFF
            val g0 = (p0 ushr 8) and 0xFF
            val b0 = p0 and 0xFF
            val weight = skinMaskWeight(r0, g0, b0)
            if (weight > 0.35f) {
                val p1 = ap[i]
                val r1 = (p1 ushr 16) and 0xFF
                val g1 = (p1 ushr 8) and 0xFF
                val b1 = p1 and 0xFF
                val dr = abs(r1 - r0) / 255f
                val dg = abs(g1 - g0) / 255f
                val db = abs(b1 - b0) / 255f
                diffSum += (dr + dg + db) / 3f
                skinCount++
            }
            i += step
        }

        val ratio = if (totalSamples == 0) 0f else skinCount.toFloat() / totalSamples
        val avgShift = if (skinCount == 0) 0f else diffSum / skinCount
        return ratio to avgShift
    }

    private fun featheredRange(
        v: Float,
        minVal: Float,
        innerMin: Float,
        innerMax: Float,
        maxVal: Float
    ): Float = when {
        v <= minVal || v >= maxVal -> 0f
        v in innerMin..innerMax -> 1f
        v < innerMin -> ((v - minVal) / (innerMin - minVal)).coerceIn(0f, 1f)
        else -> ((maxVal - v) / (maxVal - innerMax)).coerceIn(0f, 1f)
    }
}
