package com.example.domain.video

import android.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.editor.PhotoAdjustments
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 10-tab bottom navigation for LutStudio Video Editor.
 */
enum class VideoEditTab(
    val labelId: String,
    val labelEn: String,
    val icon: ImageVector
) {
    EDIT("Edit", "Edit", Icons.Rounded.ContentCut),
    AUDIO("Audio", "Audio", Icons.Rounded.GraphicEq),
    TEXT("Teks", "Text", Icons.Rounded.TextFields),
    OVERLAY("Overlay", "Overlay", Icons.Rounded.Layers),
    ELEMENTS("Elemen", "Elements", Icons.Rounded.AutoAwesome),
    EFFECTS("Efek", "Effects", Icons.Rounded.AutoFixHigh),
    TRANSITION("Transisi", "Transition", Icons.Rounded.SwapHoriz),
    LUT("LUT", "Filter & LUT", Icons.Rounded.Palette),
    ADJUST("Adjust", "Adjust", Icons.Rounded.Tune),
    FORMAT("Format", "Format", Icons.AutoMirrored.Rounded.ViewQuilt)
}

enum class VideoAspectRatio(
    val label: String,
    val widthRatio: Float,
    val heightRatio: Float
) {
    RATIO_9_16("9:16", 9f, 16f),
    RATIO_16_9("16:9", 16f, 9f),
    RATIO_1_1("1:1", 1f, 1f),
    RATIO_4_5("4:5", 4f, 5f);

    val ratio: Float get() = widthRatio / heightRatio
}

enum class CanvasBackgroundMode(val labelId: String, val labelEn: String) {
    BLACK("Hitam", "Black"),
    WHITE("Putih", "White"),
    BLUR("Blur", "Blur"),
    GRADIENT_BLUE("Gradien", "Gradient"),
    CUSTOM_COLOR("Warna", "Color")
}

enum class VideoSpeedCurve(val labelId: String, val labelEn: String, val averageMultiplier: Float) {
    LINEAR("Normal", "Linear", 1.0f),
    MONTAGE("Montase", "Montage", 1.35f),
    HERO("Hero", "Hero", 0.72f),
    BULLET("Peluru", "Bullet", 1.15f),
    JUMP_CUT("Jump Cut", "Jump Cut", 1.55f);

    /** Returns instantaneous playback speed factor at normalized clip progress [0..1]. */
    fun factorAt(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> 1.0f
            MONTAGE -> if (t in 0.25f..0.75f) 1.9f else 0.75f
            HERO -> if (t in 0.35f..0.68f) 0.45f else 1.3f
            BULLET -> if (t in 0.3f..0.55f) 0.35f else 1.85f
            JUMP_CUT -> if ((t * 4f).toInt() % 2 == 0) 2.2f else 0.85f
        }
    }
}

enum class VideoTransitionType(val labelId: String, val labelEn: String) {
    NONE("Tanpa", "None"),
    FADE("Fade", "Fade"),
    SLIDE("Geser", "Slide"),
    ZOOM("Zoom", "Zoom"),
    WIPE("Wipe", "Wipe")
}

enum class VideoEffectType(val labelId: String, val labelEn: String) {
    NONE("Tanpa", "None"),
    GLITCH("Glitch", "Glitch"),
    BLUR("Blur", "Blur"),
    GLOW("Glow", "Glow"),
    LIGHT_LEAK("Light Leak", "Light Leak"),
    RETRO("Retro", "Retro")
}

enum class OverlayBlendMode(val labelId: String, val labelEn: String) {
    NORMAL("Normal", "Normal"),
    SCREEN("Screen", "Screen"),
    MULTIPLY("Multiply", "Multiply"),
    OVERLAY("Overlay", "Overlay"),
    ADD("Add", "Add")
}

enum class OverlayMaskShape(val labelId: String, val labelEn: String) {
    NONE("Tanpa", "None"),
    CIRCLE("Lingkaran", "Circle"),
    ROUNDED("Membulat", "Rounded"),
    LINEAR("Linear", "Linear"),
    OVAL("Oval", "Oval")
}

enum class TextAnimationStyle(val labelId: String, val labelEn: String) {
    NONE("Tanpa", "None"),
    FADE("Fade", "Fade"),
    POP("Pop", "Pop"),
    SLIDE_UP("Geser Naik", "Slide Up"),
    TYPEWRITER("Ketik", "Typewriter")
}

