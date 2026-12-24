package com.example.data.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.domain.video.VideoBeatMarker
import com.example.domain.video.VideoCodecOption
import com.example.domain.video.VideoExportResolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hardware/encoder capabilities detected via MediaCodecList before exposing 4K / HEVC / 60fps.
 */
data class DeviceVideoCapabilities(
    val supportsH264: Boolean,
    val supportsHevc: Boolean,
    val supports4kH264: Boolean,
    val supports4kHevc: Boolean,
    val supports60fps1080p: Boolean,
    val maxWidth: Int,
    val maxHeight: Int
) {
    fun isResolutionSupported(res: VideoExportResolution, codec: VideoCodecOption): Boolean {
        return when (res) {
            VideoExportResolution.RES_480P,
            VideoExportResolution.RES_720P -> true
            VideoExportResolution.RES_1080P -> max(maxWidth, maxHeight) >= 1920 || min(maxWidth, maxHeight) >= 1080
            VideoExportResolution.RES_4K -> if (codec == VideoCodecOption.HEVC) supports4kHevc else supports4kH264
        }
    }
}

object VideoCapabilityProbe {
    fun probe(): DeviceVideoCapabilities {
        var h264 = false
        var hevc = false
        var h2644k = false
        var hevc4k = false
        var fps60 = false
        var bestW = 1920
        var bestH = 1080
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            for (info in list) {
                if (!info.isEncoder) continue
                for (type in info.supportedTypes) {
                    val caps = runCatching { info.getCapabilitiesForType(type)?.videoCapabilities }.getOrNull() ?: continue
                    val wMax = caps.supportedWidths.upper
                    val hMax = caps.supportedHeights.upper
                    if (wMax > bestW) bestW = wMax
                    if (hMax > bestH) bestH = hMax
                    if (type.equals("video/avc", ignoreCase = true)) {
                        h264 = true
                        if (runCatching { caps.isSizeSupported(3840, 2160) || caps.isSizeSupported(2160, 3840) }.getOrDefault(false)) {
                            h2644k = true
                        }
                        if (runCatching { caps.areSizeAndRateSupported(1920, 1080, 60.0) || caps.areSizeAndRateSupported(1080, 1920, 60.0) }.getOrDefault(false)) {
                            fps60 = true
                        }
                    } else if (type.equals("video/hevc", ignoreCase = true)) {
                        hevc = true
                        if (runCatching { caps.isSizeSupported(3840, 2160) || caps.isSizeSupported(2160, 3840) }.getOrDefault(false)) {
                            hevc4k = true
                        }
                        if (runCatching { caps.areSizeAndRateSupported(1920, 1080, 60.0) || caps.areSizeAndRateSupported(1080, 1920, 60.0) }.getOrDefault(false)) {
                            fps60 = true
                        }
                    }
                }
            }
        }
        return DeviceVideoCapabilities(
            supportsH264 = h264 || true,
            supportsHevc = hevc,
            supports4kH264 = h2644k,
            supports4kHevc = hevc4k,
            supports60fps1080p = fps60,
            maxWidth = bestW,
            maxHeight = bestH
        )
    }
}

data class VideoClipMeta(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDeg: Int,
    val displayName: String
)

