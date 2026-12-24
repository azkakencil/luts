package com.example.ui.gpu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.view.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.lut.CubeLut
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Real-time OpenGL ES 3.0 3D-Texture LUT video & photo renderer with automatic 2D HALD fallback.
 * Runs color grading entirely on the GPU without blocking the main thread.
 */
class GlLutRenderer(
    private val context: Context,
    private val onReadyForVideo: (SurfaceTexture) -> Unit = {}
) : GLSurfaceView.Renderer {

    @Volatile private var pendingLut: CubeLut? = null
    @Volatile private var pendingBitmap: Bitmap? = null
    @Volatile private var intensity: Float = 1f
    @Volatile private var showOriginal: Boolean = false
    @Volatile private var useExternalVideo: Boolean = false

    private var program2d = 0
    private var programOes = 0
    private var imageTexId = 0
    private var videoTexId = 0
    private var lutTexId = 0
    private var lutSize = 17
    private var isEs3 = false
    private var surfaceTexture: SurfaceTexture? = null
    private var newVideoFrame = false

    private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            position(0)
        }
    private val texBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))
            position(0)
        }

    fun updateLut(lut: CubeLut) {
        pendingLut = lut
    }

    fun updateBitmap(bitmap: Bitmap) {
        pendingBitmap = bitmap
        useExternalVideo = false
    }

    fun updateVideoMode(enabled: Boolean) {
        useExternalVideo = enabled
    }

    fun updateIntensity(value: Float) {
        intensity = value.coerceIn(0f, 1f)
    }

    fun updateShowOriginal(original: Boolean) {
        showOriginal = original
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val versionStr = GLES20.glGetString(GLES20.GL_VERSION) ?: ""
        isEs3 = versionStr.contains("OpenGL ES 3")
        GLES20.glClearColor(0.957f, 0.969f, 0.988f, 1f)

        val frag2d = if (isEs3) FRAG_ES3_3D_2D else FRAG_ES2_FALLBACK_2D
        val fragOes = if (isEs3) FRAG_ES3_3D_OES else FRAG_ES2_FALLBACK_OES
        program2d = linkProgram(if (isEs3) VERT_ES3 else VERT_ES2, frag2d)
        programOes = linkProgram(if (isEs3) VERT_ES3 else VERT_ES2, fragOes)

        val textures = IntArray(3)
        GLES20.glGenTextures(3, textures, 0)
        imageTexId = textures[0]
        videoTexId = textures[1]
        lutTexId = textures[2]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTexId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)

        surfaceTexture = SurfaceTexture(videoTexId).apply {
            setOnFrameAvailableListener { newVideoFrame = true }
        }
        surfaceTexture?.let(onReadyForVideo)
        uploadLutTexture(CubeLut.identity(17))
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        pendingLut?.let {
            uploadLutTexture(it)
            pendingLut = null
        }
        pendingBitmap?.let { bmp ->
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTexId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            pendingBitmap = null
        }
        if (useExternalVideo && newVideoFrame) {
            surfaceTexture?.updateTexImage()
            newVideoFrame = false
        }

        val prog = if (useExternalVideo) programOes else program2d
        if (prog == 0) return
        GLES20.glUseProgram(prog)

        val posLoc = GLES20.glGetAttribLocation(prog, "aPos")
        val uvLoc = GLES20.glGetAttribLocation(prog, "aUv")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadBuffer)
        GLES20.glEnableVertexAttribArray(uvLoc)
        GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, 0, texBuffer)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (useExternalVideo) {
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTexId)
        } else {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTexId)
        }
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uSource"), 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        if (isEs3) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTexId)
        } else {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexId)
        }
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uLut"), 1)
        GLES20.glUniform1f(
            GLES20.glGetUniformLocation(prog, "uIntensity"),
            if (showOriginal) 0f else intensity
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uLutSize"), lutSize.toFloat())

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(uvLoc)
    }

    private fun uploadLutTexture(lut: CubeLut) {
        lutSize = lut.size
        val buffer = lut.toRgbaByteBuffer()
        if (isEs3) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTexId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_R, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage3D(
                GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGBA8,
                lutSize, lutSize, lutSize, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buffer
            )
        } else {
            // 2D Atlas fallback (width = size*size, height = size)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            val atlas = ByteBuffer.allocateDirect(lutSize * lutSize * lutSize * 4).order(ByteOrder.nativeOrder())
            val src = lut.data
            for (g in 0 until lutSize) {
                for (b in 0 until lutSize) {
                    for (r in 0 until lutSize) {
                        val p = (b * lutSize * lutSize + g * lutSize + r) * 3
                        atlas.put((src[p] * 255f).toInt().coerceIn(0, 255).toByte())
                        atlas.put((src[p + 1] * 255f).toInt().coerceIn(0, 255).toByte())
                        atlas.put((src[p + 2] * 255f).toInt().coerceIn(0, 255).toByte())
                        atlas.put(255.toByte())
                    }
                }
            }
            atlas.position(0)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                lutSize * lutSize, lutSize, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, atlas
            )
        }
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    companion object {
        private const val VERT_ES3 = """#version 300 es
            in vec2 aPos;
            in vec2 aUv;
            out vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FRAG_ES3_3D_2D = """#version 300 es
            precision mediump float;
            precision mediump sampler3D;
            uniform sampler2D uSource;
            uniform sampler3D uLut;
            uniform float uIntensity;
            uniform float uLutSize;
            in vec2 vUv;
            out vec4 fragColor;
            void main() {
                vec4 src = texture(uSource, vUv);
                vec3 scale = vec3((uLutSize - 1.0) / uLutSize);
                vec3 offset = vec3(0.5 / uLutSize);
                vec3 graded = texture(uLut, clamp(src.rgb, 0.0, 1.0) * scale + offset).rgb;
                fragColor = vec4(mix(src.rgb, graded, uIntensity), src.a);
            }
        """

        private const val FRAG_ES3_3D_OES = """#version 300 es
            #extension GL_OES_EGL_image_external_essl3 : require
            precision mediump float;
            precision mediump sampler3D;
            uniform samplerExternalOES uSource;
            uniform sampler3D uLut;
            uniform float uIntensity;
            uniform float uLutSize;
            in vec2 vUv;
            out vec4 fragColor;
            void main() {
                vec4 src = texture(uSource, vUv);
                vec3 scale = vec3((uLutSize - 1.0) / uLutSize);
                vec3 offset = vec3(0.5 / uLutSize);
                vec3 graded = texture(uLut, clamp(src.rgb, 0.0, 1.0) * scale + offset).rgb;
                fragColor = vec4(mix(src.rgb, graded, uIntensity), src.a);
            }
        """

        private const val VERT_ES2 = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FRAG_ES2_FALLBACK_2D = """
            precision mediump float;
            uniform sampler2D uSource;
            uniform sampler2D uLut;
            uniform float uIntensity;
            uniform float uLutSize;
            varying vec2 vUv;
            void main() {
                vec4 src = texture2D(uSource, vUv);
                float maxSlice = uLutSize - 1.0;
                float blueIdx = clamp(src.b, 0.0, 1.0) * maxSlice;
                float slice0 = floor(blueIdx);
                float slice1 = min(slice0 + 1.0, maxSlice);
                float frac = blueIdx - slice0;
                float u0 = (slice0 * uLutSize + clamp(src.r, 0.0, 1.0) * maxSlice + 0.5) / (uLutSize * uLutSize);
                float u1 = (slice1 * uLutSize + clamp(src.r, 0.0, 1.0) * maxSlice + 0.5) / (uLutSize * uLutSize);
                float v = (clamp(src.g, 0.0, 1.0) * maxSlice + 0.5) / uLutSize;
                vec3 g0 = texture2D(uLut, vec2(u0, v)).rgb;
                vec3 g1 = texture2D(uLut, vec2(u1, v)).rgb;
                vec3 graded = mix(g0, g1, frac);
                gl_FragColor = vec4(mix(src.rgb, graded, uIntensity), src.a);
            }
        """

        private const val FRAG_ES2_FALLBACK_OES = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uSource;
            uniform sampler2D uLut;
            uniform float uIntensity;
            uniform float uLutSize;
            varying vec2 vUv;
            void main() {
                vec4 src = texture2D(uSource, vUv);
                float maxSlice = uLutSize - 1.0;
                float blueIdx = clamp(src.b, 0.0, 1.0) * maxSlice;
                float slice0 = floor(blueIdx);
                float slice1 = min(slice0 + 1.0, maxSlice);
                float frac = blueIdx - slice0;
                float u0 = (slice0 * uLutSize + clamp(src.r, 0.0, 1.0) * maxSlice + 0.5) / (uLutSize * uLutSize);
                float u1 = (slice1 * uLutSize + clamp(src.r, 0.0, 1.0) * maxSlice + 0.5) / (uLutSize * uLutSize);
                float v = (clamp(src.g, 0.0, 1.0) * maxSlice + 0.5) / uLutSize;
                vec3 g0 = texture2D(uLut, vec2(u0, v)).rgb;
                vec3 g1 = texture2D(uLut, vec2(u1, v)).rgb;
                vec3 graded = mix(g0, g1, frac);
                gl_FragColor = vec4(mix(src.rgb, graded, uIntensity), src.a);
            }
        """
    }
}