enum class TextTemplatePreset(
    val labelId: String,
    val labelEn: String,
    val defaultTextColor: Int,
    val defaultBgColor: Int,
    val defaultScale: Float,
    val defaultY: Float
) {
    MINIMAL("Minimal", "Minimal", Color.WHITE, Color.TRANSPARENT, 1.0f, 0.50f),
    LOWER_THIRD("Lower Third", "Lower Third", Color.WHITE, Color.argb(210, 14, 21, 48), 0.92f, 0.80f),
    CINEMA_TITLE("Judul Sinema", "Cinema Title", Color.WHITE, Color.argb(90, 0, 0, 0), 1.32f, 0.45f),
    VLOG_STAMP("Vlog Stamp", "Vlog Stamp", Color.argb(255, 14, 21, 48), Color.argb(235, 143, 169, 255), 0.95f, 0.16f),
    SUBTITLE_BOX("Subtitle", "Subtitle", Color.WHITE, Color.argb(190, 10, 14, 28), 0.86f, 0.86f)
}

enum class VideoFontOption(val label: String) {
    PLUS_JAKARTA("Plus Jakarta"),
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono")
}

enum class VideoFrameStyle(val labelId: String, val labelEn: String) {
    NONE("Tanpa", "None"),
    MINIMAL_WHITE("Putih Tipis", "Minimal"),
    POLAROID("Polaroid", "Polaroid"),
    CINEMA_BARS("Sinema 21:9", "Cinema 21:9")
}

enum class AudioTrackKind(val labelId: String, val labelEn: String) {
    MUSIC("Musik", "Music"),
    SFX("SFX", "SFX"),
    VOICE("Suara", "Voice"),
    EXTRACTED("Ekstrak", "Extracted"),
    TTS("TTS", "TTS")
}

enum class VisualOverlayKind(val labelId: String, val labelEn: String) {
    PIP("PiP", "PiP"),
    STICKER("Stiker", "Sticker"),
    PNG("PNG", "PNG")
}

enum class KeyframeTrackProperty(val labelId: String, val labelEn: String) {
    POS_X("Posisi X", "Pos X"),
    POS_Y("Posisi Y", "Pos Y"),
    SCALE("Skala", "Scale"),
    ROTATION("Rotasi", "Rotation"),
    OPACITY("Opasitas", "Opacity"),
    VOLUME("Volume", "Volume")
}

@Immutable
data class KeyframePoint(
    val timeMs: Long,
    val value: Float
)

@Immutable
data class VideoKeyframeSet(
    val posX: List<KeyframePoint> = emptyList(),
    val posY: List<KeyframePoint> = emptyList(),
    val scale: List<KeyframePoint> = emptyList(),
    val rotation: List<KeyframePoint> = emptyList(),
    val opacity: List<KeyframePoint> = emptyList(),
    val volume: List<KeyframePoint> = emptyList()
) {
    val isEmpty: Boolean
        get() = posX.isEmpty() && posY.isEmpty() && scale.isEmpty() &&
            rotation.isEmpty() && opacity.isEmpty() && volume.isEmpty()

    val allTimesMs: List<Long>
        get() = (posX + posY + scale + rotation + opacity + volume).map { it.timeMs }.distinct().sorted()

    fun pointsFor(prop: KeyframeTrackProperty): List<KeyframePoint> = when (prop) {
        KeyframeTrackProperty.POS_X -> posX
        KeyframeTrackProperty.POS_Y -> posY
        KeyframeTrackProperty.SCALE -> scale
        KeyframeTrackProperty.ROTATION -> rotation
        KeyframeTrackProperty.OPACITY -> opacity
        KeyframeTrackProperty.VOLUME -> volume
    }

    fun togglePoint(prop: KeyframeTrackProperty, timeMs: Long, value: Float, toleranceMs: Long = 180L): VideoKeyframeSet {
        val current = pointsFor(prop)
        val existingIdx = current.indexOfFirst { abs(it.timeMs - timeMs) <= toleranceMs }
        val updated = if (existingIdx >= 0) {
            current.filterIndexed { i, _ -> i != existingIdx }
        } else {
            (current + KeyframePoint(timeMs, value)).sortedBy { it.timeMs }
        }
        return when (prop) {
            KeyframeTrackProperty.POS_X -> copy(posX = updated)
            KeyframeTrackProperty.POS_Y -> copy(posY = updated)
            KeyframeTrackProperty.SCALE -> copy(scale = updated)
            KeyframeTrackProperty.ROTATION -> copy(rotation = updated)
            KeyframeTrackProperty.OPACITY -> copy(opacity = updated)
            KeyframeTrackProperty.VOLUME -> copy(volume = updated)
        }
    }

    fun sample(prop: KeyframeTrackProperty, localTimeMs: Long, fallback: Float): Float {
        return sampleKeyframes(pointsFor(prop), localTimeMs, fallback)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("posX", pointsToJson(posX))
        put("posY", pointsToJson(posY))
        put("scale", pointsToJson(scale))
        put("rotation", pointsToJson(rotation))
        put("opacity", pointsToJson(opacity))
        put("volume", pointsToJson(volume))
    }

    companion object {
        fun sampleKeyframes(points: List<KeyframePoint>, timeMs: Long, fallback: Float): Float {
            if (points.isEmpty()) return fallback
            if (points.size == 1) return points.first().value
            val sorted = points.sortedBy { it.timeMs }
            if (timeMs <= sorted.first().timeMs) return sorted.first().value
            if (timeMs >= sorted.last().timeMs) return sorted.last().value
            for (i in 0 until sorted.lastIndex) {
                val a = sorted[i]
                val b = sorted[i + 1]
                if (timeMs in a.timeMs..b.timeMs) {
                    val span = (b.timeMs - a.timeMs).coerceAtLeast(1L)
                    val frac = (timeMs - a.timeMs).toFloat() / span.toFloat()
                    return a.value + (b.value - a.value) * frac
                }
            }
            return fallback
        }

        private fun pointsToJson(points: List<KeyframePoint>): JSONArray = JSONArray().apply {
            points.forEach { pt ->
                put(JSONObject().apply {
                    put("t", pt.timeMs)
                    put("v", pt.value.toDouble())
                })
            }
        }

        private fun pointsFromJson(arr: JSONArray?): List<KeyframePoint> {
            if (arr == null) return emptyList()
            val out = mutableListOf<KeyframePoint>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(KeyframePoint(o.optLong("t", 0L), o.optDouble("v", 0.0).toFloat()))
            }
            return out.sortedBy { it.timeMs }
        }

        fun fromJson(obj: JSONObject?): VideoKeyframeSet {
            if (obj == null) return VideoKeyframeSet()
            return VideoKeyframeSet(
                posX = pointsFromJson(obj.optJSONArray("posX")),
                posY = pointsFromJson(obj.optJSONArray("posY")),
                scale = pointsFromJson(obj.optJSONArray("scale")),
                rotation = pointsFromJson(obj.optJSONArray("rotation")),
                opacity = pointsFromJson(obj.optJSONArray("opacity")),
                volume = pointsFromJson(obj.optJSONArray("volume"))
            )
        }
    }
}

