package com.example.domain.editor

import android.graphics.Bitmap
import com.example.domain.lut.CubeLut
import com.example.domain.model.LutItem
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LutAnalysisMetric(
    val titleId: String,
    val titleEn: String,
    val valueText: String,
    val reasonId: String,
    val reasonEn: String,
    val isWarning: Boolean = false
)

data class LutAnalysisReport(
    val lutName: String,
    val score: Int,
    val moodLabel: String,
    val suggestedIntensity: Int,
    val summaryId: String,
    val summaryEn: String,
    val metrics: List<LutAnalysisMetric>,
    val warningsId: List<String>,
    val warningsEn: List<String>,
    val recommendedAlternatives: List<LutItem>,
    val highlightClipPct: Float,
    val shadowClipPct: Float,
    val contrastDelta: Float,
    val saturationDelta: Float,
    val warmthDelta: Float,
    val skinShiftPct: Float
)

/**
 * Section 3.1 — Smart LUT Analyzer.
 * Evaluates LUT behavior against the user's active photo by comparing before/after
 * luminance histogram stats, contrast, saturation, color temperature, clipping, and skin shift.
 */
object SmartLutAnalyzer {

    private data class ImageStats(
        val meanLuma: Float,
        val stdLuma: Float,
        val meanSat: Float,
        val warmth: Float,
        val highlightClipPct: Float,
        val shadowClipPct: Float
    )

