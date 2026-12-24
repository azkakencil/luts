package com.example.domain.lut

enum class RemixMode(val labelId: String, val labelEn: String) {
    BLEND("Campur", "Blend"),
    STACK("Bertumpuk", "Stack");

    fun label(isIndonesian: Boolean): String = if (isIndonesian) labelId else labelEn
}

data class RemixLayer(
    val lut: CubeLut,
    val weight: Float // 0f..1f
)

/**
 * Section 3.7 — Preset Remix Engine.
 * Combines 2–3 3D LUTs in either weighted BLEND (parallel mix) or sequential STACK (cascaded)
 * mode and exports a crisp 33-point `.cube` lookup table.
 */
object LutRemixer {

    fun remix(
        layers: List<RemixLayer>,
        mode: RemixMode,
        title: String,
        outputGridSize: Int = 33
    ): CubeLut {
        val valid = layers.filter { it.weight > 0.001f }
        if (valid.isEmpty()) {
            return CubeLut.identity(outputGridSize, title)
        }

        val n = outputGridSize.coerceIn(17, 33)
        val table = FloatArray(n * n * n * 3)
        val totalWeight = valid.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(0.001f)
        val sample = FloatArray(3)
        var idx = 0

        for (bi in 0 until n) {
            val b = bi.toFloat() / (n - 1)
            for (gi in 0 until n) {
                val g = gi.toFloat() / (n - 1)
                for (ri in 0 until n) {
                    val r = ri.toFloat() / (n - 1)

                    var outR = r
                    var outG = g
                    var outB = b

                    if (mode == RemixMode.BLEND) {
                        var accR = 0f
                        var accG = 0f
                        var accB = 0f
                        for (layer in valid) {
                            layer.lut.sampleTrilinear(r, g, b, sample)
                            val wNorm = layer.weight / totalWeight
                            accR += sample[0] * wNorm
                            accG += sample[1] * wNorm
                            accB += sample[2] * wNorm
                        }
                        outR = accR
                        outG = accG
                        outB = accB
                    } else {
                        // Sequential STACK: apply each LUT in user-specified order at its weight
                        for (layer in valid) {
                            layer.lut.sampleTrilinear(outR, outG, outB, sample)
                            val w = layer.weight.coerceIn(0f, 1f)
                            outR += (sample[0] - outR) * w
                            outG += (sample[1] - outG) * w
                            outB += (sample[2] - outB) * w
                        }
                    }

                    table[idx++] = outR.coerceIn(0f, 1f)
                    table[idx++] = outG.coerceIn(0f, 1f)
                    table[idx++] = outB.coerceIn(0f, 1f)
                }
            }
        }
        return CubeLut(title = title, size = n, data = table)
    }

    /**
     * Convenience helper for trilinear sampling on any CubeLut grid size (2..129).
     */
    private fun CubeLut.sampleTrilinear(r: Float, g: Float, b: Float, out: FloatArray) {
        val maxIdx = (size - 1).toFloat()
        val rf = r.coerceIn(0f, 1f) * maxIdx
        val gf = g.coerceIn(0f, 1f) * maxIdx
        val bf = b.coerceIn(0f, 1f) * maxIdx

        val r0 = rf.toInt().coerceAtMost(size - 1)
        val g0 = gf.toInt().coerceAtMost(size - 1)
        val b0 = bf.toInt().coerceAtMost(size - 1)
        val r1 = (r0 + 1).coerceAtMost(size - 1)
        val g1 = (g0 + 1).coerceAtMost(size - 1)
        val b1 = (b0 + 1).coerceAtMost(size - 1)

        val fr = rf - r0
        val fg = gf - g0
        val fb = bf - b0

        fun fetch(ri: Int, gi: Int, bi: Int, ch: Int): Float =
            data[((bi * size + gi) * size + ri) * 3 + ch]

        for (ch in 0..2) {
            val c000 = fetch(r0, g0, b0, ch)
            val c100 = fetch(r1, g0, b0, ch)
            val c010 = fetch(r0, g1, b0, ch)
            val c110 = fetch(r1, g1, b0, ch)
            val c001 = fetch(r0, g0, b1, ch)
            val c101 = fetch(r1, g0, b1, ch)
            val c011 = fetch(r0, g1, b1, ch)
            val c111 = fetch(r1, g1, b1, ch)

            val c00 = c000 + (c100 - c000) * fr
            val c10 = c010 + (c110 - c010) * fr
            val c01 = c001 + (c101 - c001) * fr
            val c11 = c011 + (c111 - c011) * fr

            val c0 = c00 + (c10 - c00) * fg
            val c1 = c01 + (c11 - c01) * fg

            out[ch] = c0 + (c1 - c0) * fb
        }
    }
}