@Immutable
data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val label: String,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val speed: Float = 1.0f,
    val speedCurve: VideoSpeedCurve = VideoSpeedCurve.LINEAR,
    val reversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val freezeImagePath: String? = null,
    val cropRatio: VideoAspectRatio? = null,
    val rotationDeg: Int = 0, // 0, 90, 180, 270
    val mirrorH: Boolean = false,
    val mirrorV: Boolean = false,
    val volume: Float = 1.0f, // 0..2
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val muted: Boolean = false,
    val noiseReduction: Float = 0f,
    val transitionOut: VideoTransitionType = VideoTransitionType.NONE,
    val transitionDurationMs: Long = 450L,
    val effectType: VideoEffectType = VideoEffectType.NONE,
    val effectIntensity: Float = 0.65f,
    val stabilized: Boolean = false,
    val stabilizationStrength: Float = 0.4f,
    val trackingActive: Boolean = false,
    val trackingTargetX: Float = 0.5f,
    val trackingTargetY: Float = 0.5f,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val opacity: Float = 1.0f,
    val bgRemoveEnabled: Boolean = false,
    val bgRemoveStrength: Float = 0.5f,
    val keyframes: VideoKeyframeSet = VideoKeyframeSet()
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(200L)

    val timelineDurationMs: Long
        get() = if (isFreezeFrame) {
            trimmedSourceDurationMs.coerceAtLeast(800L)
        } else {
            val effectiveSpeed = (speed * speedCurve.averageMultiplier).coerceIn(0.25f, 4.0f)
            (trimmedSourceDurationMs / effectiveSpeed).toLong().coerceAtLeast(200L)
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uriString)
        put("label", label)
        put("srcDur", sourceDurationMs)
        put("trimS", trimStartMs)
        put("trimE", trimEndMs)
        put("speed", speed.toDouble())
        put("curve", speedCurve.name)
        put("rev", reversed)
        put("freeze", isFreezeFrame)
        put("freezePath", freezeImagePath ?: "")
        put("crop", cropRatio?.name ?: "")
        put("rot", rotationDeg)
        put("mirH", mirrorH)
        put("mirV", mirrorV)
        put("vol", volume.toDouble())
        put("fIn", fadeInMs)
        put("fOut", fadeOutMs)
        put("muted", muted)
        put("nr", noiseReduction.toDouble())
        put("trans", transitionOut.name)
        put("transDur", transitionDurationMs)
        put("fx", effectType.name)
        put("fxInt", effectIntensity.toDouble())
        put("stab", stabilized)
        put("stabStr", stabilizationStrength.toDouble())
        put("trk", trackingActive)
        put("trkX", trackingTargetX.toDouble())
        put("trkY", trackingTargetY.toDouble())
        put("px", posX.toDouble())
        put("py", posY.toDouble())
        put("sc", scale.toDouble())
        put("op", opacity.toDouble())
        put("bgRm", bgRemoveEnabled)
        put("bgStr", bgRemoveStrength.toDouble())
        put("kf", keyframes.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): VideoClip {
            val srcDur = o.optLong("srcDur", 5000L).coerceAtLeast(500L)
            return VideoClip(
                id = o.optString("id", UUID.randomUUID().toString()),
                uriString = o.optString("uri", ""),
                label = o.optString("label", "Clip"),
                sourceDurationMs = srcDur,
                trimStartMs = o.optLong("trimS", 0L).coerceIn(0L, srcDur),
                trimEndMs = o.optLong("trimE", srcDur).coerceIn(200L, srcDur),
                speed = o.optDouble("speed", 1.0).toFloat().coerceIn(0.25f, 4.0f),
                speedCurve = runCatching { VideoSpeedCurve.valueOf(o.optString("curve")) }.getOrDefault(VideoSpeedCurve.LINEAR),
                reversed = o.optBoolean("rev", false),
                isFreezeFrame = o.optBoolean("freeze", false),
                freezeImagePath = o.optString("freezePath").takeIf { it.isNotBlank() },
                cropRatio = o.optString("crop").takeIf { it.isNotBlank() }?.let { name ->
                    runCatching { VideoAspectRatio.valueOf(name) }.getOrNull()
                },
                rotationDeg = o.optInt("rot", 0),
                mirrorH = o.optBoolean("mirH", false),
                mirrorV = o.optBoolean("mirV", false),
                volume = o.optDouble("vol", 1.0).toFloat().coerceIn(0f, 2f),
                fadeInMs = o.optLong("fIn", 0L),
                fadeOutMs = o.optLong("fOut", 0L),
                muted = o.optBoolean("muted", false),
                noiseReduction = o.optDouble("nr", 0.0).toFloat(),
                transitionOut = runCatching { VideoTransitionType.valueOf(o.optString("trans")) }.getOrDefault(VideoTransitionType.NONE),
                transitionDurationMs = o.optLong("transDur", 450L),
                effectType = runCatching { VideoEffectType.valueOf(o.optString("fx")) }.getOrDefault(VideoEffectType.NONE),
                effectIntensity = o.optDouble("fxInt", 0.65).toFloat(),
                stabilized = o.optBoolean("stab", false),
                stabilizationStrength = o.optDouble("stabStr", 0.4).toFloat(),
                trackingActive = o.optBoolean("trk", false),
                trackingTargetX = o.optDouble("trkX", 0.5).toFloat(),
                trackingTargetY = o.optDouble("trkY", 0.5).toFloat(),
                posX = o.optDouble("px", 0.5).toFloat(),
                posY = o.optDouble("py", 0.5).toFloat(),
                scale = o.optDouble("sc", 1.0).toFloat(),
                opacity = o.optDouble("op", 1.0).toFloat(),
                bgRemoveEnabled = o.optBoolean("bgRm", false),
                bgRemoveStrength = o.optDouble("bgStr", 0.5).toFloat(),
                keyframes = VideoKeyframeSet.fromJson(o.optJSONObject("kf"))
            )
        }
    }
}

