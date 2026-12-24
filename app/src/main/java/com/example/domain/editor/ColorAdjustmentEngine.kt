package com.example.domain.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import com.example.domain.lut.CubeLut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3-way color wheel offset (Lift / Gamma / Gain style).
 * [x], [y] lie in [-1f, 1f] on the color wheel disc; [lum] is luminance offset in [-1f, 1f].
 */
@Immutable
data class ColorWheelValue(
    val x: Float = 0f,
    val y: Float = 0f,
    val lum: Float = 0f
) {
    val isNeutral: Boolean
        get() = abs(x) < 0.001f && abs(y) < 0.001f && abs(lum) < 0.001f
}

/**
 * Per-hue-band HSL / Color Mixer adjustment.
 * [hue] in [-1f, 1f] (~±35° shift), [sat] in [-1f, 1f], [lum] in [-1f, 1f].
 */
@Immutable
data class HslBand(
    val hue: Float = 0f,
    val sat: Float = 0f,
    val lum: Float = 0f
) {
    val isNeutral: Boolean
        get() = abs(hue) < 0.001f && abs(sat) < 0.001f && abs(lum) < 0.001f
}

enum class HslChannel(val labelId: String, val labelEn: String, val centerHueDeg: Float, val previewColorHex: Long) {
    RED("Merah", "Red", 0f, 0xFFEF4444),
    ORANGE("Oranye", "Orange", 30f, 0xFFF97316),
    YELLOW("Kuning", "Yellow", 60f, 0xFFEAB308),
    GREEN("Hijau", "Green", 120f, 0xFF22C55E),
    CYAN("Sian", "Cyan", 180f, 0xFF06B6D4),
    BLUE("Biru", "Blue", 225f, 0xFF3B82F6),
    PURPLE("Ungu", "Purple", 275f, 0xFF8B5CF6),
    MAGENTA("Magenta", "Magenta", 320f, 0xFFEC4899)
}

enum class CurveChannel(val labelId: String, val labelEn: String) {
    MASTER("Master", "Master"),
    RED("Merah", "Red"),
    GREEN("Hijau", "Green"),
    BLUE("Biru", "Blue")
}

private val IDENTITY_CURVE: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
private val NEUTRAL_HSL: List<HslBand> = List(HslChannel.entries.size) { HslBand() }

/**
 * Full non-destructive photo color grading parameters (v1.0 → v3.0):
 * - Basic (v1.0/v1.5): Exposure, Contrast, Brightness, Highlights, Shadows, Whites, Blacks,
 *   Temperature, Tint, Saturation, Vibrance, Sharpness.
 * - Effects (v1.5): Vignette, Film Grain, Fade.
 * - Pro Grading (v2.0): 5-point Master + RGB Tone Curves, 3-way Color Wheels,
 *   8-channel HSL / Color Mixer, Split Toning.
 */
