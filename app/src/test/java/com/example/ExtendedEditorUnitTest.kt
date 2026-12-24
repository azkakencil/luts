package com.example

import com.example.domain.editor.BlemishSpot
import com.example.domain.editor.CropAspectRatio
import com.example.domain.editor.CropTransformState
import com.example.domain.editor.DetailEffectState
import com.example.domain.editor.FrameStyle
import com.example.domain.editor.FullPhotoEditState
import com.example.domain.editor.MaskState
import com.example.domain.editor.MaskType
import com.example.domain.editor.OverlayLayer
import com.example.domain.editor.OverlayLayerType
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.editor.RetouchState
import com.example.domain.editor.WhiteBalancePreset
import com.example.ui.components.PhotoEditTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtendedEditorUnitTest {

    @Test
    fun photoEditNavigation_hasAllElevenTabsAndNonEmptyTools() {
        val tabs = PhotoEditTab.entries
        assertEquals(11, tabs.size)
        val expected = listOf(
            PhotoEditTab.POTONG,
            PhotoEditTab.CAHAYA,
            PhotoEditTab.WARNA,
            PhotoEditTab.GRADING,
            PhotoEditTab.DETAIL,
            PhotoEditTab.EFEK,
            PhotoEditTab.LUT,
            PhotoEditTab.RETOUCH,
            PhotoEditTab.MASKING,
            PhotoEditTab.ELEMEN,
            PhotoEditTab.LAINNYA
        )
        assertEquals(expected, tabs)
        tabs.forEach { tab ->
            assertTrue("Tab ${tab.name} harus punya tool", tab.tools.isNotEmpty())
            assertTrue("Tab ${tab.name} label ID kosong", tab.labelId.isNotBlank())
            assertTrue("Tab ${tab.name} label EN kosong", tab.labelEn.isNotBlank())
            val ids = tab.tools.map { it.id }
            assertEquals("Tool ID duplikat di ${tab.name}", ids.size, ids.toSet().size)
        }
    }

    @Test
    fun cropTransformState_neutralDetection() {
        val neutral = CropTransformState()
        assertTrue(neutral.isNeutral)
        assertTrue(neutral.copy(rotate90Steps = 4).isNeutral)
        assertFalse(neutral.copy(aspectRatio = CropAspectRatio.SQUARE).isNeutral)
        assertFalse(neutral.copy(rotate90Steps = 1).isNeutral)
        assertFalse(neutral.copy(straightenDeg = 2.5f).isNeutral)
        assertFalse(neutral.copy(flipHorizontal = true).isNeutral)
        assertFalse(neutral.copy(flipVertical = true).isNeutral)
        assertFalse(neutral.copy(perspectiveX = 0.1f).isNeutral)
        assertFalse(neutral.copy(perspectiveY = -0.1f).isNeutral)
        assertNull(CropAspectRatio.FREE.ratio)
        assertNotNull(CropAspectRatio.WIDE_16_9.ratio)
    }

    @Test
    fun detailEffectState_neutralDetection() {
        val neutral = DetailEffectState()
        assertTrue(neutral.isNeutral)
        assertFalse(neutral.copy(clarity = 0.25f).isNeutral)
        assertFalse(neutral.copy(texture = -0.2f).isNeutral)
        assertFalse(neutral.copy(dehaze = 0.3f).isNeutral)
        assertFalse(neutral.copy(noiseReduction = 0.4f).isNeutral)
        assertFalse(neutral.copy(blur = 0.15f).isNeutral)
        assertFalse(neutral.copy(glow = 0.5f).isNeutral)
    }

    @Test
    fun retouchState_neutralDetection() {
        val neutral = RetouchState()
        assertTrue(neutral.isNeutral)
        assertTrue(neutral.copy(blemishModeActive = true).isNeutral)
        assertFalse(neutral.copy(skinSmooth = 0.35f).isNeutral)
        assertFalse(neutral.copy(spots = listOf(BlemishSpot(0.5f, 0.5f))).isNeutral)
    }

    @Test
    fun maskState_neutralDetection() {
        val neutral = MaskState()
        assertTrue(neutral.isNeutral)
        assertTrue(neutral.copy(type = MaskType.LINEAR, exposureDelta = 0f, warmthDelta = 0f).isNeutral)
        assertFalse(neutral.copy(type = MaskType.SKY, exposureDelta = -0.3f).isNeutral)
        assertFalse(neutral.copy(type = MaskType.RADIAL, warmthDelta = 0.4f).isNeutral)
    }

    @Test
    fun whiteBalancePresets_haveExpectedValues() {
        assertEquals(0f, WhiteBalancePreset.AS_SHOT.temperature, 0.0001f)
        assertEquals(0f, WhiteBalancePreset.AS_SHOT.tint, 0.0001f)
        assertTrue(WhiteBalancePreset.CLOUDY.temperature > WhiteBalancePreset.AS_SHOT.temperature)
        assertTrue(WhiteBalancePreset.TUNGSTEN.temperature < WhiteBalancePreset.AS_SHOT.temperature)
        assertTrue(WhiteBalancePreset.FLUORESCENT.tint > 0f)
    }

    @Test
    fun fullPhotoEditState_hasAnyEditsTracksEverySubsystem() {
        val clean = FullPhotoEditState()
        assertFalse(clean.hasAnyEdits)
        assertTrue(clean.copy(adjustments = PhotoAdjustments(exposure = 0.2f)).hasAnyEdits)
        assertTrue(clean.copy(crop = CropTransformState(flipHorizontal = true)).hasAnyEdits)
        assertTrue(clean.copy(detail = DetailEffectState(dehaze = 0.25f)).hasAnyEdits)
        assertTrue(clean.copy(retouch = RetouchState(skinSmooth = 0.3f)).hasAnyEdits)
        assertTrue(clean.copy(mask = MaskState(type = MaskType.SUBJECT, exposureDelta = 0.2f)).hasAnyEdits)
        assertTrue(clean.copy(frameStyle = FrameStyle.POLAROID).hasAnyEdits)
        assertTrue(clean.copy(showWatermark = true).hasAnyEdits)
        assertTrue(
            clean.copy(
                layers = listOf(
                    OverlayLayer(id = "l1", type = OverlayLayerType.TEXT, label = "Title", text = "LutStudio")
                )
            ).hasAnyEdits
        )
    }
}
