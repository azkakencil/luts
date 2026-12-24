package com.example.domain.lut

import java.io.BufferedReader
import java.io.StringReader
import kotlin.math.cbrt
import kotlin.math.floor
import kotlin.math.roundToInt

sealed class LutParseResult {
    data class Success(val lut: CubeLut) : LutParseResult()
    data class Error(val message: String) : LutParseResult()
}

/**
 * Universal Adobe .cube LUT parser supporting:
 * - ANY valid 3D grid size (`LUT_3D_SIZE` from 2..129, e.g., 8, 9, 11, 16, 17, 24, 25, 32, 33, 48, 64, 65, etc.)
 * - 1D `.cube` LUTs (`LUT_1D_SIZE`), automatically baked into a 17³ 3D CubeLut
 * - Missing `LUT_3D_SIZE` header (auto-infers exact cube size N when row count == N³)
 * - UTF-8 BOM, Windows CRLF/CR endings, inline `#` comments, tabs/commas/semicolons/spaces
 * - `DOMAIN_MIN`, `DOMAIN_MAX`, `LUT_3D_INPUT_RANGE`, `LUT_1D_INPUT_RANGE`, and common vendor metadata headers
 */
object CubeParser {
    private const val MAX_FILE_CHARS = 48_000_000
    private const val MAX_1D_SIZE = 65_536
    private val TOKEN_SPLIT = Regex("[\\s,;]+")

    private val IGNORED_HEADERS = listOf(
        "FORMAT", "COLORS", "CREATOR", "DESCRIPTION", "DATE", "AUTHOR",
        "SOURCE", "COMMENT", "COPYRIGHT", "LICENSE", "GAMMA", "COLORSPACE",
        "OUTPUT_COLORSPACE", "INPUT_COLORSPACE", "NOTES", "VERSION", "NAME"
    )

    fun parse(content: String, fallbackTitle: String = "Imported LUT"): LutParseResult {
        val cleaned = content.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return LutParseResult.Error("File .cube kosong.")
        }
        if (cleaned.length > MAX_FILE_CHARS) {
            return LutParseResult.Error("Ukuran file .cube melebihi batas aman (maksimal 48 MB).")
        }

        var title = fallbackTitle
        var size3d = -1
        var size1d = -1
        val domainMin = floatArrayOf(0f, 0f, 0f)
        val domainMax = floatArrayOf(1f, 1f, 1f)
        var data3d: FloatArray? = null
        var data1d: FloatArray? = null
        var rawTriplets: ArrayList<Float>? = null
        var dataIndex = 0
        var dataRowCount = 0
        var lineNumber = 0

