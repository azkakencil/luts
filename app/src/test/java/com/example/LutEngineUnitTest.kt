package com.example

import com.example.domain.lut.CubeLut
import com.example.domain.lut.CubeParser
import com.example.domain.lut.LutParseResult
import com.example.domain.lut.ProceduralLutGenerator
import com.example.domain.model.LutCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

import com.example.domain.editor.ColorAdjustmentEngine
import com.example.domain.editor.ColorWheelValue
import com.example.domain.editor.CurveChannel
import com.example.domain.editor.HslBand
import com.example.domain.editor.HslChannel
import com.example.domain.editor.PhotoAdjustments
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse

class LutEngineUnitTest {

    @Test
    fun identityLutPreservesColorsWithinTolerance() {
        val lut = CubeLut.identity(17, "Identity Test")
        val out = FloatArray(3)
        val samples = listOf(
            floatArrayOf(0f, 0f, 0f),
            floatArrayOf(1f, 1f, 1f),
            floatArrayOf(0.5f, 0.25f, 0.75f),
            floatArrayOf(0.18f, 0.62f, 0.91f)
        )
        for (s in samples) {
            lut.sampleTrilinear(s[0], s[1], s[2], out)
            for (c in 0..2) {
                assertTrue("Trilinear diff too high", abs(out[c] - s[c]) < 0.002f)
            }
            lut.sampleTetrahedral(s[0], s[1], s[2], out)
            for (c in 0..2) {
                assertTrue("Tetrahedral diff too high", abs(out[c] - s[c]) < 0.002f)
            }
        }
    }

    @Test
    fun parserAcceptsValidCubeWithCommentsAndCrlf() {
        val id = CubeLut.identity(17, "CRLF Test")
        val crlf = id.toCubeString("CRLF Test").replace("\n", "\r\n")
        val result = CubeParser.parse(crlf)
        assertTrue(result is LutParseResult.Success)
        val parsed = (result as LutParseResult.Success).lut
        assertEquals(17, parsed.size)
        assertEquals("CRLF Test", parsed.title)
    }

    @Test
    fun parserRejectsCorruptedCubeFiles() {
        val badSize = "LUT_3D_SIZE 1\n0 0 0\n"
        assertTrue(CubeParser.parse(badSize) is LutParseResult.Error)

        val badCount = "LUT_3D_SIZE 17\n0 0 0\n1 1 1\n"
        assertTrue(CubeParser.parse(badCount) is LutParseResult.Error)

        val nanValue = "LUT_3D_SIZE 17\n0.0 abc 0.5\n"
        assertTrue(CubeParser.parse(nanValue) is LutParseResult.Error)
    }

    @Test
    fun parserAcceptsAnyGridSize1DCommaBomAndHeaderlessCube() {
        // Non-standard 3D cube sizes (e.g., 12^3, 16^3, 25^3)
        for (sz in listOf(4, 12, 16, 25)) {
            val cube = CubeLut.identity(sz, "Size $sz")
            val parsed = CubeParser.parse("\uFEFF" + cube.toCubeString("Size $sz"))
            assertTrue("Expected size $sz to parse", parsed is LutParseResult.Success)
            assertEquals(sz, (parsed as LutParseResult.Success).lut.size)
        }

        // Comma-separated + inline comments + LUT_3D_INPUT_RANGE + unknown vendor header
        val custom2x2x2 = """
            CREATOR "Camera Lab"
            LUT_3D_INPUT_RANGE 0.0 1.0
            LUT_3D_SIZE 2 # mini cube
            0, 0, 0
            1, 0, 0
            0, 1, 0
            1, 1, 0
            0, 0, 1
            1, 0, 1
            0, 1, 1
            1, 1, 1
        """.trimIndent()
        val parsedCustom = CubeParser.parse(custom2x2x2)
        assertTrue("Expected comma-separated 2x2x2 cube to parse", parsedCustom is LutParseResult.Success)
        assertEquals(2, (parsedCustom as LutParseResult.Success).lut.size)

        // Header-less raw 2x2x2 triplets (auto-inferred N = 2)
        val headerless = """
            0 0 0
            1 0 0
            0 1 0
            1 1 0
            0 0 1
            1 0 1
            0 1 1
            1 1 1
        """.trimIndent()
        val parsedRaw = CubeParser.parse(headerless)
        assertTrue("Expected headerless cube to infer size 2", parsedRaw is LutParseResult.Success)
        assertEquals(2, (parsedRaw as LutParseResult.Success).lut.size)

        // 1D .cube LUT converted cleanly into 17^3 3D CubeLut
        val lut1d = """
            TITLE "Warm Curve"
            LUT_1D_SIZE 4
            0.0 0.0 0.0
            0.35 0.30 0.25
            0.70 0.65 0.58
            1.0 1.0 1.0
        """.trimIndent()
        val parsed1d = CubeParser.parse(lut1d)
        assertTrue("Expected 1D .cube to parse & convert to 3D", parsed1d is LutParseResult.Success)
        val out = FloatArray(3)
        (parsed1d as LutParseResult.Success).lut.sampleTetrahedral(0.5f, 0.5f, 0.5f, out)
        assertTrue("1D warm curve should yield R > B at mid-gray", out[0] > out[2])
    }