    fun analyze(
        source: Bitmap,
        graded: Bitmap,
        targetLut: LutItem,
        candidateAlternatives: List<LutItem>
    ): LutAnalysisReport {
        val before = computeStats(source)
        val after = computeStats(graded)
        val (skinRatio, skinShift) = SkinToneProtector.measureSkinShift(source, graded)

        val contrastDelta = after.stdLuma - before.stdLuma
        val satDelta = after.meanSat - before.meanSat
        val warmthDelta = after.warmth - before.warmth
        val clipHi = after.highlightClipPct
        val clipLo = after.shadowClipPct
        val skinShiftPct = (skinShift * 100f)

        // Derive mood label from dominant color/tonal signature
        val moodLabel = when {
            after.shadowClipPct > 12f && after.meanLuma < 0.42f -> "Moody"
            warmthDelta > 0.045f -> "Warm"
            warmthDelta < -0.045f -> "Cool"
            satDelta < -0.08f && contrastDelta < 0.02f -> "Matte"
            satDelta > 0.08f -> "Vibrant"
            abs(warmthDelta) > 0.02f && contrastDelta > 0.02f -> "Cinematic"
            else -> "Balanced"
        }

        val warningsId = mutableListOf<String>()
        val warningsEn = mutableListOf<String>()
        var score = 92

        // Highlight clipping penalty
        if (clipHi > before.highlightClipPct + 6f) {
            score -= ((clipHi - before.highlightClipPct) * 1.4f).roundToInt().coerceIn(5, 22)
            warningsId += "Highlight clipping tinggi (${clipHi.roundToInt()}%). Turunkan intensitas atau highlights."
            warningsEn += "High highlight clipping (${clipHi.roundToInt()}%). Lower intensity or highlights."
        }
        // Crushed shadows penalty
        if (clipLo > before.shadowClipPct + 7f) {
            score -= ((clipLo - before.shadowClipPct) * 1.3f).roundToInt().coerceIn(5, 20)
            warningsId += "Bayangan terlalu pekat (${clipLo.roundToInt()}%). Detail gelap bisa hilang."
            warningsEn += "Crushed shadows (${clipLo.roundToInt()}%). Dark details may be lost."
        }
        // Oversaturation penalty
        if (after.meanSat > 0.62f && satDelta > 0.10f) {
            score -= 10
            warningsId += "Saturasi cukup tinggi (+${(satDelta * 100).roundToInt()}%). Waspadai warna terlalu mencolok."
            warningsEn += "Saturation is quite high (+${(satDelta * 100).roundToInt()}%). Watch for oversaturation."
        }
        // Skin tone shift penalty (only when noticeable skin area exists in photo)
        if (skinRatio > 0.04f && skinShiftPct > 9.5f) {
            score -= 12
            warningsId += "Pergeseran warna kulit ${skinShiftPct.roundToInt()}%. Aktifkan Skin Tone Protection."
            warningsEn += "Skin tone shifts by ${skinShiftPct.roundToInt()}%. Enable Skin Tone Protection."
        }

        // Gentle boost for balanced tonal expansion without clipping
        if (contrastDelta in 0.015f..0.09f && clipHi < 8f && clipLo < 10f) {
            score += 5
        }
        score = score.coerceIn(32, 98)

        val suggestedIntensity = when {
            warningsId.size >= 3 -> 55
            warningsId.size == 2 -> 68
            warningsId.size == 1 -> 76
            score >= 90 -> 90
            else -> 82
        }

        val metrics = listOf(
            LutAnalysisMetric(
                titleId = "Kontras",
                titleEn = "Contrast",
                valueText = formatSignedPct(contrastDelta),
                reasonId = if (contrastDelta > 0.02f) "Meningkatkan dimensi terang-gelap"
                else if (contrastDelta < -0.02f) "Melembutkan kontras (tampilan matte/film)"
                else "Kontras tetap natural",
                reasonEn = if (contrastDelta > 0.02f) "Adds depth between highlights and shadows"
                else if (contrastDelta < -0.02f) "Softens contrast for a matte/filmic roll-off"
                else "Contrast stays balanced"
            ),
            LutAnalysisMetric(
                titleId = "Saturasi",
                titleEn = "Saturation",
                valueText = formatSignedPct(satDelta),
                reasonId = if (satDelta > 0.06f) "Warna tampak lebih hidup & kuat"
                else if (satDelta < -0.06f) "Warna diredam lebih tenang & sinematik"
                else "Saturasi terjaga seimbang",
                reasonEn = if (satDelta > 0.06f) "Colors become noticeably more vibrant"
                else if (satDelta < -0.06f) "Muted palette for a calm cinematic look"
                else "Balanced saturation level",
                isWarning = after.meanSat > 0.62f && satDelta > 0.10f
            ),
            LutAnalysisMetric(
                titleId = "Suhu Warna",
                titleEn = "Temperature",
                valueText = if (warmthDelta >= 0.015f) "Warm (+${(warmthDelta * 100).roundToInt()})"
                else if (warmthDelta <= -0.015f) "Cool (${(warmthDelta * 100).roundToInt()})"
                else "Neutral",
                reasonId = if (warmthDelta >= 0.015f) "Condong ke emas/hangat di midtone"
                else if (warmthDelta <= -0.015f) "Condong ke biru/sejuk di midtone"
                else "Keseimbangan putih netral",
                reasonEn = if (warmthDelta >= 0.015f) "Shifts midtones warmer toward amber/gold"
                else if (warmthDelta <= -0.015f) "Shifts midtones cooler toward cyan/blue"
                else "Neutral white balance shift"
            ),
            LutAnalysisMetric(
                titleId = "Clipping (Terang/Gelap)",
                titleEn = "Clipping (Hi / Lo)",
                valueText = "${clipHi.roundToInt()}% / ${clipLo.roundToInt()}%",
                reasonId = if (clipHi > before.highlightClipPct + 6f || clipLo > before.shadowClipPct + 7f)
                    "Sebagian piksel menyentuh batas putih/hitam murni"
                else "Dynamic range foto aman & terjaga",
                reasonEn = if (clipHi > before.highlightClipPct + 6f || clipLo > before.shadowClipPct + 7f)
                    "Some pixels hit pure white or black limits"
                else "Dynamic range remains well preserved",
                isWarning = clipHi > before.highlightClipPct + 6f || clipLo > before.shadowClipPct + 7f
            ),
            LutAnalysisMetric(
                titleId = "Pergeseran Kulit",
                titleEn = "Skin Tone Shift",
                valueText = if (skinRatio > 0.02f) "${skinShiftPct.roundToInt()}%" else "N/A",
                reasonId = when {
                    skinRatio <= 0.02f -> "Area kulit sangat kecil/tidak terdeteksi"
                    skinShiftPct > 9.5f -> "Pergeseran cukup besar; pertimbangkan proteksi kulit"
                    else -> "Warna kulit relatif natural"
                },
                reasonEn = when {
                    skinRatio <= 0.02f -> "Minimal/no skin area detected"
                    skinShiftPct > 9.5f -> "Noticeable shift; consider Skin Tone Protection"
                    else -> "Skin tones remain fairly natural"
                },
                isWarning = skinRatio > 0.04f && skinShiftPct > 9.5f
            )
        )

        val alternatives = candidateAlternatives
            .filter { it.id != targetLut.id && !it.isHidden }
            .sortedByDescending { alt ->
                var rank = alt.popularityScore
                if (alt.category == targetLut.category) rank += 25
                if (warningsId.isNotEmpty() && alt.recommendedIntensity <= 75) rank += 15
                rank
            }
            .take(3)

        val summaryId = when {
            score >= 85 -> "Sangat cocok untuk foto ini dengan karakter $moodLabel yang rapi."
            score >= 68 -> "Cukup cocok; intensitas sekitar $suggestedIntensity% memberi hasil paling seimbang."
            else -> "LUT cukup agresif pada foto ini. Disarankan intensitas $suggestedIntensity% atau coba alternatif."
        }
        val summaryEn = when {
            score >= 85 -> "Great match for this photo with a clean $moodLabel character."
            score >= 68 -> "Good match; ~${suggestedIntensity}% intensity gives the most balanced look."
            else -> "Aggressive shift for this photo. Try $suggestedIntensity% intensity or an alternative below."
        }

        return LutAnalysisReport(
            lutName = targetLut.name,
            score = score,
            moodLabel = moodLabel,
            suggestedIntensity = suggestedIntensity,
            summaryId = summaryId,
            summaryEn = summaryEn,
            metrics = metrics,
            warningsId = warningsId,
            warningsEn = warningsEn,
            recommendedAlternatives = alternatives,
            highlightClipPct = clipHi,
            shadowClipPct = clipLo,
            contrastDelta = contrastDelta,
            saturationDelta = satDelta,
            warmthDelta = warmthDelta,
            skinShiftPct = skinShiftPct
        )
    }