@Immutable
data class PhotoAdjustments(
    // Core tonal & color (v1.0)
    val exposure: Float = 0f,       // -2.0 .. +2.0 EV
    val contrast: Float = 0f,       // -1.0 .. +1.0
    val brightness: Float = 0f,     // -1.0 .. +1.0
    val saturation: Float = 0f,     // -1.0 .. +1.0
    val vibrance: Float = 0f,       // -1.0 .. +1.0
    val temperature: Float = 0f,    // -1.0 (cool) .. +1.0 (warm)
    val tint: Float = 0f,           // -1.0 (green) .. +1.0 (magenta)
    val highlights: Float = 0f,     // -1.0 .. +1.0
    val shadows: Float = 0f,        // -1.0 .. +1.0
    val sharpness: Float = 0f,      // 0.0 .. +1.0
    // Extended tonal & effects (v1.5)
    val whites: Float = 0f,         // -1.0 .. +1.0
    val blacks: Float = 0f,         // -1.0 .. +1.0
    val vignette: Float = 0f,       // 0.0 .. +1.0 (dark edge vignette)
    val grain: Float = 0f,          // 0.0 .. +1.0 (film grain strength)
    val fade: Float = 0f,           // 0.0 .. +1.0 (matte lifted blacks)
    // Tone Curve & RGB Curves (v2.0) — 5 control points at x = 0, 0.25, 0.5, 0.75, 1.0
    val curveMaster: List<Float> = IDENTITY_CURVE,
    val curveRed: List<Float> = IDENTITY_CURVE,
    val curveGreen: List<Float> = IDENTITY_CURVE,
    val curveBlue: List<Float> = IDENTITY_CURVE,
    // 3-way Color Wheels (v2.0)
    val wheelShadows: ColorWheelValue = ColorWheelValue(),
    val wheelMidtones: ColorWheelValue = ColorWheelValue(),
    val wheelHighlights: ColorWheelValue = ColorWheelValue(),
    // 8-channel HSL / Color Mixer (v2.0)
    val hslBands: List<HslBand> = NEUTRAL_HSL,
    // Split Toning (v2.0)
    val splitShadowHue: Float = 215f,     // 0..360
    val splitShadowSat: Float = 0f,       // 0..1
    val splitHighlightHue: Float = 38f,   // 0..360
    val splitHighlightSat: Float = 0f,    // 0..1
    val splitBalance: Float = 0f          // -1..1
) {
    val hasCurveChanges: Boolean
        get() = !isCurveIdentity(curveMaster) || !isCurveIdentity(curveRed) ||
            !isCurveIdentity(curveGreen) || !isCurveIdentity(curveBlue)

    val hasWheelChanges: Boolean
        get() = !wheelShadows.isNeutral || !wheelMidtones.isNeutral || !wheelHighlights.isNeutral

    val hasHslChanges: Boolean
        get() = hslBands.any { !it.isNeutral }

    val hasSplitToningChanges: Boolean
        get() = splitShadowSat > 0.001f || splitHighlightSat > 0.001f

    val hasColorChanges: Boolean
        get() = exposure != 0f || contrast != 0f || brightness != 0f ||
            saturation != 0f || vibrance != 0f || temperature != 0f ||
            tint != 0f || highlights != 0f || shadows != 0f ||
            whites != 0f || blacks != 0f || fade > 0.001f ||
            hasCurveChanges || hasWheelChanges || hasHslChanges || hasSplitToningChanges

    val isNeutral: Boolean
        get() = !hasColorChanges && sharpness <= 0.001f && vignette <= 0.001f && grain <= 0.001f

    fun curveFor(channel: CurveChannel): List<Float> = when (channel) {
        CurveChannel.MASTER -> normalizedCurve(curveMaster)
        CurveChannel.RED -> normalizedCurve(curveRed)
        CurveChannel.GREEN -> normalizedCurve(curveGreen)
        CurveChannel.BLUE -> normalizedCurve(curveBlue)
    }

    fun withCurve(channel: CurveChannel, points: List<Float>): PhotoAdjustments {
        val norm = normalizedCurve(points)
        return when (channel) {
            CurveChannel.MASTER -> copy(curveMaster = norm)
            CurveChannel.RED -> copy(curveRed = norm)
            CurveChannel.GREEN -> copy(curveGreen = norm)
            CurveChannel.BLUE -> copy(curveBlue = norm)
        }
    }

    fun withHslBand(channel: HslChannel, band: HslBand): PhotoAdjustments {
        val mutable = hslBands.toMutableList()
        while (mutable.size < HslChannel.entries.size) mutable.add(HslBand())
        mutable[channel.ordinal] = band
        return copy(hslBands = mutable)
    }

    fun toJson(): String {
        val o = JSONObject()
        o.put("exposure", exposure.toDouble())
        o.put("contrast", contrast.toDouble())
        o.put("brightness", brightness.toDouble())
        o.put("saturation", saturation.toDouble())
        o.put("vibrance", vibrance.toDouble())
        o.put("temperature", temperature.toDouble())
        o.put("tint", tint.toDouble())
        o.put("highlights", highlights.toDouble())
        o.put("shadows", shadows.toDouble())
        o.put("sharpness", sharpness.toDouble())
        o.put("whites", whites.toDouble())
        o.put("blacks", blacks.toDouble())
        o.put("vignette", vignette.toDouble())
        o.put("grain", grain.toDouble())
        o.put("fade", fade.toDouble())
        o.put("curveMaster", JSONArray(curveMaster.map { it.toDouble() }))
        o.put("curveRed", JSONArray(curveRed.map { it.toDouble() }))
        o.put("curveGreen", JSONArray(curveGreen.map { it.toDouble() }))
        o.put("curveBlue", JSONArray(curveBlue.map { it.toDouble() }))
        o.put("wheelShadows", wheelToJson(wheelShadows))
        o.put("wheelMidtones", wheelToJson(wheelMidtones))
        o.put("wheelHighlights", wheelToJson(wheelHighlights))
        val hslArr = JSONArray()
        hslBands.forEach { b ->
            hslArr.put(
                JSONObject().apply {
                    put("h", b.hue.toDouble())
                    put("s", b.sat.toDouble())
                    put("l", b.lum.toDouble())
                }
            )
        }
        o.put("hslBands", hslArr)
        o.put("splitShadowHue", splitShadowHue.toDouble())
        o.put("splitShadowSat", splitShadowSat.toDouble())
        o.put("splitHighlightHue", splitHighlightHue.toDouble())
        o.put("splitHighlightSat", splitHighlightSat.toDouble())
        o.put("splitBalance", splitBalance.toDouble())
        return o.toString()
    }

    companion object {
        val identityCurve: List<Float> = IDENTITY_CURVE

        fun isCurveIdentity(curve: List<Float>): Boolean {
            if (curve.size != 5) return true
            for (i in 0 until 5) {
                if (abs(curve[i] - IDENTITY_CURVE[i]) > 0.004f) return false
            }
            return true
        }

        private fun normalizedCurve(input: List<Float>): List<Float> {
            if (input.size != 5) return IDENTITY_CURVE
            return input.map { it.coerceIn(0f, 1f) }
        }

        private fun wheelToJson(w: ColorWheelValue): JSONObject = JSONObject().apply {
            put("x", w.x.toDouble())
            put("y", w.y.toDouble())
            put("l", w.lum.toDouble())
        }

        private fun wheelFromJson(o: JSONObject?): ColorWheelValue {
            if (o == null) return ColorWheelValue()
            return ColorWheelValue(
                x = o.optDouble("x", 0.0).toFloat().coerceIn(-1f, 1f),
                y = o.optDouble("y", 0.0).toFloat().coerceIn(-1f, 1f),
                lum = o.optDouble("l", 0.0).toFloat().coerceIn(-1f, 1f)
            )
        }

        private fun curveFromJson(arr: JSONArray?): List<Float> {
            if (arr == null || arr.length() != 5) return IDENTITY_CURVE
            return List(5) { i -> arr.optDouble(i, IDENTITY_CURVE[i].toDouble()).toFloat().coerceIn(0f, 1f) }
        }

        fun fromJson(json: String?): PhotoAdjustments {
            if (json.isNullOrBlank()) return PhotoAdjustments()
            return runCatching {
                val o = JSONObject(json)
                val hslArr = o.optJSONArray("hslBands")
                val bands = List(HslChannel.entries.size) { i ->
                    val bo = hslArr?.optJSONObject(i)
                    if (bo == null) HslBand()
                    else HslBand(
                        hue = bo.optDouble("h", 0.0).toFloat().coerceIn(-1f, 1f),
                        sat = bo.optDouble("s", 0.0).toFloat().coerceIn(-1f, 1f),
                        lum = bo.optDouble("l", 0.0).toFloat().coerceIn(-1f, 1f)
                    )
                }
                PhotoAdjustments(
                    exposure = o.optDouble("exposure", 0.0).toFloat().coerceIn(-2f, 2f),
                    contrast = o.optDouble("contrast", 0.0).toFloat().coerceIn(-1f, 1f),
                    brightness = o.optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
                    saturation = o.optDouble("saturation", 0.0).toFloat().coerceIn(-1f, 1f),
                    vibrance = o.optDouble("vibrance", 0.0).toFloat().coerceIn(-1f, 1f),
                    temperature = o.optDouble("temperature", 0.0).toFloat().coerceIn(-1f, 1f),
                    tint = o.optDouble("tint", 0.0).toFloat().coerceIn(-1f, 1f),
                    highlights = o.optDouble("highlights", 0.0).toFloat().coerceIn(-1f, 1f),
                    shadows = o.optDouble("shadows", 0.0).toFloat().coerceIn(-1f, 1f),
                    sharpness = o.optDouble("sharpness", 0.0).toFloat().coerceIn(0f, 1f),
                    whites = o.optDouble("whites", 0.0).toFloat().coerceIn(-1f, 1f),
                    blacks = o.optDouble("blacks", 0.0).toFloat().coerceIn(-1f, 1f),
                    vignette = o.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 1f),
                    grain = o.optDouble("grain", 0.0).toFloat().coerceIn(0f, 1f),
                    fade = o.optDouble("fade", 0.0).toFloat().coerceIn(0f, 1f),
                    curveMaster = curveFromJson(o.optJSONArray("curveMaster")),
                    curveRed = curveFromJson(o.optJSONArray("curveRed")),
                    curveGreen = curveFromJson(o.optJSONArray("curveGreen")),
                    curveBlue = curveFromJson(o.optJSONArray("curveBlue")),
                    wheelShadows = wheelFromJson(o.optJSONObject("wheelShadows")),
                    wheelMidtones = wheelFromJson(o.optJSONObject("wheelMidtones")),
                    wheelHighlights = wheelFromJson(o.optJSONObject("wheelHighlights")),
                    hslBands = bands,
                    splitShadowHue = o.optDouble("splitShadowHue", 215.0).toFloat().coerceIn(0f, 360f),
                    splitShadowSat = o.optDouble("splitShadowSat", 0.0).toFloat().coerceIn(0f, 1f),
                    splitHighlightHue = o.optDouble("splitHighlightHue", 38.0).toFloat().coerceIn(0f, 360f),
                    splitHighlightSat = o.optDouble("splitHighlightSat", 0.0).toFloat().coerceIn(0f, 1f),
                    splitBalance = o.optDouble("splitBalance", 0.0).toFloat().coerceIn(-1f, 1f)
                )
            }.getOrDefault(PhotoAdjustments())
        }
    }
}