@Immutable
data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val label: String,
    val kind: AudioTrackKind,
    val startMs: Long = 0L,
    val durationMs: Long = 5000L,
    val volume: Float = 1.0f, // 0..2
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val noiseReduction: Float = 0f,
    val muted: Boolean = false,
    val waveformBars: List<Float> = emptyList()
) {
    val endMs: Long get() = startMs + durationMs.coerceAtLeast(250L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uriString)
        put("label", label)
        put("kind", kind.name)
        put("start", startMs)
        put("dur", durationMs)
        put("vol", volume.toDouble())
        put("fIn", fadeInMs)
        put("fOut", fadeOutMs)
        put("nr", noiseReduction.toDouble())
        put("muted", muted)
        put("wf", JSONArray().apply { waveformBars.take(40).forEach { put(it.toDouble()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): AudioTrackItem {
            val wfArr = o.optJSONArray("wf")
            val wf = if (wfArr != null) List(wfArr.length()) { wfArr.optDouble(it, 0.3).toFloat() } else emptyList()
            return AudioTrackItem(
                id = o.optString("id", UUID.randomUUID().toString()),
                uriString = o.optString("uri", ""),
                label = o.optString("label", "Audio"),
                kind = runCatching { AudioTrackKind.valueOf(o.optString("kind")) }.getOrDefault(AudioTrackKind.MUSIC),
                startMs = o.optLong("start", 0L),
                durationMs = o.optLong("dur", 5000L),
                volume = o.optDouble("vol", 1.0).toFloat(),
                fadeInMs = o.optLong("fIn", 0L),
                fadeOutMs = o.optLong("fOut", 0L),
                noiseReduction = o.optDouble("nr", 0.0).toFloat(),
                muted = o.optBoolean("muted", false),
                waveformBars = wf
            )
        }
    }
}

@Immutable
data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 3500L,
    val template: TextTemplatePreset = TextTemplatePreset.MINIMAL,
    val font: VideoFontOption = VideoFontOption.PLUS_JAKARTA,
    val animation: TextAnimationStyle = TextAnimationStyle.FADE,
    val colorArgb: Int = Color.WHITE,
    val bgColorArgb: Int = Color.TRANSPARENT,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val isSubtitle: Boolean = false,
    val keyframes: VideoKeyframeSet = VideoKeyframeSet()
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(300L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("start", startMs)
        put("end", endMs)
        put("tpl", template.name)
        put("font", font.name)
        put("anim", animation.name)
        put("fg", colorArgb)
        put("bg", bgColorArgb)
        put("px", posX.toDouble())
        put("py", posY.toDouble())
        put("sc", scale.toDouble())
        put("rot", rotationDeg.toDouble())
        put("op", opacity.toDouble())
        put("sub", isSubtitle)
        put("kf", keyframes.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): TextOverlayItem = TextOverlayItem(
            id = o.optString("id", UUID.randomUUID().toString()),
            text = o.optString("text", "Judul"),
            startMs = o.optLong("start", 0L),
            endMs = o.optLong("end", 3500L),
            template = runCatching { TextTemplatePreset.valueOf(o.optString("tpl")) }.getOrDefault(TextTemplatePreset.MINIMAL),
            font = runCatching { VideoFontOption.valueOf(o.optString("font")) }.getOrDefault(VideoFontOption.PLUS_JAKARTA),
            animation = runCatching { TextAnimationStyle.valueOf(o.optString("anim")) }.getOrDefault(TextAnimationStyle.FADE),
            colorArgb = o.optInt("fg", Color.WHITE),
            bgColorArgb = o.optInt("bg", Color.TRANSPARENT),
            posX = o.optDouble("px", 0.5).toFloat(),
            posY = o.optDouble("py", 0.5).toFloat(),
            scale = o.optDouble("sc", 1.0).toFloat(),
            rotationDeg = o.optDouble("rot", 0.0).toFloat(),
            opacity = o.optDouble("op", 1.0).toFloat(),
            isSubtitle = o.optBoolean("sub", false),
            keyframes = VideoKeyframeSet.fromJson(o.optJSONObject("kf"))
        )
    }
}

@Immutable
data class VisualOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String? = null,
    val label: String,
    val kind: VisualOverlayKind,
    val stickerCode: String? = null,
    val colorArgb: Int = 0xFF3D6BFF.toInt(),
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val blendMode: OverlayBlendMode = OverlayBlendMode.NORMAL,
    val maskShape: OverlayMaskShape = OverlayMaskShape.NONE,
    val opacity: Float = 1.0f,
    val chromaKeyEnabled: Boolean = false,
    val chromaColorArgb: Int = 0xFF00B140.toInt(),
    val chromaSimilarity: Float = 0.35f,
    val chromaFeather: Float = 0.18f,
    val bgRemoveEnabled: Boolean = false,
    val bgRemoveStrength: Float = 0.45f,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 0.55f,
    val rotationDeg: Float = 0f,
    val keyframes: VideoKeyframeSet = VideoKeyframeSet()
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(300L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uriString ?: "")
        put("label", label)
        put("kind", kind.name)
        put("stk", stickerCode ?: "")
        put("col", colorArgb)
        put("start", startMs)
        put("end", endMs)
        put("blend", blendMode.name)
        put("mask", maskShape.name)
        put("op", opacity.toDouble())
        put("ck", chromaKeyEnabled)
        put("ckCol", chromaColorArgb)
        put("ckSim", chromaSimilarity.toDouble())
        put("ckFea", chromaFeather.toDouble())
        put("bgRm", bgRemoveEnabled)
        put("bgStr", bgRemoveStrength.toDouble())
        put("px", posX.toDouble())
        put("py", posY.toDouble())
        put("sc", scale.toDouble())
        put("rot", rotationDeg.toDouble())
        put("kf", keyframes.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): VisualOverlayItem = VisualOverlayItem(
            id = o.optString("id", UUID.randomUUID().toString()),
            uriString = o.optString("uri").takeIf { it.isNotBlank() },
            label = o.optString("label", "Overlay"),
            kind = runCatching { VisualOverlayKind.valueOf(o.optString("kind")) }.getOrDefault(VisualOverlayKind.STICKER),
            stickerCode = o.optString("stk").takeIf { it.isNotBlank() },
            colorArgb = o.optInt("col", 0xFF3D6BFF.toInt()),
            startMs = o.optLong("start", 0L),
            endMs = o.optLong("end", 4000L),
            blendMode = runCatching { OverlayBlendMode.valueOf(o.optString("blend")) }.getOrDefault(OverlayBlendMode.NORMAL),
            maskShape = runCatching { OverlayMaskShape.valueOf(o.optString("mask")) }.getOrDefault(OverlayMaskShape.NONE),
            opacity = o.optDouble("op", 1.0).toFloat(),
            chromaKeyEnabled = o.optBoolean("ck", false),
            chromaColorArgb = o.optInt("ckCol", 0xFF00B140.toInt()),
            chromaSimilarity = o.optDouble("ckSim", 0.35).toFloat(),
            chromaFeather = o.optDouble("ckFea", 0.18).toFloat(),
            bgRemoveEnabled = o.optBoolean("bgRm", false),
            bgRemoveStrength = o.optDouble("bgStr", 0.45).toFloat(),
            posX = o.optDouble("px", 0.5).toFloat(),
            posY = o.optDouble("py", 0.5).toFloat(),
            scale = o.optDouble("sc", 0.55).toFloat(),
            rotationDeg = o.optDouble("rot", 0.0).toFloat(),
            keyframes = VideoKeyframeSet.fromJson(o.optJSONObject("kf"))
        )
    }
}