/**
 * Compose wrapper hosting the live GPU video preview Surface with real-time 3D LUT shader.
 */
@Composable
fun GlVideoLutPreview(
    videoUri: Uri,
    lut: CubeLut,
    intensity: Float,
    showOriginal: Boolean,
    modifier: Modifier = Modifier
) {
    val playerHolder = remember { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = remember { arrayOfNulls<Surface>(1) }
    val rendererHolder = remember { arrayOfNulls<GlLutRenderer>(1) }
    var isPlaying by remember(videoUri) { androidx.compose.runtime.mutableStateOf(true) }
    var durationMs by remember(videoUri) { androidx.compose.runtime.mutableIntStateOf(0) }
    var positionMs by remember(videoUri) { androidx.compose.runtime.mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(videoUri, isPlaying, durationMs) {
        if (!isPlaying || durationMs <= 0) return@LaunchedEffect
        while (isPlaying) {
            val mp = playerHolder[0]
            if (mp != null) {
                runCatching { positionMs = mp.currentPosition }
            }
            kotlinx.coroutines.delay(250)
        }
    }

    DisposableEffect(videoUri) {
        onDispose {
            runCatching { playerHolder[0]?.reset() }
            runCatching { playerHolder[0]?.release() }
            playerHolder[0] = null
            runCatching { surfaceHolder[0]?.release() }
            surfaceHolder[0] = null
        }
    }

    androidx.compose.foundation.layout.Box(modifier = modifier) {
        AndroidView(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            factory = { ctx ->
                val glView = GLSurfaceView(ctx)
                glView.setEGLContextClientVersion(3)
                val renderer = GlLutRenderer(ctx) { surfaceTexture ->
                    runCatching {
                        val videoSurface = Surface(surfaceTexture)
                        surfaceHolder[0]?.release()
                        surfaceHolder[0] = videoSurface
                        val mp = MediaPlayer().apply {
                            setDataSource(ctx, videoUri)
                            setSurface(videoSurface)
                            isLooping = true
                            setOnPreparedListener {
                                durationMs = it.duration.coerceAtLeast(1)
                                it.start()
                                isPlaying = true
                            }
                            prepareAsync()
                        }
                        playerHolder[0] = mp
                    }
                }
                renderer.updateVideoMode(true)
                renderer.updateLut(lut)
                renderer.updateIntensity(intensity)
                renderer.updateShowOriginal(showOriginal)
                rendererHolder[0] = renderer
                glView.setRenderer(renderer)
                glView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                glView
            },
            update = {
                rendererHolder[0]?.apply {
                    updateLut(lut)
                    updateIntensity(intensity)
                    updateShowOriginal(showOriginal)
                }
            }
        )

        // Overlay compact playback & timeline control bar
        androidx.compose.material3.Surface(
            color = androidx.compose.ui.graphics.Color(0xCC0B0B0F),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            modifier = androidx.compose.ui.Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .padding(10.dp)
                .fillMaxWidth()
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                modifier = androidx.compose.ui.Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                androidx.compose.material3.IconButton(
                    onClick = {
                        val mp = playerHolder[0] ?: return@IconButton
                        runCatching {
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                mp.start()
                                isPlaying = true
                            }
                        }
                    }
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = if (isPlaying) androidx.compose.material.icons.Icons.Rounded.Pause else androidx.compose.material.icons.Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = androidx.compose.ui.graphics.Color.White
                    )
                }
                androidx.compose.material3.Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                    onValueChange = { frac ->
                        val target = (frac * durationMs).toInt()
                        positionMs = target
                        runCatching { playerHolder[0]?.seekTo(target) }
                    },
                    modifier = androidx.compose.ui.Modifier.weight(1f),
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = androidx.compose.ui.graphics.Color.White,
                        activeTrackColor = androidx.compose.ui.graphics.Color.White,
                        inactiveTrackColor = androidx.compose.ui.graphics.Color(0x55FFFFFF)
                    )
                )
                androidx.compose.material3.Text(
                    text = formatVideoTime(positionMs) + "/" + formatVideoTime(durationMs),
                    color = androidx.compose.ui.graphics.Color.White,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    modifier = androidx.compose.ui.Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}

private fun formatVideoTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format("%d:%02d", m, s)
}
