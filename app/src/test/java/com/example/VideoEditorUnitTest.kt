package com.example

import com.example.domain.video.KeyframePoint
import com.example.domain.video.KeyframeTrackProperty
import com.example.domain.video.VideoAspectRatio
import com.example.domain.video.VideoBeatMarker
import com.example.domain.video.VideoClip
import com.example.domain.video.VideoCodecOption
import com.example.domain.video.VideoEditTab
import com.example.domain.video.VideoExportConfig
import com.example.domain.video.VideoExportResolution
import com.example.domain.video.VideoKeyframeSet
import com.example.domain.video.VideoProjectState
import com.example.domain.video.VideoProjectTemplate
import com.example.domain.video.VideoSpeedCurve
import com.example.domain.video.formatMsToTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditorUnitTest {

    @Test
    fun videoEditTabs_containAllTenRequiredTabs() {
        val tabs = VideoEditTab.entries
        assertEquals(10, tabs.size)
        val expected = listOf(
            VideoEditTab.EDIT,
            VideoEditTab.AUDIO,
            VideoEditTab.TEXT,
            VideoEditTab.OVERLAY,
            VideoEditTab.ELEMENTS,
            VideoEditTab.EFFECTS,
            VideoEditTab.TRANSITION,
            VideoEditTab.LUT,
            VideoEditTab.ADJUST,
            VideoEditTab.FORMAT
        )
        assertEquals(expected, tabs)
    }

    @Test
    fun keyframes_linearInterpolationAndToggleWorkAccurately() {
        val pts = listOf(KeyframePoint(0L, 1.0f), KeyframePoint(1000L, 2.0f))
        assertEquals(1.0f, VideoKeyframeSet.sampleKeyframes(pts, 0L, 1.0f), 0.001f)
        assertEquals(1.5f, VideoKeyframeSet.sampleKeyframes(pts, 500L, 1.0f), 0.001f)
        assertEquals(2.0f, VideoKeyframeSet.sampleKeyframes(pts, 1000L, 1.0f), 0.001f)
        assertEquals(2.0f, VideoKeyframeSet.sampleKeyframes(pts, 2500L, 1.0f), 0.001f)

        val set = VideoKeyframeSet()
            .togglePoint(KeyframeTrackProperty.SCALE, 500L, 1.35f)
        assertFalse(set.isEmpty)
        assertEquals(1, set.pointsFor(KeyframeTrackProperty.SCALE).size)

        val removed = set.togglePoint(KeyframeTrackProperty.SCALE, 520L, 1.35f)
        assertTrue(removed.isEmpty)
    }

    @Test
    fun videoClip_timelineDurationReflectsTrimAndSpeed() {
        val clip = VideoClip(
            uriString = "content://video/1",
            label = "Scene A",
            sourceDurationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L,
            speed = 2.0f,
            speedCurve = VideoSpeedCurve.LINEAR
        )
        assertEquals(6_000L, clip.trimmedSourceDurationMs)
        assertEquals(3_000L, clip.timelineDurationMs)
    }

    @Test
    fun projectState_clipLookupSnapAndJsonFormat() {
        val c1 = VideoClip(id = "c1", uriString = "content://v/1", label = "A", sourceDurationMs = 4000L)
        val c2 = VideoClip(id = "c2", uriString = "content://v/2", label = "B", sourceDurationMs = 6000L)
        val state = VideoProjectState(
            aspectRatio = VideoAspectRatio.RATIO_9_16,
            clips = listOf(c1, c2),
            beatMarkers = listOf(VideoBeatMarker(2000L, "B1")),
            selectedClipId = "c1",
            snapEnabled = true
        )

        assertEquals(10_000L, state.videoDurationMs)
        assertEquals("c1", state.clipAtTime(1500L)?.second?.id)
        assertEquals("c2", state.clipAtTime(4500L)?.second?.id)
        assertEquals(4000L, state.snapTime(4080L))
        assertEquals(2000L, state.snapTime(1920L))
        assertEquals("01:05.3", formatMsToTime(65_300L))
    }

    @Test
    fun exportConfig_estimatesHevcSmallerThanH264() {
        val h264 = VideoExportConfig(
            resolution = VideoExportResolution.RES_1080P,
            fps = 30,
            codec = VideoCodecOption.H264,
            bitrateMbps = 12f
        )
        val hevc = h264.copy(codec = VideoCodecOption.HEVC)
        val s1 = h264.estimateSizeMb(60_000L)
        val s2 = hevc.estimateSizeMb(60_000L)
        assertTrue("HEVC ($s2 MB) harus lebih kecil dari H.264 ($s1 MB)", s2 < s1)
        assertTrue(VideoProjectTemplate.entries.size >= 4)
        assertNotNull(VideoExportResolution.RES_4K)
    }
}
