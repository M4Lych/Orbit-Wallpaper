package com.mikari.orbitwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import kotlin.math.min
import kotlin.math.hypot
import java.util.concurrent.Executors

/**
 * Renders one opaque image directly into the live-wallpaper surface.
 * There is deliberately no stationary copy/background layer.
 */
class OrbitWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OrbitEngine()

    private inner class OrbitEngine : Engine() {
        private val choreographer by lazy(LazyThreadSafetyMode.NONE) {
            Choreographer.getInstance()
        }

        private var bitmap: Bitmap? = null
        private var visibleNow = false
        @Volatile private var destroyed = false
        private val bitmapDecoder = Executors.newSingleThreadExecutor()
        private val mainHandler = Handler(Looper.getMainLooper())
        private var viewWidth = 0
        private var viewHeight = 0

        private var rotationSeconds = 60
        private var clockwise = true
        private var zoom = 1.0f

        // Accumulated only while visible so the animation pauses off-screen.
        private var rotationElapsedNanos = 0L
        private var previousFrameNanos = 0L

        private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
            isFilterBitmap = true
        }

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!visibleNow) return

                if (previousFrameNanos != 0L) {
                    // Cap a long frame gap to avoid a sudden jump after a missed frame.
                    val delta = (frameTimeNanos - previousFrameNanos)
                        .coerceAtLeast(0L)
                        .coerceAtMost(MAX_FRAME_DELTA_NS)
                    val period = rotationSeconds.toLong() * NANOS_PER_SECOND
                    rotationElapsedNanos = (rotationElapsedNanos + delta) % period
                }
                previousFrameNanos = frameTimeNanos

                drawFrame()
                choreographer.postFrameCallback(this)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            // The surface is always fully painted by this engine; do not composite an old wallpaper below it.
            surfaceHolder.setFormat(PixelFormat.OPAQUE)

            reloadPreferences()
            // Decode off the UI/render thread so a large photo does not stall the first preview frames.
            bitmapDecoder.execute {
                val decoded = try {
                    ImageFiles.decodeForWallpaper(this@OrbitWallpaperService)
                } catch (_: Exception) {
                    null
                }
                mainHandler.post {
                    if (destroyed) {
                        decoded?.recycle()
                    } else {
                        bitmap = decoded
                        drawFrame()
                    }
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            viewWidth = width
            viewHeight = height
            drawFrame()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            visibleNow = visible
            choreographer.removeFrameCallback(frameCallback)
            previousFrameNanos = 0L

            if (visible) {
                reloadPreferences()
                choreographer.postFrameCallback(frameCallback)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visibleNow = false
            choreographer.removeFrameCallback(frameCallback)
            previousFrameNanos = 0L
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visibleNow = false
            destroyed = true
            choreographer.removeFrameCallback(frameCallback)
            bitmapDecoder.shutdownNow()
            previousFrameNanos = 0L
            bitmap?.recycle()
            bitmap = null
            super.onDestroy()
        }

        private fun reloadPreferences() {
            rotationSeconds = Prefs.seconds(this@OrbitWallpaperService).coerceIn(15, 600)
            clockwise = Prefs.clockwise(this@OrbitWallpaperService)
            zoom = Prefs.zoom(this@OrbitWallpaperService).coerceIn(MIN_ZOOM, MAX_ZOOM)
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                // Hardware Canvas lets Android/GPU handle bitmap filtering and rotation where supported.
                canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    try {
                        holder.lockHardwareCanvas()
                    } catch (_: RuntimeException) {
                        holder.lockCanvas()
                    }
                } else {
                    holder.lockCanvas()
                }

                if (canvas != null) {
                    render(canvas)
                }
            } catch (_: IllegalArgumentException) {
                // The launcher can destroy the Surface while switching screens.
            } catch (_: IllegalStateException) {
                // A temporarily unavailable Surface is retried on the next display frame.
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: RuntimeException) {
                        // Surface was removed while posting the frame.
                    }
                }
            }
        }

        private fun render(canvas: Canvas) {
            val w = if (viewWidth > 0) viewWidth.toFloat() else canvas.width.toFloat()
            val h = if (viewHeight > 0) viewHeight.toFloat() else canvas.height.toFloat()
            if (w <= 0f || h <= 0f) return

            // Opaque clear: every frame replaces the previous frame and any former wallpaper.
            canvas.drawColor(Color.BLACK)

            val image = bitmap ?: return
            if (image.isRecycled || image.width <= 0 || image.height <= 0) return

            val periodNanos = rotationSeconds.toLong() * NANOS_PER_SECOND
            val progress = rotationElapsedNanos.toDouble() / periodNanos.toDouble()
            val direction = if (clockwise) 1.0 else -1.0
            val angle = (progress * 360.0 * direction).toFloat()

            /*
             * Use one image layer only. Its shorter side is at least as long as the
             * viewport diagonal. The inscribed square therefore contains every screen
             * corner at all angles, without a second static copy or old wallpaper below.
             */
            val shortestBitmapSide = min(image.width, image.height).toFloat()
            // The viewport diagonal is the minimum square size that safely contains
            // every screen corner at every possible rotation angle.
            val screenDiagonal = hypot(w.toDouble(), h.toDouble()).toFloat()
            val coverScale = (screenDiagonal / shortestBitmapSide) * zoom * EDGE_OVERDRAW
            val drawWidth = image.width * coverScale
            val drawHeight = image.height * coverScale

            val centerX = w / 2f
            val centerY = h / 2f
            val destination = RectF(
                centerX - drawWidth / 2f,
                centerY - drawHeight / 2f,
                centerX + drawWidth / 2f,
                centerY + drawHeight / 2f
            )

            canvas.save()
            canvas.rotate(angle, centerX, centerY)
            canvas.drawBitmap(image, null, destination, imagePaint)
            canvas.restore()
        }
    }

    companion object {
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val MAX_FRAME_DELTA_NS = 100_000_000L
        private const val EDGE_OVERDRAW = 1.015f
        private const val MIN_ZOOM = 1.0f
        private const val MAX_ZOOM = 2.0f
    }
}
