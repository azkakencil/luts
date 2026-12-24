package com.example.data.lut

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.domain.lut.CubeLut
import com.example.domain.lut.LutParseResult
import java.io.InputStream
import kotlin.math.roundToInt

/**
 * Encodes and decodes square HALD CLUT .png images (level 8 => 512x512 => 64^3 resampled to 33^3,
 * or 64x64 => 16^3, or standard 289x...; supports common level-4/5/6/8 square HALD grids).
 */
object HaldLutCodec {

    fun parseFromStream(inputStream: InputStream, fallbackTitle: String = "HALD LUT"): LutParseResult {
        val bitmap = BitmapFactory.decodeStream(inputStream)
            ?: return LutParseResult.Error("Gagal membuka gambar HALD .png.")
        return try {
            parseFromBitmap(bitmap, fallbackTitle)
        } finally {
            bitmap.recycle()
        }
    }

    fun parseFromBitmap(bitmap: Bitmap, fallbackTitle: String = "HALD LUT"): LutParseResult {
        val w = bitmap.width
        val h = bitmap.height
        if (w != h || w < 64) {
            return LutParseResult.Error("Gambar HALD harus berbentuk persegi (mis. 512×512 atau 144×144), ditemukan ${w}×${h}.")
        }

        // Determine HALD level where side = level^(3/2) => totalPixels = level^3 => cubeSide = cbrt(w*h)
        val totalPixels = w.toLong() * h.toLong()
        val rawCubeSide = Math.cbrt(totalPixels.toDouble()).roundToInt()
        if (rawCubeSide * rawCubeSide * rawCubeSide != totalPixels.toInt() || rawCubeSide < 8) {
            return LutParseResult.Error("Dimensi HALD ${w}×${h} tidak sesuai struktur kubus warna 3D.")
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val targetSize = when {
            rawCubeSide >= 48 -> 33
            rawCubeSide >= 24 -> 33
            else -> 17
        }
        val out = FloatArray(targetSize * targetSize * targetSize * 3)
        val denomTarget = (targetSize - 1).toFloat()
        val maxSrc = rawCubeSide - 1
        var p = 0
        for (bi in 0 until targetSize) {
            val sb = ((bi / denomTarget) * maxSrc).roundToInt().coerceIn(0, maxSrc)
            for (gi in 0 until targetSize) {
                val sg = ((gi / denomTarget) * maxSrc).roundToInt().coerceIn(0, maxSrc)
                for (ri in 0 until targetSize) {
                    val sr = ((ri / denomTarget) * maxSrc).roundToInt().coerceIn(0, maxSrc)
                    val flatIdx = sb * rawCubeSide * rawCubeSide + sg * rawCubeSide + sr
                    val px = pixels[flatIdx.coerceIn(0, pixels.lastIndex)]
                    out[p++] = Color.red(px) / 255f
                    out[p++] = Color.green(px) / 255f
                    out[p++] = Color.blue(px) / 255f
                }
            }
        }
        return LutParseResult.Success(CubeLut(targetSize, out, fallbackTitle))
    }

    /**
     * Generates a 512x512 HALD-8 PNG bitmap from any CubeLut for apps supporting HALD images.
     */
    fun encodeToHaldBitmap(lut: CubeLut): Bitmap {
        val level = 8
        val cubeSide = level * level // 64
        val width = 512
        val bitmap = Bitmap.createBitmap(width, width, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * width)
        val denom = (cubeSide - 1).toFloat()
        val outRgb = FloatArray(3)
        var idx = 0
        for (b in 0 until cubeSide) {
            val bf = b / denom
            for (g in 0 until cubeSide) {
                val gf = g / denom
                for (r in 0 until cubeSide) {
                    val rf = r / denom
                    lut.sampleTetrahedral(rf, gf, bf, outRgb)
                    val ri = (outRgb[0] * 255f).roundToInt().coerceIn(0, 255)
                    val gi = (outRgb[1] * 255f).roundToInt().coerceIn(0, 255)
                    val bi = (outRgb[2] * 255f).roundToInt().coerceIn(0, 255)
                    pixels[idx++] = Color.rgb(ri, gi, bi)
                }
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, width)
        return bitmap
    }
}
