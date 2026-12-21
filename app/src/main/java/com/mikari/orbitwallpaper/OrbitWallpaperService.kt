package com.mikari.orbitwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import java.io.File
import java.util.concurrent.Executors

/** Home Screen live wallpaper. Still images can optionally rotate; custom videos loop silently. */
class OrbitWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OrbitEngine()

    private inner class OrbitEngine : Engine() {
        private val choreographer by lazy(LazyThreadSafetyMode.NONE) { Choreographer.getInstance() }
        private var bitmap: Bitmap? = null
        private var videoPlayer: MediaPlayer? = null
        private var surfaceReady = false
        private var visibleNow = false
        @Volatile private var destroyed = false
        private var loading = false
        private var loadGeneration = 0
        private val bitmapDecoder = Executors.newSingleThreadExecutor()
        private val mainHandler = Handler(Looper.getMainLooper())
        private var viewWidth = 0
        private var viewHeight = 0
        private var rotationSeconds = 60
        private var clockwise = true
        private var rotationEnabled = false
        private var zoom = 1.0f
        private var rotationElapsedNanos = 0L
        private var previousFrameNanos = 0L
        private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
            isFilterBitmap = true
        }

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!visibleNow || destroyed || isVideoMode()) return
                if (rotationEnabled && previousFrameNanos != 0L) {
                    val delta = (frameTimeNanos - previousFrameNanos).coerceAtLeast(0L).coerceAtMost(MAX_FRAME_DELTA_NS)
                    val period = rotationSeconds.toLong() * NANOS_PER_SECOND
                    rotationElapsedNanos = (rotationElapsedNanos + delta) % period
                }
                previousFrameNanos = frameTimeNanos
                drawFrame()
                if (rotationEnabled) choreographer.postFrameCallback(this)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            surfaceHolder.setFormat(PixelFormat.OPAQUE)
            reloadPreferences()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            if (visibleNow) activateCurrentMedia()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            viewWidth = width
            viewHeight = height
            if (!isVideoMode()) drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            stopVideo()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            visibleNow = visible
            stopAnimation()
            if (visible) {
                reloadPreferences()
                activateCurrentMedia()
            } else {
                releaseBitmap()
                stopVideo()
            }
        }

        override fun onDestroy() {
            visibleNow = false
            destroyed = true
            stopAnimation()
            loadGeneration++
            bitmapDecoder.shutdownNow()
            releaseBitmap()
            stopVideo()
            super.onDestroy()
        }

        private fun reloadPreferences() {
            rotationSeconds = Prefs.seconds(this@OrbitWallpaperService).coerceIn(15, 600)
            clockwise = Prefs.clockwise(this@OrbitWallpaperService)
            rotationEnabled = Prefs.homeRotationEnabled(this@OrbitWallpaperService)
            zoom = Prefs.zoom(this@OrbitWallpaperService).coerceIn(MIN_ZOOM, MAX_ZOOM)
        }

        private fun isVideoMode(): Boolean = VideoFiles.hasHome(this@OrbitWallpaperService)

        private fun activateCurrentMedia() {
            if (!visibleNow || destroyed || !surfaceReady) return
            stopAnimation()
            if (isVideoMode()) {
                releaseBitmap()
                startVideo()
            } else {
                stopVideo()
                acquireBitmapIfNeeded()
                drawFrame()
            }
        }

        private fun startVideo() {
            if (videoPlayer != null || !visibleNow || !surfaceReady) return
            val file = VideoFiles.homeFile(this@OrbitWallpaperService)
            if (!file.exists()) return
            val player = MediaPlayer()
            videoPlayer = player
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                player.setVolume(0f, 0f)
                player.isLooping = true
                player.setDataSource(file.absolutePath)
                player.setDisplay(surfaceHolder)
                player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                player.setOnPreparedListener { prepared ->
                    if (videoPlayer === prepared && visibleNow && surfaceReady && !destroyed) {
                        try { prepared.start() } catch (_: IllegalStateException) { stopVideo() }
                    } else {
                        if (videoPlayer === prepared) stopVideo()
                    }
                }
                player.setOnErrorListener { failed, _, _ ->
                    if (videoPlayer === failed) stopVideo()
                    true
                }
                player.prepareAsync()
            } catch (_: Exception) {
                stopVideo()
            }
        }

        private fun stopVideo() {
            val player = videoPlayer ?: return
            videoPlayer = null
            try { player.setOnPreparedListener(null); player.setOnErrorListener(null); player.setDisplay(null) } catch (_: Exception) { }
            try { player.stop() } catch (_: Exception) { }
            try { player.release() } catch (_: Exception) { }
        }

        private fun startAnimation() {
            if (visibleNow && rotationEnabled && !isVideoMode()) {
                previousFrameNanos = 0L
                choreographer.removeFrameCallback(frameCallback)
                choreographer.postFrameCallback(frameCallback)
            }
        }

        private fun stopAnimation() {
            choreographer.removeFrameCallback(frameCallback)
            previousFrameNanos = 0L
        }

        private fun acquireBitmapIfNeeded() {
            if (bitmap != null) {
                drawFrame()
                startAnimation()
                return
            }
            if (loading || destroyed || isVideoMode()) return
            loading = true
            val generation = ++loadGeneration
            bitmapDecoder.execute {
                val decoded = try { BitmapStore.acquire(this@OrbitWallpaperService) } catch (_: Exception) { null }
                mainHandler.post {
                    loading = false
                    if (destroyed || !visibleNow || generation != loadGeneration || isVideoMode()) {
                        BitmapStore.release(decoded)
                        if (!destroyed && visibleNow && !isVideoMode()) acquireBitmapIfNeeded()
                    } else {
                        bitmap = decoded
                        drawFrame()
                        startAnimation()
                    }
                }
            }
        }

        private fun releaseBitmap() {
            loadGeneration++
            val previous = bitmap
            bitmap = null
            BitmapStore.release(previous)
        }

        private fun drawFrame() {
            if (!visibleNow || isVideoMode()) return
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    try { holder.lockHardwareCanvas() } catch (_: RuntimeException) { holder.lockCanvas() }
                } else holder.lockCanvas()
                if (canvas != null) render(canvas)
            } catch (_: IllegalArgumentException) {
                // Surface can disappear while the launcher changes pages.
            } catch (_: IllegalStateException) {
                // Surface temporarily unavailable; next display frame retries.
            } finally {
                if (canvas != null) {
                    try { holder.unlockCanvasAndPost(canvas) } catch (_: RuntimeException) { }
                }
            }
        }

        private fun render(canvas: Canvas) {
            val w = if (viewWidth > 0) viewWidth.toFloat() else canvas.width.toFloat()
            val h = if (viewHeight > 0) viewHeight.toFloat() else canvas.height.toFloat()
            if (w <= 0f || h <= 0f) return
            val period = rotationSeconds.toLong() * NANOS_PER_SECOND
            val progress = if (rotationEnabled) rotationElapsedNanos.toDouble() / period.toDouble() else 0.0
            val direction = if (clockwise) 1.0 else -1.0
            val angle = (progress * 360.0 * direction).toFloat()
            OrbitRenderer.draw(canvas, bitmap, w, h, angle, zoom, imagePaint)
        }
    }

    companion object {
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val MAX_FRAME_DELTA_NS = 100_000_000L
        private const val MIN_ZOOM = 0.5f
        private const val MAX_ZOOM = 2.0f
    }
}