@Immutable
data class VideoBeatMarker(
    val timeMs: Long,
    val label: String = "Beat"
)

enum class VideoExportResolution(
    val label: String,
    val shortSidePx: Int,
    val defaultBitrateMbps: Float
) {
    RES_480P("480p", 480, 2.5f),
    RES_720P("720p", 720, 5.5f),
    RES_1080P("1080p", 1080, 12.0f),
    RES_4K("4K", 2160, 32.0f)
}

enum class VideoCodecOption(val label: String, val mimeType: String, val sizeMultiplier: Float) {
    H264("H.264", "video/avc", 1.0f),
    HEVC("HEVC", "video/hevc", 0.68f)
}

@Immutable
data class VideoExportConfig(
    val resolution: VideoExportResolution = VideoExportResolution.RES_1080P,
    val fps: Int = 30,
    val codec: VideoCodecOption = VideoCodecOption.H264,
    val bitrateMbps: Float = 12.0f
) {
    /** Rough size estimate in MB including 192 kbps stereo audio. */
    fun estimateSizeMb(durationMs: Long): Float {
        val sec = (durationMs / 1000f).coerceAtLeast(0.5f)
        val effectiveVideoMbps = bitrateMbps * codec.sizeMultiplier * (fps / 30f).coerceIn(0.8f, 1.5f)
        val totalMbps = effectiveVideoMbps + 0.192f
        return ((totalMbps / 8f) * sec).coerceAtLeast(0.2f)
    }
}