/**
 * Precomputed lookup tables & scalars so every pixel processes in tight primitive math
 * with zero per-pixel object allocations.
 */
class PreparedColorPipeline internal constructor(
    val adj: PhotoAdjustments,
    val expMult: Float,
    val brightShift: Float,
    val contrastSlope: Float,
    val tempShift: Float,
    val tintShift: Float,
    val satMult: Float,
    val vibAmt: Float,
    val hiAmt: Float,
    val shAmt: Float,
    val whitesAmt: Float,
    val blacksAmt: Float,
    val fadeAmt: Float,
    val useCurves: Boolean,
    val masterLut: FloatArray,
    val redLut: FloatArray,
    val greenLut: FloatArray,
    val blueLut: FloatArray,
    val useWheels: Boolean,
    val wShR: Float, val wShG: Float, val wShB: Float, val wShL: Float,
    val wMidR: Float, val wMidG: Float, val wMidB: Float, val wMidL: Float,
    val wHiR: Float, val wHiG: Float, val wHiB: Float, val wHiL: Float,
    val useHsl: Boolean,
    val hslHueShifts: FloatArray,
    val hslSatShifts: FloatArray,
    val hslLumShifts: FloatArray,
    val useSplit: Boolean,
    val splitShR: Float, val splitShG: Float, val splitShB: Float,
    val splitHiR: Float, val splitHiG: Float, val splitHiB: Float,
    val splitBalanceShift: Float
)