    private fun computeStats(bitmap: Bitmap): ImageStats {
        val w = bitmap.width
        val h = bitmap.height
        val count = w * h
        if (count == 0) return ImageStats(0.5f, 0.1f, 0.2f, 0f, 0f, 0f)
        val px = IntArray(count)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val step = max(1, count / 16_000)

        var n = 0
        var sumL = 0.0
        var sumL2 = 0.0
        var sumSat = 0.0
        var sumWarm = 0.0
        var hiClip = 0
        var loClip = 0

        var i = 0
        while (i < count) {
            val c = px[i]
            val r = ((c ushr 16) and 0xFF) / 255f
            val g = ((c ushr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f

            sumL += l
            sumL2 += l * l
            sumSat += sat
            sumWarm += (r - b)
            if (l >= 0.97f) hiClip++
            if (l <= 0.03f) loClip++
            n++
            i += step
        }

        val meanL = (sumL / n).toFloat()
        val varL = max(0.0, (sumL2 / n) - (meanL * meanL))
        return ImageStats(
            meanLuma = meanL,
            stdLuma = sqrt(varL).toFloat(),
            meanSat = (sumSat / n).toFloat(),
            warmth = (sumWarm / n).toFloat(),
            highlightClipPct = hiClip * 100f / n,
            shadowClipPct = loClip * 100f / n
        )
    }

    private fun formatSignedPct(delta: Float): String {
        val pct = (delta * 100f).roundToInt()
        return if (pct >= 0) "+$pct%" else "$pct%"
    }
}
