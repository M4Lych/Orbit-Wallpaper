package com.mikari.orbitwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.Choreographer
import android.view.SurfaceHolder
import java.util.concurrent.Executors

/** Home Screen live wallpaper. Each surface explicitly selects PHOTO or VIDEO. */
class OrbitWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OrbitEngine()

    private inner class OrbitEngine : Engine() {
        private val choreographer by lazy(LazyThreadSafetyMode.NONE) { Choreographer.getInstance() }
        private var bitmap: Bitmap? = null
        private var videoRenderer: GlVideoRenderer? = null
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
        private var zoom = 1f
        private var offsetX = 0f
        private var offsetY = 0f
        private var rotationElapsedNanos = 0L
        private var previousFrameNanos = 0L
        private var videoTransform = GlVideoRenderer.Transform()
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
            if (visibleNow) activateCurrentMedia()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            viewWidth = width
            viewHeight = height
            if (isVideoMode()) videoRenderer?.updateViewport(width, height) else drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            stopAnimation()
            stopVideo()
            releaseBitmap()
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
            rotationSeconds = Prefs.seconds(this@OrbitWallpaperService)
            clockwise = Prefs.clockwise(this@OrbitWallpaperService)
            rotationEnabled = Prefs.homeRotationEnabled(this@OrbitWallpaperService)
            zoom = Prefs.zoom(this@OrbitWallpaperService)
            offsetX = Prefs.homeX(this@OrbitWallpaperService)
            offsetY = Prefs.homeY(this@OrbitWallpaperService)
            videoTransform = GlVideoRenderer.Transform(
                rotationDegrees = Prefs.homeVideoRotation(this@OrbitWallpaperService),
                zoom = zoom,
                offsetX = offsetX,
                offsetY = offsetY,
                fitMode = Prefs.homeFit(this@OrbitWallpaperService)
            )
        }

        private fun isVideoMode(): Boolean =
            Prefs.homeMode(this@OrbitWallpaperService) == Prefs.MODE_VIDEO && VideoFiles.hasHome(this@OrbitWallpaperService)

        private fun activateCurrentMedia() {
            if (!visibleNow || destroyed || !surfaceHolder.surface.isValid) return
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
            if (videoRenderer != null || !visibleNow || destroyed || !surfaceHolder.surface.isValid) return
            val file = VideoFiles.homeFile(this@OrbitWallpaperService)
            if (!file.exists()) return
            val frame = surfaceHolder.surfaceFrame
            val renderer = GlVideoRenderer(
                this@OrbitWallpaperService,
                surfaceHolder.surface,
                file,
                frame.width().coerceAtLeast(1),
                frame.height().coerceAtLeast(1),
                videoTransform
            ) { message -> Log.e("GebraWallpaper", "Home video: $message") }
            videoRenderer = renderer
            renderer.start()
        }

        private fun stopVideo() {
            val previous = videoRenderer
            videoRenderer = null
            previous?.release()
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
                val decoded = try { BitmapStore.acquire(this@OrbitWallpaperService, charging = false) } catch (_: Exception) { null }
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
                // The launcher can destroy the surface while changing pages.
            } catch (_: IllegalStateException) {
                // Surface temporarily unavailable; the next frame will retry.
            } finally {
                if (canvas != null) try { holder.unlockCanvasAndPost(canvas) } catch (_: RuntimeException) { }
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
            OrbitRenderer.draw(canvas, bitmap, w, h, angle, zoom, imagePaint, offsetX, offsetY)
        }
    }

    companion object {
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val MAX_FRAME_DELTA_NS = 100_000_000L
    }
}