/**
 * Real-time CPU color grading engine + .cube LUT baker + watermark renderer.
 * Supports tetrahedral 3D LUT interpolation, full v1.0–v2.0 grading controls,
 * precomputed 256-entry spline curves, fast seeded film grain, radial vignette,
 * unsharp mask, and zero-allocation inner loops for responsive editing (v3.0).
 */
object ColorAdjustmentEngine {

    private val HSL_CENTERS = floatArrayOf(0f, 30f, 60f, 120f, 180f, 225f, 275f, 320f)

    fun preparePipeline(adj: PhotoAdjustments): PreparedColorPipeline {
        val useCurves = adj.hasCurveChanges
        val masterLut = if (!PhotoAdjustments.isCurveIdentity(adj.curveMaster)) {
            buildCurveLut(adj.curveMaster)
        } else identity256Lut()
        val redLut = if (!PhotoAdjustments.isCurveIdentity(adj.curveRed)) {
            buildCurveLut(adj.curveRed)
        } else identity256Lut()
        val greenLut = if (!PhotoAdjustments.isCurveIdentity(adj.curveGreen)) {
            buildCurveLut(adj.curveGreen)
        } else identity256Lut()
        val blueLut = if (!PhotoAdjustments.isCurveIdentity(adj.curveBlue)) {
            buildCurveLut(adj.curveBlue)
        } else identity256Lut()

        val ws = wheelToRgbOffset(adj.wheelShadows, strength = 0.24f)
        val wm = wheelToRgbOffset(adj.wheelMidtones, strength = 0.22f)
        val wh = wheelToRgbOffset(adj.wheelHighlights, strength = 0.24f)

        val hueArr = FloatArray(HSL_CENTERS.size)
        val satArr = FloatArray(HSL_CENTERS.size)
        val lumArr = FloatArray(HSL_CENTERS.size)
        adj.hslBands.forEachIndexed { idx, band ->
            if (idx < hueArr.size) {
                hueArr[idx] = band.hue * 36f // ±36 degrees
                satArr[idx] = band.sat
                lumArr[idx] = band.lum * 0.30f
            }
        }

        val shRgb = hueToUnitRgb(adj.splitShadowHue)
        val hiRgb = hueToUnitRgb(adj.splitHighlightHue)
        val shStrength = adj.splitShadowSat * 0.28f
        val hiStrength = adj.splitHighlightSat * 0.28f

        return PreparedColorPipeline(
            adj = adj,
            expMult = 2f.pow(adj.exposure),
            brightShift = adj.brightness * 0.25f,
            contrastSlope = if (adj.contrast >= 0f) 1f + adj.contrast * 1.15f else 1f + adj.contrast * 0.65f,
            tempShift = adj.temperature * 0.14f,
            tintShift = adj.tint * 0.12f,
            satMult = 1f + adj.saturation,
            vibAmt = adj.vibrance,
            hiAmt = adj.highlights * 0.35f,
            shAmt = adj.shadows * 0.35f,
            whitesAmt = adj.whites * 0.28f,
            blacksAmt = adj.blacks * 0.28f,
            fadeAmt = adj.fade.coerceIn(0f, 1f),
            useCurves = useCurves,
            masterLut = masterLut,
            redLut = redLut,
            greenLut = greenLut,
            blueLut = blueLut,
            useWheels = adj.hasWheelChanges,
            wShR = ws[0], wShG = ws[1], wShB = ws[2], wShL = adj.wheelShadows.lum * 0.25f,
            wMidR = wm[0], wMidG = wm[1], wMidB = wm[2], wMidL = adj.wheelMidtones.lum * 0.25f,
            wHiR = wh[0], wHiG = wh[1], wHiB = wh[2], wHiL = adj.wheelHighlights.lum * 0.25f,
            useHsl = adj.hasHslChanges,
            hslHueShifts = hueArr,
            hslSatShifts = satArr,
            hslLumShifts = lumArr,
            useSplit = adj.hasSplitToningChanges,
            splitShR = (shRgb[0] - 0.5f) * shStrength,
            splitShG = (shRgb[1] - 0.5f) * shStrength,
            splitShB = (shRgb[2] - 0.5f) * shStrength,
            splitHiR = (hiRgb[0] - 0.5f) * hiStrength,
            splitHiG = (hiRgb[1] - 0.5f) * hiStrength,
            splitHiB = (hiRgb[2] - 0.5f) * hiStrength,
            splitBalanceShift = adj.splitBalance * 0.32f
        )
    }