object VideoMetadataHelper {
    suspend fun readMeta(context: Context, uri: Uri): VideoClipMeta = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val rawName = uri.lastPathSegment?.substringAfterLast('/')?.take(26) ?: "Clip"
            VideoClipMeta(dur.coerceAtLeast(500L), w, h, rot, rawName)
        } catch (_: Exception) {
            VideoClipMeta(5000L, 1080, 1920, 0, uri.lastPathSegment?.take(22) ?: "Clip")
        } finally {
            runCatching { mmr.release() }
        }
    }

    /** Extracts lightweight downsampled filmstrip frames for timeline & Film Strip LUT previews. */
    suspend fun extractThumbnails(
        context: Context,
        uri: Uri,
        durationMs: Long,
        count: Int = 8,
        targetHeightPx: Int = 112
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Bitmap>()
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val safeDur = durationMs.coerceAtLeast(500L)
            val n = count.coerceIn(1, 14)
            for (i in 0 until n) {
                val frac = if (n == 1) 0.1f else i.toFloat() / (n - 1).toFloat()
                val timeUs = (safeDur * frac * 1000f).toLong().coerceIn(0L, safeDur * 1000L)
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    mmr.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetHeightPx * 2, targetHeightPx)
                } else {
                    mmr.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                        val ratio = raw.width.toFloat() / raw.height.coerceAtLeast(1)
                        val tw = (targetHeightPx * ratio).toInt().coerceAtLeast(32)
                        Bitmap.createScaledBitmap(raw, tw, targetHeightPx, true).also {
                            if (it !== raw) raw.recycle()
                        }
                    }
                }
                if (frame != null) out.add(frame)
            }
        } catch (_: Exception) {
            // Return whatever frames were extracted
        } finally {
            runCatching { mmr.release() }
        }
        out
    }

    /** Saves a single freeze-frame PNG to app cache for Freeze Frame timeline clips. */
    suspend fun captureFreezeFrame(context: Context, uri: Uri, timeMs: Long): File? = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val bmp = mmr.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "freeze_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
            bmp.recycle()
            file
        } catch (_: Exception) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    /** Detects visual scene cuts asynchronously by measuring frame brightness jumps. */
    suspend fun detectAutoCutPoints(context: Context, uri: Uri, durationMs: Long): List<Long> = withContext(Dispatchers.IO) {
        val cuts = mutableListOf<Long>()
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val samples = 12
            var prevLum = -1f
            for (i in 1 until samples) {
                val tMs = (durationMs * i) / samples
                val frame = mmr.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val tiny = Bitmap.createScaledBitmap(frame, 16, 16, true)
                var sum = 0f
                for (y in 0 until 16) {
                    for (x in 0 until 16) {
                        val p = tiny.getPixel(x, y)
                        sum += 0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)
                    }
                }
                val meanLum = sum / 256f
                if (prevLum >= 0f && abs(meanLum - prevLum) > 22f) {
                    cuts.add(tMs)
                }
                prevLum = meanLum
                if (tiny !== frame) tiny.recycle()
                frame.recycle()
            }
            if (cuts.isEmpty() && durationMs >= 3200L) {
                // Fallback rhythmic cut suggestions for smooth montage editing
                val step = (durationMs / 3L).coerceAtLeast(1200L)
                var t = step
                while (t < durationMs - 600L) {
                    cuts.add(t)
                    t += step
                }
            }
        } catch (_: Exception) {
            if (durationMs >= 3200L) cuts.add(durationMs / 2L)
        } finally {
            runCatching { mmr.release() }
        }
        cuts
    }
}

enum class SfxPreset(val labelId: String, val labelEn: String, val durationMs: Long) {
    WHOOSH("Whoosh", "Whoosh", 650L),
    POP("Pop", "Pop", 260L),
    SHUTTER("Shutter", "Shutter", 320L),
    RISE("Rise", "Rise", 1400L),
    CLICK("Klik", "Click", 180L)
}

object VideoAudioToolbox {

