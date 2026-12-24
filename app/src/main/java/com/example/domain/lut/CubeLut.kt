package com.example.domain.lut

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Immutable 3D LUT container storing RGB triplets in standard Adobe .cube order:
 * red varies fastest, then green, then blue.
 */
class CubeLut(
    val size: Int,
    val data: FloatArray,
    val title: String = "LutStudio",
    val domainMin: FloatArray = floatArrayOf(0f, 0f, 0f),
    val domainMax: FloatArray = floatArrayOf(1f, 1f, 1f)
) {
    init {
        require(size in MIN_GRID_SIZE..MAX_GRID_SIZE) {
            "Ukuran LUT tidak didukung: $size. Gunakan ukuran $MIN_GRID_SIZE sampai $MAX_GRID_SIZE."
        }
        require(data.size == size * size * size * 3) {
            "Jumlah data LUT tidak sesuai: diharapkan ${size * size * size * 3}, ditemukan ${data.size}."
        }
    }

    private fun safeNorm(value: Float, min: Float, max: Float): Float {
        val span = max - min
        if (span <= 1e-6f) return value.coerceIn(0f, 1f)
        return ((value - min) / span).coerceIn(0f, 1f)
    }

    /**
     * Standard trilinear interpolation in 3D RGB cube space.
     */
    fun sampleTrilinear(rIn: Float, gIn: Float, bIn: Float, outRgb: FloatArray) {
        val maxIdx = (size - 1).toFloat()
        val rx = safeNorm(rIn, domainMin[0], domainMax[0]) * maxIdx
        val gx = safeNorm(gIn, domainMin[1], domainMax[1]) * maxIdx
        val bx = safeNorm(bIn, domainMin[2], domainMax[2]) * maxIdx

        val r0 = floor(rx).toInt().coerceIn(0, size - 1)
        val g0 = floor(gx).toInt().coerceIn(0, size - 1)
        val b0 = floor(bx).toInt().coerceIn(0, size - 1)
        val r1 = (r0 + 1).coerceAtMost(size - 1)
        val g1 = (g0 + 1).coerceAtMost(size - 1)
        val b1 = (b0 + 1).coerceAtMost(size - 1)

        val fr = rx - r0
        val fg = gx - g0
        val fb = bx - b0

        val s = size
        val s2 = size * size

        fun idx(r: Int, g: Int, b: Int) = (b * s2 + g * s + r) * 3

        val i000 = idx(r0, g0, b0)
        val i100 = idx(r1, g0, b0)
        val i010 = idx(r0, g1, b0)
        val i110 = idx(r1, g1, b0)
        val i001 = idx(r0, g0, b1)
        val i101 = idx(r1, g0, b1)
        val i011 = idx(r0, g1, b1)
        val i111 = idx(r1, g1, b1)

        for (c in 0..2) {
            val c00 = data[i000 + c] + (data[i100 + c] - data[i000 + c]) * fr
            val c10 = data[i010 + c] + (data[i110 + c] - data[i010 + c]) * fr
            val c01 = data[i001 + c] + (data[i101 + c] - data[i001 + c]) * fr
            val c11 = data[i011 + c] + (data[i111 + c] - data[i011 + c]) * fr
            val c0 = c00 + (c10 - c00) * fg
            val c1 = c01 + (c11 - c01) * fg
            outRgb[c] = (c0 + (c1 - c0) * fb).coerceIn(0f, 1f)
        }
    }

    /**
     * Higher-precision tetrahedral interpolation preserving neutral grey diagonal accuracy.
     */
    fun sampleTetrahedral(rIn: Float, gIn: Float, bIn: Float, outRgb: FloatArray) {
        val maxIdx = (size - 1).toFloat()
        val rx = safeNorm(rIn, domainMin[0], domainMax[0]) * maxIdx
        val gx = safeNorm(gIn, domainMin[1], domainMax[1]) * maxIdx
        val bx = safeNorm(bIn, domainMin[2], domainMax[2]) * maxIdx

        val r0 = floor(rx).toInt().coerceIn(0, size - 1)
        val g0 = floor(gx).toInt().coerceIn(0, size - 1)
        val b0 = floor(bx).toInt().coerceIn(0, size - 1)
        val r1 = (r0 + 1).coerceAtMost(size - 1)
        val g1 = (g0 + 1).coerceAtMost(size - 1)
        val b1 = (b0 + 1).coerceAtMost(size - 1)

        val fr = rx - r0
        val fg = gx - g0
        val fb = bx - b0

        val s = size
        val s2 = size * size
        fun idx(r: Int, g: Int, b: Int) = (b * s2 + g * s + r) * 3

        val i000 = idx(r0, g0, b0)
        val i111 = idx(r1, g1, b1)

        for (c in 0..2) {
            val c000 = data[i000 + c]
            val c111 = data[i111 + c]
            val value = if (fr > fg) {
                if (fg > fb) {
                    val c100 = data[idx(r1, g0, b0) + c]
                    val c110 = data[idx(r1, g1, b0) + c]
                    c000 + fr * (c100 - c000) + fg * (c110 - c100) + fb * (c111 - c110)
                } else if (fr > fb) {
                    val c100 = data[idx(r1, g0, b0) + c]
                    val c101 = data[idx(r1, g0, b1) + c]
                    c000 + fr * (c100 - c000) + fb * (c101 - c100) + fg * (c111 - c101)
                } else {
                    val c001 = data[idx(r0, g0, b1) + c]
                    val c101 = data[idx(r1, g0, b1) + c]
                    c000 + fb * (c001 - c000) + fr * (c101 - c001) + fg * (c111 - c101)
                }
            } else {
                if (fb > fg) {
                    val c001 = data[idx(r0, g0, b1) + c]
                    val c011 = data[idx(r0, g1, b1) + c]
                    c000 + fb * (c001 - c000) + fg * (c011 - c001) + fr * (c111 - c011)
                } else if (fb > fr) {
                    val c010 = data[idx(r0, g1, b0) + c]
                    val c011 = data[idx(r0, g1, b1) + c]
                    c000 + fg * (c010 - c000) + fb * (c011 - c010) + fr * (c111 - c011)
                } else {
                    val c010 = data[idx(r0, g1, b0) + c]
                    val c110 = data[idx(r1, g1, b0) + c]
                    c000 + fg * (c010 - c000) + fr * (c110 - c010) + fb * (c111 - c110)
                }
            }
            outRgb[c] = value.coerceIn(0f, 1f)
        }
    }

    /**
     * Bakes a 0..1 blend intensity directly into a new CubeLut for SmoothCam export.
     */
    fun bakeIntensity(intensity: Float): CubeLut {
        val t = intensity.coerceIn(0f, 1f)
        if (t >= 0.999f) return this
        val out = FloatArray(data.size)
        val denom = (size - 1).toFloat()
        var p = 0
        for (b in 0 until size) {
            val bf = b / denom
            for (g in 0 until size) {
                val gf = g / denom
                for (r in 0 until size) {
                    val rf = r / denom
                    out[p] = (rf + (data[p] - rf) * t).coerceIn(0f, 1f)
                    out[p + 1] = (gf + (data[p + 1] - gf) * t).coerceIn(0f, 1f)
                    out[p + 2] = (bf + (data[p + 2] - bf) * t).coerceIn(0f, 1f)
                    p += 3
                }
            }
        }
        return CubeLut(size, out, title, domainMin.copyOf(), domainMax.copyOf())
    }

    /**
     * Packs RGB data into RGBA byte buffer suitable for GL_TEXTURE_3D / GL_TEXTURE_2D upload.
     */
    fun toRgbaByteBuffer(): ByteBuffer {
        val count = size * size * size
        val buffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        var p = 0
        for (i in 0 until count) {
            buffer.put((data[p].coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            buffer.put((data[p + 1].coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            buffer.put((data[p + 2].coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            buffer.put(255.toByte())
            p += 3
        }
        buffer.position(0)
        return buffer
    }

    /**
     * Serializes LUT to standard Adobe .cube text format.
     */
    fun toCubeString(exportTitle: String = title): String {
        val sb = StringBuilder(size * size * size * 30 + 160)
        sb.appendLine("# Generated by LutStudio")
        sb.appendLine("TITLE \"${exportTitle.replace("\"", "'")}\"")
        sb.appendLine("LUT_3D_SIZE $size")
        sb.appendLine(
            String.format(
                Locale.US,
                "DOMAIN_MIN %.6f %.6f %.6f",
                domainMin[0], domainMin[1], domainMin[2]
            )
        )
        sb.appendLine(
            String.format(
                Locale.US,
                "DOMAIN_MAX %.6f %.6f %.6f",
                domainMax[0], domainMax[1], domainMax[2]
            )
        )
        var p = 0
        val count = size * size * size
        for (i in 0 until count) {
            sb.append(
                String.format(
                    Locale.US,
                    "%.6f %.6f %.6f\n",
                    data[p].coerceIn(0f, 1f),
                    data[p + 1].coerceIn(0f, 1f),
                    data[p + 2].coerceIn(0f, 1f)
                )
            )
            p += 3
        }
        return sb.toString()
    }

    /**
     * Resamples this 3D LUT to another supported cube size (e.g., 33/65 -> 17) using
     * tetrahedral interpolation for compact cloud cross-device distribution.
     */
    fun resampleTo(targetSize: Int): CubeLut {
        require(targetSize in MIN_GRID_SIZE..MAX_GRID_SIZE) { "Ukuran LUT tidak didukung: $targetSize." }
        if (targetSize == size) return this
        val out = FloatArray(targetSize * targetSize * targetSize * 3)
        val denom = (targetSize - 1).toFloat()
        val rgb = FloatArray(3)
        var p = 0
        for (b in 0 until targetSize) {
            val bf = b / denom
            for (g in 0 until targetSize) {
                val gf = g / denom
                for (r in 0 until targetSize) {
                    val rf = r / denom
                    sampleTetrahedral(rf, gf, bf, rgb)
                    out[p++] = rgb[0]
                    out[p++] = rgb[1]
                    out[p++] = rgb[2]
                }
            }
        }
        return CubeLut(targetSize, out, title, domainMin.copyOf(), domainMax.copyOf())
    }

    /**
     * Compact 4-decimal .cube string (~105 KB for 17^3) optimized for inline Firestore sync.
     */
    fun toCompactCubeString(exportTitle: String = title): String {
        val sb = StringBuilder(size * size * size * 22 + 120)
        sb.appendLine("TITLE \"${exportTitle.replace("\"", "'")}\"")
        sb.appendLine("LUT_3D_SIZE $size")
        var p = 0
        val count = size * size * size
        for (i in 0 until count) {
            sb.append(
                String.format(
                    Locale.US,
                    "%.4f %.4f %.4f\n",
                    data[p].coerceIn(0f, 1f),
                    data[p + 1].coerceIn(0f, 1f),
                    data[p + 2].coerceIn(0f, 1f)
                )
            )
            p += 3
        }
        return sb.toString()
    }

    companion object {
        const val MIN_GRID_SIZE = 2
        const val MAX_GRID_SIZE = 129
        val SUPPORTED_SIZES = setOf(17, 33, 65)

        fun identity(size: Int = 17, title: String = "Identity"): CubeLut {
            require(size in MIN_GRID_SIZE..MAX_GRID_SIZE)
            val data = FloatArray(size * size * size * 3)
            val denom = (size - 1).toFloat()
            var p = 0
            for (b in 0 until size) {
                val bf = b / denom
                for (g in 0 until size) {
                    val gf = g / denom
                    for (r in 0 until size) {
                        data[p++] = r / denom
                        data[p++] = gf
                        data[p++] = bf
                    }
                }
            }
            return CubeLut(size, data, title)
        }
    }
}