        try {
            val reader = BufferedReader(StringReader(cleaned))
            while (true) {
                val rawLine = reader.readLine() ?: break
                lineNumber++
                // Strip inline '#' comments
                val withoutComment = rawLine.substringBefore('#').trim()
                if (withoutComment.isEmpty()) continue

                val upper = withoutComment.uppercase()
                val firstToken = upper.substringBefore(' ').substringBefore('\t').substringBefore(':')
                when {
                    firstToken == "TITLE" -> {
                        val rawTitle = withoutComment.substring(5).trim().trim('"', '\'')
                        if (rawTitle.isNotBlank()) title = rawTitle.take(80)
                    }
                    firstToken == "LUT_3D_SIZE" -> {
                        val tokens = withoutComment.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
                        val parsedSize = tokens.getOrNull(1)?.toIntOrNull()
                            ?: return LutParseResult.Error("Baris $lineNumber: LUT_3D_SIZE tidak valid.")
                        if (parsedSize !in CubeLut.MIN_GRID_SIZE..CubeLut.MAX_GRID_SIZE) {
                            return LutParseResult.Error(
                                "Ukuran grid $parsedSize tidak valid (rentang didukung: ${CubeLut.MIN_GRID_SIZE}–${CubeLut.MAX_GRID_SIZE})."
                            )
                        }
                        size3d = parsedSize
                        size1d = -1
                        data1d = null
                        data3d = FloatArray(size3d * size3d * size3d * 3)
                        dataIndex = 0
                        dataRowCount = 0
                    }
                    firstToken == "LUT_1D_SIZE" -> {
                        val tokens = withoutComment.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
                        val parsedSize = tokens.getOrNull(1)?.toIntOrNull()
                            ?: return LutParseResult.Error("Baris $lineNumber: LUT_1D_SIZE tidak valid.")
                        if (parsedSize !in 2..MAX_1D_SIZE) {
                            return LutParseResult.Error("Ukuran LUT 1D ($parsedSize) tidak valid.")
                        }
                        size1d = parsedSize
                        size3d = -1
                        data3d = null
                        data1d = FloatArray(size1d * 3)
                        dataIndex = 0
                        dataRowCount = 0
                    }
                    firstToken == "DOMAIN_MIN" -> {
                        val tokens = withoutComment.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
                        if (tokens.size < 4) {
                            return LutParseResult.Error("Baris $lineNumber: DOMAIN_MIN harus memiliki 3 angka.")
                        }
                        for (i in 0..2) {
                            domainMin[i] = tokens[i + 1].toFloatOrNull()
                                ?: return LutParseResult.Error("Baris $lineNumber: nilai DOMAIN_MIN bukan angka.")
                        }
                    }
                    firstToken == "DOMAIN_MAX" -> {
                        val tokens = withoutComment.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
                        if (tokens.size < 4) {
                            return LutParseResult.Error("Baris $lineNumber: DOMAIN_MAX harus memiliki 3 angka.")
                        }
                        for (i in 0..2) {
                            domainMax[i] = tokens[i + 1].toFloatOrNull()
                                ?: return LutParseResult.Error("Baris $lineNumber: nilai DOMAIN_MAX bukan angka.")
                        }
                    }
                    firstToken == "LUT_3D_INPUT_RANGE" || firstToken == "LUT_1D_INPUT_RANGE" -> {
                        val tokens = withoutComment.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
                        val minV = tokens.getOrNull(1)?.toFloatOrNull()
                        val maxV = tokens.getOrNull(2)?.toFloatOrNull()
                        if (minV != null && maxV != null && maxV > minV) {
                            for (i in 0..2) {
                                domainMin[i] = minV
                                domainMax[i] = maxV
                            }
                        }
                    }
                    firstToken in IGNORED_HEADERS -> {
                        // Gracefully skip harmless vendor metadata lines
                    }
                    else -> {
                        val tokens = withoutComment.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
                        // Skip non-numeric header lines encountered before data rows
                        val r = tokens.getOrNull(0)?.toFloatOrNull()
                        val g = tokens.getOrNull(1)?.toFloatOrNull()
                        val b = tokens.getOrNull(2)?.toFloatOrNull()
                        if (dataRowCount == 0 && size3d < 0 && size1d < 0 && (r == null || g == null || b == null)) {
                            continue
                        }
                        if (tokens.size < 3) {
                            return LutParseResult.Error("Baris $lineNumber: setiap baris warna harus berisi 3 nilai RGB.")
                        }
                        if (r == null || g == null || b == null || !r.isFinite() || !g.isFinite() || !b.isFinite()) {
                            return LutParseResult.Error("Baris $lineNumber: terdapat nilai bukan angka atau tak hingga.")
                        }

                        // Normalize HDR / out-of-range values gracefully
                        val cr = r.coerceIn(0f, 1f)
                        val cg = g.coerceIn(0f, 1f)
                        val cb = b.coerceIn(0f, 1f)

                        val target3d = data3d
                        val target1d = data1d
                        when {
                            target3d != null -> {
                                if (dataIndex + 3 > target3d.size) {
                                    return LutParseResult.Error(
                                        "Jumlah baris warna melebihi ukuran grid ${size3d}³ (${size3d * size3d * size3d} baris)."
                                    )
                                }
                                target3d[dataIndex++] = cr
                                target3d[dataIndex++] = cg
                                target3d[dataIndex++] = cb
                                dataRowCount++
                            }
                            target1d != null -> {
                                if (dataIndex + 3 > target1d.size) {
                                    return LutParseResult.Error(
                                        "Jumlah baris warna melebihi ukuran LUT 1D ($size1d baris)."
                                    )
                                }
                                target1d[dataIndex++] = cr
                                target1d[dataIndex++] = cg
                                target1d[dataIndex++] = cb
                                dataRowCount++
                            }
                            else -> {
                                // Collect raw triplets to auto-infer cube size when header is omitted
                                val list = rawTriplets ?: ArrayList<Float>(17 * 17 * 17 * 3).also { rawTriplets = it }
                                list.add(cr)
                                list.add(cg)
                                list.add(cb)
                                dataRowCount++
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            return LutParseResult.Error("Gagal membaca file .cube: ${e.message ?: "format tidak dikenal"}")
        }

        for (i in 0..2) {
            if (domainMax[i] <= domainMin[i]) {
                return LutParseResult.Error("DOMAIN_MAX harus lebih besar dari DOMAIN_MIN pada semua kanal RGB.")
            }
        }

        // Case 1: Standard or custom-size 3D .cube LUT (any size 2..129)
        if (size3d in CubeLut.MIN_GRID_SIZE..CubeLut.MAX_GRID_SIZE && data3d != null) {
            val expectedRows = size3d * size3d * size3d
            if (dataRowCount != expectedRows) {
                return LutParseResult.Error(
                    "Jumlah baris data tidak sesuai untuk LUT ${size3d}³: diharapkan $expectedRows baris, ditemukan $dataRowCount baris."
                )
            }
            return LutParseResult.Success(CubeLut(size3d, data3d, title, domainMin, domainMax))
        }

        // Case 2: 1D .cube LUT -> seamlessly converted into a 17³ 3D CubeLut
        if (size1d >= 2 && data1d != null) {
            if (dataRowCount != size1d) {
                return LutParseResult.Error(
                    "Jumlah baris data tidak sesuai untuk LUT 1D: diharapkan $size1d baris, ditemukan $dataRowCount baris."
                )
            }
            val baked = bake1dTo3d(size1d, data1d, title, domainMin, domainMax, targetSize = 17)
            return LutParseResult.Success(baked)
        }

        // Case 3: Header-less raw RGB triplet .cube -> auto-infer exact cube size N³
        val raw = rawTriplets
        if (raw != null && dataRowCount >= 8) {
            val inferred = cbrt(dataRowCount.toDouble()).roundToInt()
            if (inferred in CubeLut.MIN_GRID_SIZE..CubeLut.MAX_GRID_SIZE &&
                inferred * inferred * inferred == dataRowCount
            ) {
                return LutParseResult.Success(CubeLut(inferred, raw.toFloatArray(), title, domainMin, domainMax))
            }
        }

        return LutParseResult.Error("Header LUT_3D_SIZE / LUT_1D_SIZE tidak ditemukan atau jumlah baris data tidak valid.")
    }

    private fun bake1dTo3d(
        size1d: Int,
        data1d: FloatArray,
        title: String,
        domainMin: FloatArray,
        domainMax: FloatArray,
        targetSize: Int = 17
    ): CubeLut {
        fun sample1d(v: Float, channel: Int): Float {
            val span = domainMax[channel] - domainMin[channel]
            val norm = if (span > 1e-6f) ((v - domainMin[channel]) / span).coerceIn(0f, 1f) else v.coerceIn(0f, 1f)
            val pos = norm * (size1d - 1).toFloat()
            val i0 = floor(pos).toInt().coerceIn(0, size1d - 1)
            val i1 = (i0 + 1).coerceAtMost(size1d - 1)
            val frac = pos - i0
            val c0 = data1d[i0 * 3 + channel]
            val c1 = data1d[i1 * 3 + channel]
            return (c0 + (c1 - c0) * frac).coerceIn(0f, 1f)
        }

        val out = FloatArray(targetSize * targetSize * targetSize * 3)
        val denom = (targetSize - 1).toFloat()
        var p = 0
        for (b in 0 until targetSize) {
            val bv = sample1d(b / denom, 2)
            for (g in 0 until targetSize) {
                val gv = sample1d(g / denom, 1)
                for (r in 0 until targetSize) {
                    out[p++] = sample1d(r / denom, 0)
                    out[p++] = gv
                    out[p++] = bv
                }
            }
        }
        return CubeLut(targetSize, out, title)
    }
}