enum class VideoProjectTemplate(
    val labelId: String,
    val labelEn: String,
    val aspectRatio: VideoAspectRatio,
    val transition: VideoTransitionType,
    val effect: VideoEffectType,
    val speedCurve: VideoSpeedCurve,
    val titleTextId: String,
    val titleTextEn: String,
    val frameStyle: VideoFrameStyle
) {
    CINEMATIC_REEL(
        "Cinematic Reel", "Cinematic Reel",
        VideoAspectRatio.RATIO_9_16, VideoTransitionType.FADE,
        VideoEffectType.GLOW, VideoSpeedCurve.HERO,
        "SINEMA HARI INI", "DAILY CINEMA", VideoFrameStyle.CINEMA_BARS
    ),
    TRAVEL_MONTAGE(
        "Montase Liburan", "Travel Montage",
        VideoAspectRatio.RATIO_16_9, VideoTransitionType.ZOOM,
        VideoEffectType.LIGHT_LEAK, VideoSpeedCurve.MONTAGE,
        "JEJAK PERJALANAN", "TRAVEL NOTES", VideoFrameStyle.NONE
    ),
    MINIMAL_VLOG(
        "Vlog Minimal", "Minimal Vlog",
        VideoAspectRatio.RATIO_9_16, VideoTransitionType.SLIDE,
        VideoEffectType.NONE, VideoSpeedCurve.LINEAR,
        "CATATAN HARIAN", "DAILY VLOG", VideoFrameStyle.MINIMAL_WHITE
    ),
    RETRO_STORY(
        "Cerita Retro", "Retro Story",
        VideoAspectRatio.RATIO_4_5, VideoTransitionType.WIPE,
        VideoEffectType.RETRO, VideoSpeedCurve.LINEAR,
        "NOSTALGIA 90-AN", "RETRO MEMORY", VideoFrameStyle.POLAROID
    )
}