    /**
     * Pure non-spatial RGB color transform used by both [renderPhoto] and [bakeToCubeLut].
     * Reads normalized RGB [0..1] and writes clamped RGB [0..1] into [outRgb].
     */
    fun applyColorPipelinePixel(
        rIn: Float,
        gIn: Float,
        bIn: Float,
        pipeline: PreparedColorPipeline,
        outRgb: FloatArray
    ) {
        val adj = pipeline.adj
        var r = rIn
        var g = gIn
        var b = bIn

        // Exposure & Brightness
        if (adj.exposure != 0f) {
            r *= pipeline.expMult
            g *= pipeline.expMult
            b *= pipeline.expMult
        }
        if (adj.brightness != 0f) {
            r += pipeline.brightShift
            g += pipeline.brightShift
            b += pipeline.brightShift
        }

        // White Balance (Temperature & Tint)
        if (adj.temperature != 0f) {
            r += pipeline.tempShift
            b -= pipeline.tempShift
        }
        if (adj.tint != 0f) {
            g -= pipeline.tintShift
            r += pipeline.tintShift * 0.35f
            b += pipeline.tintShift * 0.35f
        }

        // Tonal recovery: Shadows, Highlights, Whites, Blacks
        if (adj.shadows != 0f || adj.highlights != 0f || adj.whites != 0f || adj.blacks != 0f) {
            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
            val shadowMask = (1f - luma) * (1f - luma)
            val highlightMask = luma * luma
            val blacksMask = shadowMask * (1f - luma)
            val whitesMask = highlightMask * luma
            val delta = pipeline.shAmt * shadowMask +
                pipeline.hiAmt * highlightMask +
                pipeline.blacksAmt * blacksMask +
                pipeline.whitesAmt * whitesMask
            r += delta
            g += delta
            b += delta
        }

        // Contrast around mid-gray (0.5)
        if (adj.contrast != 0f) {
            r = (r - 0.5f) * pipeline.contrastSlope + 0.5f
            g = (g - 0.5f) * pipeline.contrastSlope + 0.5f
            b = (b - 0.5f) * pipeline.contrastSlope + 0.5f
        }

        // Tone Curve & RGB Curves (precomputed 256-entry spline LUTs)
        if (pipeline.useCurves) {
            r = r.coerceIn(0f, 1f)
            g = g.coerceIn(0f, 1f)
            b = b.coerceIn(0f, 1f)
            r = sampleCurveLut(pipeline.masterLut, sampleCurveLut(pipeline.redLut, r))
            g = sampleCurveLut(pipeline.masterLut, sampleCurveLut(pipeline.greenLut, g))
            b = sampleCurveLut(pipeline.masterLut, sampleCurveLut(pipeline.blueLut, b))
        }

        // 3-Way Color Wheels (Shadows / Midtones / Highlights)
        if (pipeline.useWheels) {
            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
            val shW = (1f - luma).let { it * it }
            val hiW = luma * luma
            val midW = (4f * luma * (1f - luma)).coerceIn(0f, 1f)
            r += pipeline.wShR * shW + pipeline.wShL * shW +
                pipeline.wMidR * midW + pipeline.wMidL * midW +
                pipeline.wHiR * hiW + pipeline.wHiL * hiW
            g += pipeline.wShG * shW + pipeline.wShL * shW +
                pipeline.wMidG * midW + pipeline.wMidL * midW +
                pipeline.wHiG * hiW + pipeline.wHiL * hiW
            b += pipeline.wShB * shW + pipeline.wShL * shW +
                pipeline.wMidB * midW + pipeline.wMidL * midW +
                pipeline.wHiB * hiW + pipeline.wHiL * hiW
        }

        // 8-Channel HSL / Color Mixer
        if (pipeline.useHsl) {
            r = r.coerceIn(0f, 1f)
            g = g.coerceIn(0f, 1f)
            b = b.coerceIn(0f, 1f)
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            if (delta > 0.008f) {
                var h = when (maxC) {
                    r -> ((g - b) / delta) % 6f
                    g -> ((b - r) / delta) + 2f
                    else -> ((r - g) / delta) + 4f
                } * 60f
                if (h < 0f) h += 360f
                val l = (maxC + minC) * 0.5f
                val s = delta / (1f - abs(2f * l - 1f)).coerceAtLeast(0.0001f)

                var dHue = 0f
                var dSat = 0f
                var dLum = 0f
                var weightSum = 0f
                for (i in HSL_CENTERS.indices) {
                    val dist = circularHueDist(h, HSL_CENTERS[i])
                    if (dist < 42f) {
                        val t = 1f - dist / 42f
                        val w = t * t * (3f - 2f * t)
                        dHue += pipeline.hslHueShifts[i] * w
                        dSat += pipeline.hslSatShifts[i] * w
                        dLum += pipeline.hslLumShifts[i] * w
                        weightSum += w
                    }
                }
                if (weightSum > 0.001f) {
                    val norm = if (weightSum > 1f) 1f / weightSum else 1f
                    val satMask = s.coerceIn(0f, 1f)
                    val newH = (h + dHue * norm + 360f) % 360f
                    val newS = (s * (1f + dSat * norm)).coerceIn(0f, 1f)
                    val newL = (l + dLum * norm * satMask).coerceIn(0f, 1f)
                    hslToRgb(newH, newS, newL, outRgb)
                    r = outRgb[0]
                    g = outRgb[1]
                    b = outRgb[2]
                }
            }
        }

        // Split Toning
        if (pipeline.useSplit) {
            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
            val pivot = (0.5f - pipeline.splitBalanceShift).coerceIn(0.15f, 0.85f)
            val shW = ((pivot - luma) / pivot).coerceIn(0f, 1f).let { it * it }
            val hiW = ((luma - pivot) / (1f - pivot)).coerceIn(0f, 1f).let { it * it }
            r += pipeline.splitShR * shW + pipeline.splitHiR * hiW
            g += pipeline.splitShG * shW + pipeline.splitHiG * hiW
            b += pipeline.splitShB * shW + pipeline.splitHiB * hiW
        }

        // Saturation & Vibrance
        if (adj.saturation != 0f || pipeline.vibAmt != 0f) {
            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val satEst = (maxC - minC).coerceIn(0f, 1f)
            val vibMult = 1f + pipeline.vibAmt * (1f - satEst)
            val totalSat = (pipeline.satMult * vibMult).coerceAtLeast(0f)
            r = luma + (r - luma) * totalSat
            g = luma + (g - luma) * totalSat
            b = luma + (b - luma) * totalSat
        }

        // Matte Fade (lifts black floor smoothly toward dark gray)
        if (pipeline.fadeAmt > 0.001f) {
            val lift = pipeline.fadeAmt * 0.16f
            val scale = 1f - lift * 0.65f
            r = r * scale + lift
            g = g * scale + lift
            b = b * scale + lift
        }

        outRgb[0] = r.coerceIn(0f, 1f)
        outRgb[1] = g.coerceIn(0f, 1f)
        outRgb[2] = b.coerceIn(0f, 1f)
    }