    @Test
    fun bakeIntensityZeroReturnsIdentity() {
        val graded = ProceduralLutGenerator.generateFromRecipe(
            ProceduralLutGenerator.builtInCatalog().first().recipe!!,
            size = 17,
            title = "Graded"
        )
        val zero = graded.bakeIntensity(0f)
        val out = FloatArray(3)
        zero.sampleTetrahedral(0.4f, 0.6f, 0.2f, out)
        assertTrue(abs(out[0] - 0.4f) < 0.005f)
        assertTrue(abs(out[1] - 0.6f) < 0.005f)
        assertTrue(abs(out[2] - 0.2f) < 0.005f)
    }

    @Test
    fun catalogContainsAtLeast24OriginalLutsAcrossAll14Categories() {
        val catalog = ProceduralLutGenerator.builtInCatalog()
        assertTrue("Expected >= 24 LUTs, found ${catalog.size}", catalog.size >= 24)
        val categoriesPresent = catalog.map { it.category }.toSet()
        assertEquals(LutCategory.entries.toSet(), categoriesPresent)
    }

    @Test
    fun neutralAdjustmentsPreservePixelsExactly() {
        val adj = PhotoAdjustments()
        assertTrue(adj.isNeutral)
        assertFalse(adj.hasColorChanges)
        val pipeline = ColorAdjustmentEngine.preparePipeline(adj)
        val out = FloatArray(3)
        ColorAdjustmentEngine.applyColorPipelinePixel(0.25f, 0.55f, 0.85f, pipeline, out)
        assertEquals(0.25f, out[0], 0.001f)
        assertEquals(0.55f, out[1], 0.001f)
        assertEquals(0.85f, out[2], 0.001f)
    }

    @Test
    fun exposureFadeAndCurvesTransformColorsPredictably() {
        val out = FloatArray(3)
        val expAdj = PhotoAdjustments(exposure = 1f)
        ColorAdjustmentEngine.applyColorPipelinePixel(0.25f, 0.25f, 0.25f, ColorAdjustmentEngine.preparePipeline(expAdj), out)
        assertEquals(0.5f, out[0], 0.01f)

        val fadeAdj = PhotoAdjustments(fade = 1f)
        ColorAdjustmentEngine.applyColorPipelinePixel(0f, 0f, 0f, ColorAdjustmentEngine.preparePipeline(fadeAdj), out)
        assertTrue("Fade should lift black floor above 0.1", out[0] > 0.1f)

        val curveAdj = PhotoAdjustments().withCurve(CurveChannel.MASTER, listOf(0f, 0.35f, 0.7f, 0.9f, 1f))
        assertTrue(curveAdj.hasCurveChanges)
        ColorAdjustmentEngine.applyColorPipelinePixel(0.5f, 0.5f, 0.5f, ColorAdjustmentEngine.preparePipeline(curveAdj), out)
        assertTrue("Lifted midtone curve should brighten 0.5", out[0] > 0.6f)
    }

    @Test
    fun bakeToCubeLutProducesValidRoundTripCubeFile() = runBlocking {
        val adj = PhotoAdjustments(
            exposure = 0.25f,
            whites = 0.2f,
            blacks = -0.15f,
            fade = 0.2f,
            wheelShadows = ColorWheelValue(x = -0.25f, y = 0.2f),
            splitShadowHue = 210f,
            splitShadowSat = 0.3f
        ).withHslBand(HslChannel.BLUE, HslBand(hue = 0.2f, sat = 0.3f, lum = -0.1f))

        val baked = ColorAdjustmentEngine.bakeToCubeLut(
            baseLut = CubeLut.identity(17, "Base"),
            baseIntensity = 1f,
            adjustments = adj,
            gridSize = 17,
            title = "Pro Custom Test"
        )
        assertEquals(17, baked.size)
        val parsed = CubeParser.parse(baked.toCubeString("Pro Custom Test"))
        assertTrue("Baked .cube must parse cleanly", parsed is LutParseResult.Success)
        val out = FloatArray(3)
        (parsed as LutParseResult.Success).lut.sampleTetrahedral(0f, 0f, 0f, out)
        assertTrue("Baked black floor should reflect fade + shadow toning", out[0] > 0.01f || out[2] > 0.01f)
    }
}