@Immutable
data class VideoProjectState(
    val projectId: String = "draft_main",
    val name: String = "LutStudio Video",
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.RATIO_9_16,
    val bgMode: CanvasBackgroundMode = CanvasBackgroundMode.BLACK,
    val bgColorArgb: Int = 0xFF0E1530.toInt(),
    val frameStyle: VideoFrameStyle = VideoFrameStyle.NONE,
    val clips: List<VideoClip> = emptyList(),
    val audioItems: List<AudioTrackItem> = emptyList(),
    val textItems: List<TextOverlayItem> = emptyList(),
    val overlayItems: List<VisualOverlayItem> = emptyList(),
    val beatMarkers: List<VideoBeatMarker> = emptyList(),
    val selectedLutId: String? = null,
    val lutIntensity: Float = 80f,
    val skinToneProtection: Float = 0f,
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val selectedClipId: String? = null,
    val selectedTextId: String? = null,
    val selectedOverlayId: String? = null,
    val selectedAudioId: String? = null,
    val snapEnabled: Boolean = true,
    val proxyModeEnabled: Boolean = true
) {
    val totalDurationMs: Long
        get() = max(
            clips.sumOf { it.timelineDurationMs },
            max(
                audioItems.maxOfOrNull { it.endMs } ?: 0L,
                max(textItems.maxOfOrNull { it.endMs } ?: 0L, overlayItems.maxOfOrNull { it.endMs } ?: 0L)
            )
        )

    val videoDurationMs: Long
        get() = clips.sumOf { it.timelineDurationMs }

    /** Returns the clip index, clip, and start timeline offset for [timeMs]. */
    fun clipAtTime(timeMs: Long): Triple<Int, VideoClip, Long>? {
        if (clips.isEmpty()) return null
        var cursor = 0L
        clips.forEachIndexed { index, clip ->
            val end = cursor + clip.timelineDurationMs
            if (timeMs < end || index == clips.lastIndex) {
                return Triple(index, clip, cursor)
            }
            cursor = end
        }
        return null
    }

    fun clipStartMs(clipId: String): Long {
        var cursor = 0L
        clips.forEach { clip ->
            if (clip.id == clipId) return cursor
            cursor += clip.timelineDurationMs
        }
        return 0L
    }

    fun selectedClip(): VideoClip? = clips.find { it.id == selectedClipId } ?: clips.firstOrNull()

    fun snapTargetsMs(currentPlayheadMs: Long? = null): List<Long> {
        val pts = mutableListOf(0L)
        if (currentPlayheadMs != null) pts.add(currentPlayheadMs)
        var cursor = 0L
        clips.forEach {
            pts.add(cursor)
            cursor += it.timelineDurationMs
            pts.add(cursor)
        }
        beatMarkers.forEach { pts.add(it.timeMs) }
        return pts.distinct().sorted()
    }

    fun snapTime(rawMs: Long, thresholdMs: Long = 160L, excludeMs: Long? = null): Long {
        if (!snapEnabled) return rawMs.coerceAtLeast(0L)
        val targets = snapTargetsMs(currentPlayheadMs = null).filter { excludeMs == null || abs(it - excludeMs) > 5L }
        val hit = targets.minByOrNull { abs(it - rawMs) }
        return if (hit != null && abs(hit - rawMs) <= thresholdMs) hit else rawMs.coerceAtLeast(0L)
    }

    fun toJson(): String = JSONObject().apply {
        put("id", projectId)
        put("name", name)
        put("ratio", aspectRatio.name)
        put("bgMode", bgMode.name)
        put("bgCol", bgColorArgb)
        put("frame", frameStyle.name)
        put("lutId", selectedLutId ?: "")
        put("lutInt", lutIntensity.toDouble())
        put("skin", skinToneProtection.toDouble())
        put("adj", adjustments.toJson())
        put("snap", snapEnabled)
        put("proxy", proxyModeEnabled)
        put("clips", JSONArray().apply { clips.forEach { put(it.toJson()) } })
        put("audio", JSONArray().apply { audioItems.forEach { put(it.toJson()) } })
        put("texts", JSONArray().apply { textItems.forEach { put(it.toJson()) } })
        put("overlays", JSONArray().apply { overlayItems.forEach { put(it.toJson()) } })
        put("beats", JSONArray().apply {
            beatMarkers.forEach { b ->
                put(JSONObject().apply {
                    put("t", b.timeMs)
                    put("l", b.label)
                })
            }
        })
    }.toString()

    companion object {
        fun fromJson(raw: String): VideoProjectState? = runCatching {
            val o = JSONObject(raw)
            val clipsArr = o.optJSONArray("clips") ?: JSONArray()
            val clips = List(clipsArr.length()) { VideoClip.fromJson(clipsArr.getJSONObject(it)) }
                .filter { it.uriString.isNotBlank() }
            val audioArr = o.optJSONArray("audio") ?: JSONArray()
            val audio = List(audioArr.length()) { AudioTrackItem.fromJson(audioArr.getJSONObject(it)) }
            val textArr = o.optJSONArray("texts") ?: JSONArray()
            val texts = List(textArr.length()) { TextOverlayItem.fromJson(textArr.getJSONObject(it)) }
            val ovArr = o.optJSONArray("overlays") ?: JSONArray()
            val overlays = List(ovArr.length()) { VisualOverlayItem.fromJson(ovArr.getJSONObject(it)) }
            val beatsArr = o.optJSONArray("beats") ?: JSONArray()
            val beats = List(beatsArr.length()) {
                val b = beatsArr.getJSONObject(it)
                VideoBeatMarker(b.optLong("t", 0L), b.optString("l", "Beat"))
            }
            val adjJson = o.optString("adj")
            VideoProjectState(
                projectId = o.optString("id", "draft_main"),
                name = o.optString("name", "LutStudio Video"),
                aspectRatio = runCatching { VideoAspectRatio.valueOf(o.optString("ratio")) }.getOrDefault(VideoAspectRatio.RATIO_9_16),
                bgMode = runCatching { CanvasBackgroundMode.valueOf(o.optString("bgMode")) }.getOrDefault(CanvasBackgroundMode.BLACK),
                bgColorArgb = o.optInt("bgCol", 0xFF0E1530.toInt()),
                frameStyle = runCatching { VideoFrameStyle.valueOf(o.optString("frame")) }.getOrDefault(VideoFrameStyle.NONE),
                clips = clips,
                audioItems = audio,
                textItems = texts,
                overlayItems = overlays,
                beatMarkers = beats,
                selectedLutId = o.optString("lutId").takeIf { it.isNotBlank() },
                lutIntensity = o.optDouble("lutInt", 80.0).toFloat(),
                skinToneProtection = o.optDouble("skin", 0.0).toFloat(),
                adjustments = if (adjJson.isNotBlank()) PhotoAdjustments.fromJson(adjJson) else PhotoAdjustments(),
                selectedClipId = clips.firstOrNull()?.id,
                snapEnabled = o.optBoolean("snap", true),
                proxyModeEnabled = o.optBoolean("proxy", true)
            )
        }.getOrNull()
    }
}

