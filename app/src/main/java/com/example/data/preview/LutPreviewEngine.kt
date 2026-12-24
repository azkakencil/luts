package com.example.data.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import com.example.R
import com.example.domain.lut.CubeLut
import com.example.domain.model.SampleScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Generates and caches ~480px WebP preview thumbnails offline by applying each LUT
 * to the bundled license-free reference photos (portrait, landscape, food, night).
 */
class LutPreviewEngine(private val context: Context) {
    private val previewDir = File(context.cacheDir, "previews").apply { mkdirs() }
    private val sampleLock = Mutex()
    private val sampleBitmaps = mutableMapOf<SampleScene, Bitmap>()

    // 24 MB in-memory LRU cache for silky-smooth 60fps grid scrolling
    private val memoryCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getSampleResId(scene: SampleScene): Int = when (scene) {
        SampleScene.PORTRAIT -> R.drawable.img_sample_portrait
        SampleScene.LANDSCAPE -> R.drawable.img_sample_landscape
        SampleScene.FOOD -> R.drawable.img_sample_food
        SampleScene.NIGHT -> R.drawable.img_sample_night
    }

    suspend fun loadSampleBitmap(scene: SampleScene, maxWidth: Int = 480): Bitmap =
        withContext(Dispatchers.IO) {
            if (maxWidth <= 500) {
                sampleLock.withLock {
                    sampleBitmaps[scene]?.let { return@withLock it }
                    val decoded = decodeSampledResource(getSampleResId(scene), maxWidth)
                    sampleBitmaps[scene] = decoded
                    decoded
                }
            } else {
                decodeSampledResource(getSampleResId(scene), maxWidth)
            }
        }

    /**
     * Returns graded ~480px thumbnail Bitmap (cached in RAM + disk WebP).
     */
    suspend fun getOrRenderPreview(
        lutId: String,
        version: Int,
        scene: SampleScene,
        intensity: Int,
        lutProvider: suspend () -> CubeLut,
        maxWidth: Int = 480
    ): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = "${lutId}_v${version}_${scene.name}_${intensity}_$maxWidth"
        memoryCache.get(cacheKey)?.let { return@withContext it }

        val diskFile = File(previewDir, "$cacheKey.webp")
        if (diskFile.exists() && maxWidth <= 500) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                memoryCache.put(cacheKey, bmp)
                return@withContext bmp
            }
        }

        val source = loadSampleBitmap(scene, maxWidth)
        val lut = lutProvider()
        val graded = applyLutToBitmap(source, lut, intensity / 100f)
        memoryCache.put(cacheKey, graded)

        if (maxWidth <= 500) {
            runCatching {
                FileOutputStream(diskFile).use { out ->
                    @Suppress("DEPRECATION")
                    graded.compress(Bitmap.CompressFormat.WEBP, 82, out)
                }
            }
        }
        graded
    }

    /**
     * Applies a CubeLut with tetrahedral interpolation and blend intensity onto any Bitmap
     * on a background dispatcher.
     */
    suspend fun applyLutToBitmap(
        source: Bitmap,
        lut: CubeLut,
        intensity: Float
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val t = intensity.coerceIn(0f, 1f)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val outRgb = FloatArray(3)
        val inv255 = 1f / 255f

        for (i in pixels.indices) {
            val px = pixels[i]
            val r = Color.red(px) * inv255
            val g = Color.green(px) * inv255
            val b = Color.blue(px) * inv255
            lut.sampleTetrahedral(r, g, b, outRgb)
            val nr = ((r + (outRgb[0] - r) * t) * 255f).toInt().coerceIn(0, 255)
            val ng = ((g + (outRgb[1] - g) * t) * 255f).toInt().coerceIn(0, 255)
            val nb = ((b + (outRgb[2] - b) * t) * 255f).toInt().coerceIn(0, 255)
            pixels[i] = (px and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
        }
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Computes 64-bin RGB + Luma histogram arrays normalized 0f..1f for Studio inspection.
     */
    suspend fun computeHistogram(bitmap: Bitmap): HistogramData = withContext(Dispatchers.Default) {
        val bins = 48
        val rHist = FloatArray(bins)
        val gHist = FloatArray(bins)
        val bHist = FloatArray(bins)
        val lHist = FloatArray(bins)
        val w = bitmap.width
        val h = bitmap.height
        val step = maxOf(1, (w * h) / 14000)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var i = 0
        while (i < pixels.size) {
            val px = pixels[i]
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val l = (0.2126f * r + 0.7152f * g + 0.0722f * b).toInt().coerceIn(0, 255)
            rHist[(r * (bins - 1)) / 255] += 1f
            gHist[(g * (bins - 1)) / 255] += 1f
            bHist[(b * (bins - 1)) / 255] += 1f
            lHist[(l * (bins - 1)) / 255] += 1f
            i += step
        }
        val maxVal = maxOf(
            rHist.maxOrNull() ?: 1f,
            gHist.maxOrNull() ?: 1f,
            bHist.maxOrNull() ?: 1f,
            lHist.maxOrNull() ?: 1f,
            1f
        )
        for (k in 0 until bins) {
            rHist[k] /= maxVal
            gHist[k] /= maxVal
            bHist[k] /= maxVal
            lHist[k] /= maxVal
        }
        HistogramData(rHist, gHist, bHist, lHist)
    }

    fun clearDiskAndMemoryCache(): Long {
        memoryCache.evictAll()
        var freed = 0L
        previewDir.listFiles()?.forEach { file ->
            freed += file.length()
            file.delete()
        }
        return freed
    }

    fun getCacheSizeBytes(): Long {
        return previewDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    private fun decodeSampledResource(resId: Int, targetWidth: Int): Bitmap {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, opts)
        var sampleSize = 1
        while (opts.outWidth / sampleSize > targetWidth * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeResource(context.resources, resId, decodeOpts)
        if (raw.width <= targetWidth) return raw
        val targetHeight = (raw.height.toFloat() * (targetWidth.toFloat() / raw.width)).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, targetWidth, targetHeight, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}

data class HistogramData(
    val red: FloatArray,
    val green: FloatArray,
    val blue: FloatArray,
    val luma: FloatArray
)
