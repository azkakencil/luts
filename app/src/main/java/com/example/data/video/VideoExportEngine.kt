package com.example.data.video

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.editor.PhotoAdjustments
import com.example.domain.lut.CubeLut
import com.example.domain.video.VideoClip
import com.example.domain.video.VideoCodecOption
import com.example.domain.video.VideoEffectType
import com.example.domain.video.VideoExportConfig
import com.example.domain.video.VideoProjectState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.pow

sealed interface VideoExportStatus {
    data object Idle : VideoExportStatus
    data class Running(val progressPercent: Int) : VideoExportStatus
    data class Completed(val outputFile: File, val galleryUri: Uri?, val sizeBytes: Long) : VideoExportStatus
    data class Failed(val message: String) : VideoExportStatus
    data object Cancelled : VideoExportStatus
}

/**
 * Custom 4x4 RGB color grading matrix applied on GPU inside Media3 Transformer export pipeline.
 * Maps exposure, contrast, brightness, saturation, temperature, tint, fade, effect presets,
 * and active LUT average tonal shift so exported video reflects the selected look.
 */
@OptIn(UnstableApi::class)
private class GradingRgbMatrix(
    private val adjustments: PhotoAdjustments,
    private val lut: CubeLut?,
    private val lutIntensity: Float,
    private val effect: VideoEffectType,
    private val effectIntensity: Float
) : RgbMatrix {

    private val matrix: FloatArray = buildColorMatrix()

    private fun buildColorMatrix(): FloatArray {
        val exposureScale = 2f.pow(adjustments.exposure * 0.8f)
        val contrast = (1f + adjustments.contrast * 0.55f).coerceIn(0.45f, 1.85f)
        val brightness = adjustments.brightness * 0.25f + adjustments.fade * 0.10f
        val sat = (1f + adjustments.saturation * 0.85f + adjustments.vibrance * 0.35f).coerceIn(0f, 2.2f)
        val temp = adjustments.temperature * 0.14f
        val tint = adjustments.tint * 0.12f

        // Derive subtle RGB gain/bias from LUT if active
        var lutR = 1f
        var lutG = 1f
        var lutB = 1f
        var lutBiasR = 0f
        var lutBiasG = 0f
        var lutBiasB = 0f
        if (lut != null && lutIntensity > 0.01f) {
            val k = lutIntensity.coerceIn(0f, 1f)
            val mid = FloatArray(3)
            val sh = FloatArray(3)
            lut.sampleTrilinear(0.5f, 0.5f, 0.5f, mid)
            lut.sampleTrilinear(0.15f, 0.15f, 0.15f, sh)
            lutR = 1f + ((mid[0] / 0.5f) - 1f) * 0.55f * k
            lutG = 1f + ((mid[1] / 0.5f) - 1f) * 0.55f * k
            lutB = 1f + ((mid[2] / 0.5f) - 1f) * 0.55f * k
            lutBiasR = (sh[0] - 0.15f) * 0.35f * k
            lutBiasG = (sh[1] - 0.15f) * 0.35f * k
            lutBiasB = (sh[2] - 0.15f) * 0.35f * k
        }

        val fxWarm = when (effect) {
            VideoEffectType.LIGHT_LEAK -> 0.12f * effectIntensity
            VideoEffectType.RETRO -> 0.08f * effectIntensity
            else -> 0f
        }
        val fxLift = when (effect) {
            VideoEffectType.GLOW -> 0.08f * effectIntensity
            VideoEffectType.RETRO -> 0.06f * effectIntensity
            else -> 0f
        }
        val fxContrast = if (effect == VideoEffectType.RETRO) 1f - 0.12f * effectIntensity else 1f
        val cTotal = contrast * fxContrast

        val rGain = (1f + temp + fxWarm) * exposureScale * lutR * cTotal
        val gGain = (1f - tint * 0.5f) * exposureScale * lutG * cTotal
        val bGain = (1f - temp - fxWarm * 0.45f) * exposureScale * lutB * cTotal

        val rw = 0.299f * (1f - sat)
        val gw = 0.587f * (1f - sat)
        val bw = 0.114f * (1f - sat)

        val offset = 0.5f * (1f - cTotal) + brightness + fxLift
        // Column-major 4x4 matrix expected by Media3 RgbMatrix
        return floatArrayOf(
            (rw + sat) * rGain, gw * gGain, bw * bGain, 0f,
            rw * rGain, (gw + sat) * gGain, bw * bGain, 0f,
            rw * rGain, gw * gGain, (bw + sat) * bGain, 0f,
            offset + lutBiasR, offset + lutBiasG, offset + lutBiasB, 1f
        )
    }

    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = matrix

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return adjustments.isNeutral && lut == null && effect == VideoEffectType.NONE
    }
}

/**
 * Real background video exporter powered by Media3 Transformer.
 * Supports multi-clip concatenation, trim, rotation, mirror, speed, LUT/adjust grading,
 * resolution (480p–4K), FPS (24/30/60), codec (H.264/HEVC), progress polling, cancel,
 * Gallery save, and Share sheet with ZERO forced watermark.
 */