fun formatMsToTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val m = totalSec / 60L
    val s = totalSec % 60L
    val tenths = (safe % 1000L) / 100L
    return if (m >= 60L) {
        val h = m / 60L
        String.format("%d:%02d:%02d", h, m % 60L, s)
    } else {
        String.format("%02d:%02d.%d", m, s, tenths)
    }
}

/** Built-in original geometric/typographic LutStudio stickers (100% original, zero copyrighted assets). */
data class OriginalStickerPreset(val code: String, val labelId: String, val labelEn: String, val colorArgb: Int)

val OriginalStickerPresets: List<OriginalStickerPreset> = listOf(
    OriginalStickerPreset("REC", "REC ●", "REC ●", 0xFFEF4444.toInt()),
    OriginalStickerPreset("4K", "4K PRO", "4K PRO", 0xFF3D6BFF.toInt()),
    OriginalStickerPreset("NEW", "BARU", "NEW", 0xFF10B981.toInt()),
    OriginalStickerPreset("LUT", "LUT GRADE", "LUT GRADE", 0xFF6366F1.toInt()),
    OriginalStickerPreset("LIVE", "LIVE", "LIVE", 0xFFF59E0B.toInt()),
    OriginalStickerPreset("CINE", "24 FPS", "24 FPS", 0xFF0E1530.toInt())
)