    /**
     * Bakes the exact current Editor look (optional base 3D LUT + intensity + all non-spatial
     * PhotoAdjustments: basic tone, white balance, curves, color wheels, HSL, split toning, fade)
     * into a standalone industry-standard `.cube` 3D LUT.
     */
    suspend fun bakeToCubeLut(
        baseLut: CubeLut?,
        baseIntensity: Float,
        adjustments: PhotoAdjustments,
        gridSize: Int = 33,
        title: String
    ): CubeLut = withContext(Dispatchers.Default) {
        val size = gridSize.coerceIn(9, 33)
        val totalEntries = size * size * size
        val data = FloatArray(totalEntries * 3)
        val lutT = baseIntensity.coerceIn(0f, 1f)
        val useBase = baseLut != null && lutT > 0.001f
        val pipeline = preparePipeline(adjustments)
        val useColor = adjustments.hasColorChanges
        val tmp = FloatArray(3)
        val inv = 1f / (size - 1).toFloat()

        var idx = 0
        for (bi in 0 until size) {
            val b0 = bi * inv
            for (gi in 0 until size) {
                val g0 = gi * inv
                for (ri in 0 until size) {
                    var r = ri * inv
                    var g = g0
                    var b = b0
                    if (useBase && baseLut != null) {
                        baseLut.sampleTetrahedral(r, g, b, tmp)
                        r += (tmp[0] - r) * lutT
                        g += (tmp[1] - g) * lutT
                        b += (tmp[2] - b) * lutT
                    }
                    if (useColor) {
                        applyColorPipelinePixel(r, g, b, pipeline, tmp)
                        r = tmp[0]
                        g = tmp[1]
                        b = tmp[2]
                    }
                    data[idx++] = r.coerceIn(0f, 1f)
                    data[idx++] = g.coerceIn(0f, 1f)
                    data[idx++] = b.coerceIn(0f, 1f)
                }
            }
        }
        CubeLut(size = size, title = title.trim().ifBlank { "Custom LUT" }, data = data)
    }

