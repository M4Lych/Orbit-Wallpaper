package com.mikari.orbitwallpaper

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Hardware-decoded, OpenGL-rendered video surface shared by WallpaperService and DreamService.
 * The decoder writes to SurfaceTexture; GL applies arbitrary rotation, zoom and focal-point offsets.
 */
class GlVideoRenderer(
    private val context: Context,
    private val outputSurface: Surface,
    private val videoFile: File,
    viewportWidth: Int,
    viewportHeight: Int,
    initialTransform: Transform,
    private val onError: (String) -> Unit = {}
) {
    data class Transform(
        val rotationDegrees: Int = 0,
        val zoom: Float = 1f,
        val offsetX: Float = 0f,
        val offsetY: Float = 0f,
        val fitMode: Int = Prefs.FIT_COVER
    )

    private val thread = HandlerThread("GebraVideoGL").apply { start() }
    private val handler = Handler(thread.looper)
    private val mainHandler = Handler(context.mainLooper)
    @Volatile private var released = false
    private var transform = initialTransform
    private var viewWidth = viewportWidth.coerceAtLeast(1)
    private var viewHeight = viewportHeight.coerceAtLeast(1)

    private var eglDisplay: EGLDisplay? = null
    private var eglContext: EGLContext? = null
    private var eglSurface: EGLSurface? = null
    private var program = 0
    private var textureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var decoderSurface: Surface? = null
    private var player: MediaPlayer? = null
    private var videoWidth = 1
    private var videoHeight = 1
    private var frameAvailable = false
    private var hasFrame = false
    private var textureMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(VERTICES.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(VERTICES); position(0) }

    fun start() {
        if (!released) handler.post { initialize() }
    }

    fun updateTransform(value: Transform) {
        if (!released) handler.post {
            transform = value
            render(force = true)
        }
    }

    fun updateViewport(width: Int, height: Int) {
        if (!released) handler.post {
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
            render(force = true)
        }
    }

    /**
     * Stop rendering before the owner releases its Surface / TextureView SurfaceTexture.
     * Waiting briefly avoids destroying a window surface while EGL is still using it.
     */
    fun release() {
        if (released) return
        released = true
        if (Thread.currentThread() === thread) {
            releaseInternal()
            thread.quitSafely()
            return
        }
        val finished = CountDownLatch(1)
        val posted = handler.post {
            try {
                releaseInternal()
            } finally {
                thread.quitSafely()
                finished.countDown()
            }
        }
        if (posted) {
            try { finished.await(1500L, TimeUnit.MILLISECONDS) } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        } else {
            thread.quitSafely()
        }
    }

    private fun initialize() {
        if (released) return
        try {
            require(videoFile.isFile && videoFile.length() > 0L) { "Video Gebra tidak ditemukan." }
            require(outputSurface.isValid) { "Surface video belum siap." }
            val (width, height) = VideoFiles.dimensions(videoFile)
            videoWidth = width
            videoHeight = height
            initializeEgl()
            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            textureId = createExternalTexture()
            surfaceTexture = SurfaceTexture(textureId).apply {
                setDefaultBufferSize(videoWidth, videoHeight)
                setOnFrameAvailableListener({
                    if (!released) {
                        frameAvailable = true
                        render(force = true)
                    }
                }, handler)
            }
            decoderSurface = Surface(surfaceTexture)
            drawBlackFrame()
            preparePlayer()
        } catch (error: Exception) {
            fail(error.message ?: "Gagal memulai pemutar video.")
        }
    }

    private fun initializeEgl() {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "EGL display tidak tersedia." }
        val versions = IntArray(2)
        check(EGL14.eglInitialize(display, versions, 0, versions, 1)) { "EGL gagal diinisialisasi." }
        eglDisplay = display
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0) {
            "Konfigurasi EGL tidak ditemukan."
        }
        val config = configs[0] ?: error("Konfigurasi EGL kosong.")
        val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val glContext = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttributes, 0)
        check(glContext != EGL14.EGL_NO_CONTEXT) { "Konteks OpenGL ES 2 tidak dapat dibuat." }
        eglContext = glContext
        val windowSurface = EGL14.eglCreateWindowSurface(display, config, outputSurface, intArrayOf(EGL14.EGL_NONE), 0)
        check(windowSurface != EGL14.EGL_NO_SURFACE) { "Surface OpenGL tidak dapat dibuat." }
        eglSurface = windowSurface
        check(EGL14.eglMakeCurrent(display, windowSurface, windowSurface, glContext)) { "Gagal mengaktifkan konteks OpenGL." }
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
    }

    private fun preparePlayer() {
        val output = decoderSurface ?: error("Surface decoder tidak tersedia.")
        val media = MediaPlayer()
        player = media
        media.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build()
        )
        media.setVolume(0f, 0f)
        media.isLooping = true
        media.setSurface(output)
        media.setDataSource(videoFile.absolutePath)
        media.setOnVideoSizeChangedListener { _, width, height ->
            if (width > 0 && height > 0) {
                videoWidth = width
                videoHeight = height
                try { surfaceTexture?.setDefaultBufferSize(width, height) } catch (_: Exception) { }
            }
        }
        media.setOnPreparedListener { prepared ->
            if (player === prepared && !released) {
                try { prepared.start() } catch (error: Exception) { fail(error.message ?: "Video tidak dapat diputar.") }
            }
        }
        media.setOnErrorListener { failed, _, extra ->
            if (player === failed) fail("Decoder video gagal (kode $extra). Coba MP4 H.264 dengan resolusi lebih rendah.")
            true
        }
        media.prepareAsync()
    }

    private fun createExternalTexture(): Int {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        val id = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, id)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return id
    }

    private fun render(force: Boolean) {
        if (released || eglDisplay == null || eglSurface == null || program == 0) return
        if (!force && !frameAvailable) return
        try {
            val texture = surfaceTexture
            if (frameAvailable && texture != null) {
                texture.updateTexImage()
                texture.getTransformMatrix(textureMatrix)
                frameAvailable = false
                hasFrame = true
            }
            if (!hasFrame) {
                drawBlackFrame()
                return
            }
            val positionLocation = GLES20.glGetAttribLocation(program, "aPosition")
            val textureLocation = GLES20.glGetAttribLocation(program, "aTexCoord")
            val mvpLocation = GLES20.glGetUniformLocation(program, "uMvp")
            val textureMatrixLocation = GLES20.glGetUniformLocation(program, "uTexMatrix")
            val samplerLocation = GLES20.glGetUniformLocation(program, "uTexture")
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glUseProgram(program)
            Matrix.setIdentityM(mvpMatrix, 0)
            val angle = Math.toRadians(transform.rotationDegrees.toDouble())
            val rotatedBoundsWidth = abs(cos(angle)) * videoWidth + abs(sin(angle)) * videoHeight
            val rotatedBoundsHeight = abs(sin(angle)) * videoWidth + abs(cos(angle)) * videoHeight
            val coverScale = max(viewWidth / rotatedBoundsWidth, viewHeight / rotatedBoundsHeight)
            val containScale = min(viewWidth / rotatedBoundsWidth, viewHeight / rotatedBoundsHeight)
            val fitScale = (if (transform.fitMode == Prefs.FIT_CONTAIN) containScale else coverScale) * transform.zoom.coerceIn(0.5f, 2f)
            val planeWidth = (videoWidth * fitScale).toFloat()
            val planeHeight = (videoHeight * fitScale).toFloat()
            Matrix.translateM(mvpMatrix, 0, transform.offsetX.coerceIn(-0.5f, 0.5f) * 2f, -transform.offsetY.coerceIn(-0.5f, 0.5f) * 2f, 0f)
            Matrix.rotateM(mvpMatrix, 0, transform.rotationDegrees.toFloat(), 0f, 0f, 1f)
            Matrix.scaleM(mvpMatrix, 0, planeWidth / viewWidth.toFloat(), planeHeight / viewHeight.toFloat(), 1f)

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(positionLocation)
            GLES20.glVertexAttribPointer(positionLocation, 2, GLES20.GL_FLOAT, false, 4 * 4, vertexBuffer)
            vertexBuffer.position(2)
            GLES20.glEnableVertexAttribArray(textureLocation)
            GLES20.glVertexAttribPointer(textureLocation, 2, GLES20.GL_FLOAT, false, 4 * 4, vertexBuffer)
            GLES20.glUniformMatrix4fv(mvpLocation, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(textureMatrixLocation, 1, false, textureMatrix, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
            GLES20.glUniform1i(samplerLocation, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(positionLocation)
            GLES20.glDisableVertexAttribArray(textureLocation)
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)
        } catch (error: Exception) {
            fail(error.message ?: "Gagal merender frame video.")
        }
    }

    private fun drawBlackFrame() {
        try {
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            eglDisplay?.let { display -> eglSurface?.let { EGL14.eglSwapBuffers(display, it) } }
        } catch (_: Exception) { }
    }

    private fun fail(message: String) {
        if (released) return
        mainHandler.post { onError(message) }
        released = true
        releaseInternal()
        thread.quitSafely()
    }

    private fun releaseInternal() {
        try { player?.setOnPreparedListener(null); player?.setOnErrorListener(null); player?.setOnVideoSizeChangedListener(null) } catch (_: Exception) { }
        try { player?.stop() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null
        try { decoderSurface?.release() } catch (_: Exception) { }
        decoderSurface = null
        try { surfaceTexture?.setOnFrameAvailableListener(null); surfaceTexture?.release() } catch (_: Exception) { }
        surfaceTexture = null
        try { if (textureId != 0) GLES20.glDeleteTextures(1, intArrayOf(textureId), 0) } catch (_: Exception) { }
        textureId = 0
        try { if (program != 0) GLES20.glDeleteProgram(program) } catch (_: Exception) { }
        program = 0
        try {
            val display = eglDisplay
            val surface = eglSurface
            val glContext = eglContext
            if (display != null && display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != null && surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (glContext != null && glContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, glContext)
                EGL14.eglTerminate(display)
            }
        } catch (_: Exception) { }
        eglDisplay = null
        eglSurface = null
        eglContext = null
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val result = GLES20.glCreateProgram()
        GLES20.glAttachShader(result, vertex)
        GLES20.glAttachShader(result, fragment)
        GLES20.glLinkProgram(result)
        val status = IntArray(1)
        GLES20.glGetProgramiv(result, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        check(status[0] == GLES20.GL_TRUE) { "OpenGL program gagal ditautkan: ${GLES20.glGetProgramInfoLog(result)}" }
        return result
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { "Shader video gagal dikompilasi: ${GLES20.glGetShaderInfoLog(shader)}" }
        return shader
    }

    companion object {
        private val VERTICES = floatArrayOf(
            -1f, -1f, 0f, 1f,
             1f, -1f, 1f, 1f,
            -1f,  1f, 0f, 0f,
             1f,  1f, 1f, 0f
        )
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uTexMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvp * aPosition;
                vTexCoord = (uTexMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
            }
        """
        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTexture;
            varying vec2 vTexCoord;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """
    }
}
