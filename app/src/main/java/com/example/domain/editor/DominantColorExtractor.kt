package com.example.domain.editor

import android.graphics.Bitmap
import kotlin.math.max

/**
 * Section 3.6 — Extracts 5 well-separated dominant hex color swatches from a reference image
 * using fast 4-bit-per-channel color quantization with minimum perceptual distance filtering.
 */
object DominantColorExtractor {

    fun extractFiveHexColors(bitmap: Bitmap): List<String> {
        val w = bitmap.width
        val h = bitmap.height
        val count = w * h
        if (count == 0) return listOf("#263238", "#455A64", "#607D8B", "#90A4AE", "#CFD8DC")

        val px = IntArray(count)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val step = max(1, count / 10_000)

        // 12-bit quantized buckets (4-4-4 RGB)
        val buckets = HashMap<Int, LongArray>(256)
        var i = 0
        while (i < count) {
            val c = px[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val key = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)
            val acc = buckets.getOrPut(key) { LongArray(4) }
            acc[0] += r.toLong()
            acc[1] += g.toLong()
            acc[2] += b.toLong()
            acc[3] += 1L
            i += step
        }

        val sorted = buckets.values
            .sortedByDescending { it[3] }
            .map { acc ->
                val cnt = acc[3].coerceAtLeast(1L)
                Triple((acc[0] / cnt).toInt(), (acc[1] / cnt).toInt(), (acc[2] / cnt).toInt())
            }

        val chosen = mutableListOf<Triple<Int, Int, Int>>()
        val minDistSq = 48 * 48

        for (rgb in sorted) {
            if (chosen.size >= 5) break
            val farEnough = chosen.all { prev ->
                val dr = rgb.first - prev.first
                val dg = rgb.second - prev.second
                val db = rgb.third - prev.third
                (dr * dr + dg * dg + db * db) >= minDistSq
            }
            if (farEnough) chosen.add(rgb)
        }

        // Fill remaining slots if image is nearly monochromatic
        for (rgb in sorted) {
            if (chosen.size >= 5) break
            if (rgb !in chosen) chosen.add(rgb)
        }

        return chosen.take(5).map { (r, g, b) -> String.format("#%02X%02X%02X", r, g, b) }
    }
}