    suspend fun renderPhoto(
        source: Bitmap,
        lut: CubeLut?,
        lutIntensity: Float,
        adjustments: PhotoAdjustments,
        applyWatermark: Boolean = false
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val count = w * h
        val pixels = IntArray(count)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val lutT = lutIntensity.coerceIn(0f, 1f)
        val useLut = lut != null && lutT > 0.001f
        val useColor = adjustments.hasColorChanges
        val pipeline = if (useColor) preparePipeline(adjustments) else null
        val outRgb = FloatArray(3)
        val inv255 = 1f / 255f

        val vignetteAmt = adjustments.vignette.coerceIn(0f, 1f)
        val grainAmt = adjustments.grain.coerceIn(0f, 1f) * 34f
        val useVignette = vignetteAmt > 0.001f
        val useGrain = grainAmt > 0.25f

        val halfW = w * 0.5f
        val halfH = h * 0.5f
        val invHalfW = if (halfW > 0f) 1f / halfW else 1f
        val invHalfH = if (halfH > 0f) 1f / halfH else 1f

        if (useLut || useColor || useVignette || useGrain) {
            for (y in 0 until h) {
                val dy = (y - halfH) * invHalfH
                val dy2 = dy * dy
                val rowOffset = y * w
                for (x in 0 until w) {
                    val i = rowOffset + x
                    val px = pixels[i]
                    var r = ((px ushr 16) and 0xFF) * inv255
                    var g = ((px ushr 8) and 0xFF) * inv255
                    var b = (px and 0xFF) * inv255

                    if (useLut && lut != null) {
                        lut.sampleTetrahedral(r, g, b, outRgb)
                        r += (outRgb[0] - r) * lutT
                        g += (outRgb[1] - g) * lutT
                        b += (outRgb[2] - b) * lutT
                    }

                    if (pipeline != null) {
                        applyColorPipelinePixel(r, g, b, pipeline, outRgb)
                        r = outRgb[0]
                        g = outRgb[1]
                        b = outRgb[2]
                    }

                    if (useVignette) {
                        val dx = (x - halfW) * invHalfW
                        val dist = sqrt(dx * dx + dy2)
                        val edge = ((dist - 0.35f) / 0.98f).coerceIn(0f, 1f)
                        val falloff = 1f - edge * edge * vignetteAmt * 0.85f
                        r *= falloff
                        g *= falloff
                        b *= falloff
                    }

                    var nr = (r.coerceIn(0f, 1f) * 255f).roundToInt()
                    var ng = (g.coerceIn(0f, 1f) * 255f).roundToInt()
                    var nb = (b.coerceIn(0f, 1f) * 255f).roundToInt()

                    if (useGrain) {
                        val n = (fastHash(x, y) - 0.5f) * grainAmt
                        val lumaFactor = 1f - abs((nr * 0.21f + ng * 0.72f + nb * 0.07f) / 255f - 0.5f) * 1.1f
                        val delta = (n * lumaFactor.coerceIn(0.25f, 1f)).roundToInt()
                        nr = (nr + delta).coerceIn(0, 255)
                        ng = (ng + delta).coerceIn(0, 255)
                        nb = (nb + delta).coerceIn(0, 255)
                    }

                    pixels[i] = (px and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }

        // Unsharp-mask light pass when Sharpness > 0
        val sharpAmt = adjustments.sharpness.coerceIn(0f, 1f) * 0.75f
        val finalPixels = if (sharpAmt > 0.01f && w > 2 && h > 2) {
            applyFastSharpen(pixels, w, h, sharpAmt)
        } else {
            pixels
        }

        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBmp.setPixels(finalPixels, 0, w, 0, 0, w, h)

        if (applyWatermark) {
            drawWatermark(outBmp)
        }
        outBmp
    }

    /** Fast deterministic integer hash returning [0f, 1f) for organic, reproducible film grain. */
    private fun fastHash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65536f
    }

    private fun buildCurveLut(points: List<Float>): FloatArray {
        val lut = FloatArray(256)
        val p = if (points.size == 5) points else IDENTITY_CURVE
        for (i in 0..255) {
            val x = i / 255f
            val seg = (x * 4f).toInt().coerceIn(0, 3)
            val t = (x * 4f - seg).coerceIn(0f, 1f)
            val p0 = p[(seg - 1).coerceAtLeast(0)]
            val p1 = p[seg]
            val p2 = p[seg + 1]
            val p3 = p[(seg + 2).coerceAtMost(4)]
            // Catmull-Rom spline clamped to avoid overshoot ringing
            val t2 = t * t
            val t3 = t2 * t
            val v = 0.5f * (
                (2f * p1) +
                    (-p0 + p2) * t +
                    (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                    (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                )
            lut[i] = v.coerceIn(0f, 1f)
        }
        return lut
    }

    private fun identity256Lut(): FloatArray = FloatArray(256) { it / 255f }

    private fun sampleCurveLut(lut: FloatArray, x: Float): Float {
        val pos = x.coerceIn(0f, 1f) * 255f
        val idx = pos.toInt().coerceIn(0, 254)
        val frac = pos - idx
        return lut[idx] + (lut[idx + 1] - lut[idx]) * frac
    }

    private fun wheelToRgbOffset(w: ColorWheelValue, strength: Float): FloatArray {
        val mag = sqrt(w.x * w.x + w.y * w.y).coerceIn(0f, 1f)
        if (mag < 0.001f) return floatArrayOf(0f, 0f, 0f)
        var angleDeg = (Math.toDegrees(kotlin.math.atan2(-w.y.toDouble(), w.x.toDouble()))).toFloat()
        if (angleDeg < 0f) angleDeg += 360f
        val unit = hueToUnitRgb(angleDeg)
        val scale = mag * strength
        return floatArrayOf(
            (unit[0] - 0.5f) * 2f * scale,
            (unit[1] - 0.5f) * 2f * scale,
            (unit[2] - 0.5f) * 2f * scale
        )
    }

    private fun hueToUnitRgb(hueDeg: Float): FloatArray {
        val h = ((hueDeg % 360f) + 360f) % 360f
        val c = 1f
        val x = 1f - abs((h / 60f) % 2f - 1f)
        return when {
            h < 60f -> floatArrayOf(c, x, 0f)
            h < 120f -> floatArrayOf(x, c, 0f)
            h < 180f -> floatArrayOf(0f, c, x)
            h < 240f -> floatArrayOf(0f, x, c)
            h < 300f -> floatArrayOf(x, 0f, c)
            else -> floatArrayOf(c, 0f, x)
        }
    }

    private fun circularHueDist(a: Float, b: Float): Float {
        val d = abs(a - b) % 360f
        return if (d > 180f) 360f - d else d
    }

    private fun hslToRgb(h: Float, s: Float, l: Float, out: FloatArray) {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c * 0.5f
        val r1: Float
        val g1: Float
        val b1: Float
        when {
            h < 60f -> { r1 = c; g1 = x; b1 = 0f }
            h < 120f -> { r1 = x; g1 = c; b1 = 0f }
            h < 180f -> { r1 = 0f; g1 = c; b1 = x }
            h < 240f -> { r1 = 0f; g1 = x; b1 = c }
            h < 300f -> { r1 = x; g1 = 0f; b1 = c }
            else -> { r1 = c; g1 = 0f; b1 = x }
        }
        out[0] = (r1 + m).coerceIn(0f, 1f)
        out[1] = (g1 + m).coerceIn(0f, 1f)
        out[2] = (b1 + m).coerceIn(0f, 1f)
    }

    private fun applyFastSharpen(src: IntArray, w: Int, h: Int, amount: Float): IntArray {
        val dst = src.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            val up = row - w
            val dn = row + w
            for (x in 1 until w - 1) {
                val i = row + x
                val c = src[i]
                val t = src[up + x]
                val b = src[dn + x]
                val l = src[i - 1]
                val r = src[i + 1]

                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((t ushr 16) and 0xFF) + ((b ushr 16) and 0xFF) + ((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF)) * 0.25f
                val avgG = (((t ushr 8) and 0xFF) + ((b ushr 8) and 0xFF) + ((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF)) * 0.25f
                val avgB = ((t and 0xFF) + (b and 0xFF) + (l and 0xFF) + (r and 0xFF)) * 0.25f

                val diffR = cr - avgR
                val diffG = cg - avgG
                val diffB = cb - avgB
                val nr = if (abs(diffR) > 2f) (cr + diffR * amount).roundToInt().coerceIn(0, 255) else cr
                val ng = if (abs(diffG) > 2f) (cg + diffG * amount).roundToInt().coerceIn(0, 255) else cg
                val nb = if (abs(diffB) > 2f) (cb + diffB * amount).roundToInt().coerceIn(0, 255) else cb

                dst[i] = (c and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return dst
    }

    private fun drawWatermark(bitmap: Bitmap) {
        val canvas = Canvas(bitmap)
        val minDim = min(bitmap.width, bitmap.height).toFloat()
        val textSize = (minDim * 0.032f).coerceIn(18f, 96f)
        val margin = (minDim * 0.035f).coerceIn(16f, 110f)
        val label = "LutStudio · SmartGadget"

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(textSize * 0.22f, 0f, textSize * 0.08f, Color.argb(140, 10, 18, 37))
        }
        val bounds = Rect()
        textPaint.getTextBounds(label, 0, label.length, bounds)

        val x = bitmap.width - margin - bounds.width()
        val y = bitmap.height - margin
        canvas.drawText(label, x, y, textPaint)
    }

    // Small angle helper export for ColorWheelPad UI consistency
    fun wheelOffsetToOffsetXY(angleRad: Float, radiusFraction: Float): Pair<Float, Float> {
        val r = radiusFraction.coerceIn(0f, 1f)
        return Pair(cos(angleRad) * r, -sin(angleRad) * r)
    }

    fun wheelDegreesToAngleRad(deg: Float): Float = (deg * PI / 180.0).toFloat()
}