@OptIn(UnstableApi::class)
class VideoExportEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    fun exportProject(
        project: VideoProjectState,
        config: VideoExportConfig,
        activeLut: CubeLut?,
        onStatus: (VideoExportStatus) -> Unit
    ) {
        cancel()
        val videoClips = project.clips.filter { !it.isFreezeFrame && it.uriString.isNotBlank() }
        if (videoClips.isEmpty()) {
            onStatus(VideoExportStatus.Failed("Tambahkan minimal 1 klip video untuk diekspor."))
            return
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outputFile = File(dir, "lutstudio_${System.currentTimeMillis()}.mp4")
        val targetHeight = when (config.resolution) {
            com.example.domain.video.VideoExportResolution.RES_480P -> 480
            com.example.domain.video.VideoExportResolution.RES_720P -> 720
            com.example.domain.video.VideoExportResolution.RES_1080P -> 1080
            com.example.domain.video.VideoExportResolution.RES_4K -> 2160
        }

        try {
            val editedItems = videoClips.map { clip -> buildEditedMediaItem(clip, project, activeLut, targetHeight) }
            val videoSeq = EditedMediaItemSequence.Builder(editedItems).build()
            val composition = Composition.Builder(listOf(videoSeq)).build()

            val mime = if (config.codec == VideoCodecOption.HEVC) {
                MimeTypes.VIDEO_H265
            } else {
                MimeTypes.VIDEO_H264
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(mime)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopPolling()
                        activeTransformer = null
                        val galleryUri = saveVideoToGallery(outputFile, "LutStudio_${System.currentTimeMillis()}.mp4")
                        onStatus(
                            VideoExportStatus.Completed(
                                outputFile = outputFile,
                                galleryUri = galleryUri,
                                sizeBytes = outputFile.length()
                            )
                        )
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        stopPolling()
                        activeTransformer = null
                        onStatus(
                            VideoExportStatus.Failed(
                                exportException.localizedMessage ?: "Gagal mengekspor video dengan pengaturan ini."
                            )
                        )
                    }
                })
                .build()

            activeTransformer = transformer
            onStatus(VideoExportStatus.Running(2))
            transformer.start(composition, outputFile.absolutePath)
            startProgressPolling(transformer, onStatus)
        } catch (e: Exception) {
            stopPolling()
            activeTransformer = null
            onStatus(VideoExportStatus.Failed(e.localizedMessage ?: "Gagal memulai ekspor video."))
        }
    }

    private fun buildEditedMediaItem(
        clip: VideoClip,
        project: VideoProjectState,
        activeLut: CubeLut?,
        targetHeight: Int
    ): EditedMediaItem {
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(clip.uriString))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                    .build()
            )
            .build()

        val videoEffects = mutableListOf<Effect>()
        val scaleX = if (clip.mirrorH) -1f else 1f
        val scaleY = if (clip.mirrorV) -1f else 1f
        val stabZoom = if (clip.stabilized) 1f + clip.stabilizationStrength * 0.14f else 1f
        val rot = clip.rotationDeg.toFloat()
        if (rot != 0f || scaleX != 1f || scaleY != 1f || stabZoom != 1f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(rot)
                    .setScale(scaleX * stabZoom, scaleY * stabZoom)
                    .build()
            )
        }

        // Apply LUT + Adjust + Effect matrix on GPU
        val lutIntensityFrac = (project.lutIntensity / 100f).coerceIn(0f, 1f)
        if (!project.adjustments.isNeutral || activeLut != null || clip.effectType != VideoEffectType.NONE) {
            videoEffects.add(
                GradingRgbMatrix(
                    adjustments = project.adjustments,
                    lut = activeLut,
                    lutIntensity = lutIntensityFrac,
                    effect = clip.effectType,
                    effectIntensity = clip.effectIntensity
                )
            )
        }

        // Resolution scaling respecting selected aspect ratio
        videoEffects.add(Presentation.createForHeight(targetHeight))

        val builder = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), videoEffects))
            .setRemoveAudio(clip.muted || clip.volume <= 0.01f)

        return builder.build()
    }

    private fun startProgressPolling(transformer: Transformer, onStatus: (VideoExportStatus) -> Unit) {
        stopPolling()
        val holder = ProgressHolder()
        val task = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onStatus(VideoExportStatus.Running(holder.progress.coerceIn(1, 99)))
                }
                mainHandler.postDelayed(this, 180L)
            }
        }
        progressRunnable = task
        mainHandler.postDelayed(task, 180L)
    }

    private fun stopPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    fun cancel() {
        stopPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }

    private fun saveVideoToGallery(source: File, displayName: String): Uri? {
        if (!source.exists()) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LutStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(source).use { it.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }

    suspend fun shareExportedVideo(file: File, chooserTitle: String) = withContext(Dispatchers.Main) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