    /** Reads local audio track duration in ms safely. */
    suspend fun readAudioDurationMs(context: Context, uri: Uri): Long = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L).coerceAtLeast(300L)
        } catch (_: Exception) {
            5000L
        } finally {
            runCatching { mmr.release() }
        }
    }

    /** Generates a clean waveform envelope (28 bars in 0.15..1.0) deterministically per clip label/duration. */
    fun buildWaveformBars(seedKey: String, barCount: Int = 28): List<Float> {
        val seed = seedKey.hashCode()
        return List(barCount) { idx ->
            val phase = idx * 0.48 + (seed and 0xFF) * 0.05
            val env = sin(idx.toFloat() / barCount * PI).toFloat().coerceIn(0.25f, 1f)
            val wave = (abs(sin(phase)).toFloat() * 0.65f + abs(sin(phase * 1.9 + 1.2)).toFloat() * 0.35f)
            (0.18f + wave * env * 0.82f).coerceIn(0.18f, 1.0f)
        }
    }

    /** Extracts the raw audio track from a video URI into an M4A file using MediaExtractor + MediaMuxer. */
    suspend fun extractAudioToM4a(context: Context, videoUri: Uri): File? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return@withContext null
            extractor.selectTrack(audioTrackIndex)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, "extracted_audio_${System.currentTimeMillis()}.m4a")
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(format)
            muxer.start()
            val buf = ByteBuffer.allocate(256 * 1024)
            val info = android.media.MediaCodec.BufferInfo()
            while (true) {
                val sampleSize = extractor.readSampleData(buf, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrack, buf, info)
                extractor.advance()
            }
            outFile
        } catch (_: Exception) {
            null
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    /** Synthesizes original, 100% royalty-free procedural WAV sound effects on-device. */
    suspend fun synthesizeSfxWav(context: Context, preset: SfxPreset): File = withContext(Dispatchers.IO) {
        val sampleRate = 22050
        val totalSamples = ((preset.durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(1000)
        val pcm = ShortArray(totalSamples)
        var noiseState = 1337L
        fun nextNoise(): Float {
            noiseState = (noiseState * 1103515245L + 12345L) and 0x7FFFFFFFL
            return (noiseState.toFloat() / 0x7FFFFFFFL.toFloat()) * 2f - 1f
        }
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / totalSamples
            val sample = when (preset) {
                SfxPreset.WHOOSH -> {
                    val env = sin(p * PI).toFloat()
                    (nextNoise() * 0.45f + sin(2.0 * PI * (180 + p * 420) * t).toFloat() * 0.25f) * env
                }
                SfxPreset.POP -> {
                    val env = exp(-p * 11.0).toFloat()
                    val freq = 260f + 560f * exp(-p * 8.0).toFloat()
                    sin(2.0 * PI * freq * t).toFloat() * env * 0.85f
                }
                SfxPreset.SHUTTER -> {
                    val burst = if (p < 0.16f || (p in 0.34f..0.46f)) 1f else 0f
                    nextNoise() * burst * 0.72f
                }
                SfxPreset.RISE -> {
                    val env = p * (1f - (p * p * 0.3f))
                    val freq = 190f + p * p * 780f
                    (sin(2.0 * PI * freq * t).toFloat() * 0.6f + nextNoise() * 0.12f) * env
                }
                SfxPreset.CLICK -> {
                    val env = exp(-p * 24.0).toFloat()
                    sin(2.0 * PI * 1100.0 * t).toFloat() * env * 0.8f
                }
            }
            pcm[i] = (sample.coerceIn(-1f, 1f) * 30000f).toInt().toShort()
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "sfx_${preset.name.lowercase()}_${System.currentTimeMillis()}.wav")
        writeWav(file, sampleRate, pcm)
        file
    }

    private fun writeWav(file: File, sampleRate: Int, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray())
            putInt(dataSize)
        }
        FileOutputStream(file).use { out ->
            out.write(header.array())
            val buf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { buf.putShort(it) }
            out.write(buf.array())
        }
    }

    /** Detects beat marker positions from an audio clip's waveform energy peaks. */
    fun detectBeatMarkersFromWaveform(startMs: Long, durationMs: Long, waveform: List<Float>): List<VideoBeatMarker> {
        if (waveform.isEmpty() || durationMs < 600L) return emptyList()
        val avg = waveform.average().toFloat()
        val markers = mutableListOf<VideoBeatMarker>()
        val minSpacingMs = 380L
        var lastT = -minSpacingMs
        waveform.forEachIndexed { idx, v ->
            val tMs = startMs + (durationMs * idx) / waveform.size.coerceAtLeast(1)
            if (v >= avg * 1.12f && (tMs - lastT) >= minSpacingMs) {
                markers.add(VideoBeatMarker(tMs, "Beat ${markers.size + 1}"))
                lastT = tMs
            }
        }
        if (markers.isEmpty()) {
            var t = startMs + 500L
            var c = 1
            while (t < startMs + durationMs - 300L && c <= 12) {
                markers.add(VideoBeatMarker(t, "Beat $c"))
                t += 750L
                c++
            }
        }
        return markers
    }

    /** On-device Android Text-to-Speech synthesis to WAV file (no cloud upload required). */
    suspend fun synthesizeTtsToWav(context: Context, text: String, isIndonesian: Boolean): File? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "tts_${System.currentTimeMillis()}.wav")
        return suspendCancellableCoroutine { cont ->
            var ttsRef: TextToSpeech? = null
            ttsRef = TextToSpeech(context.applicationContext) { status ->
                val tts = ttsRef
                if (status != TextToSpeech.SUCCESS || tts == null) {
                    runCatching { tts?.shutdown() }
                    if (cont.isActive) cont.resume(null)
                    return@TextToSpeech
                }
                val targetLocale = if (isIndonesian) Locale("id", "ID") else Locale.US
                tts.language = targetLocale
                val uttId = "lut_tts_${System.currentTimeMillis()}"
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        runCatching { tts.shutdown() }
                        if (cont.isActive) cont.resume(if (outFile.exists() && outFile.length() > 100L) outFile else null)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        runCatching { tts.shutdown() }
                        if (cont.isActive) cont.resume(null)
                    }
                })
                val res = tts.synthesizeToFile(clean, null, outFile, uttId)
                if (res != TextToSpeech.SUCCESS) {
                    runCatching { tts.shutdown() }
                    if (cont.isActive) cont.resume(null)
                }
            }
            cont.invokeOnCancellation {
                runCatching { ttsRef?.stop() }
                runCatching { ttsRef?.shutdown() }
            }
        }
    }
}

class VoiceRecorderHelper {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun start(context: Context): File? {
        stop()
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128000)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outputFile = file
            file
        }.getOrNull()
    }

    fun stop(): File? {
        val file = outputFile
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        return file?.takeIf { it.exists() && it.length() > 128L }
    }
}
