package com.mikari.orbitwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.max
import kotlin.math.min

class OrbitWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OrbitEngine()

    private inner class OrbitEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var bitmap: Bitmap? = null
        private var visibleNow = false
        private var viewWidth = 0
        private var viewHeight = 0
        private var startTime = 0L
        private var rotationSeconds = 60
        private var clockwise = true
        private var dimBackground = true
        private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 115 }
        private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 0, 0, 0) }
        private val runFrame = object : Runnable {
            override fun run() {
                if (!visibleNow) return
                drawFrame()
                handler.postDelayed(this, FRAME_DELAY_MS)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            bitmap = ImageFiles.decodeForWallpaper(this@OrbitWallpaperService)
            rotationSeconds = Prefs.seconds(this@OrbitWallpaperService).coerceIn(15, 600)
            clockwise = Prefs.clockwise(this@OrbitWallpaperService)
            dimBackground = Prefs.dimBackground(this@OrbitWallpaperService)
            startTime = SystemClock.elapsedRealtime()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            viewWidth = width
            viewHeight = height
            drawFrame()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            visibleNow = visible
            handler.removeCallbacks(runFrame)
            if (visible) {
                startTime = SystemClock.elapsedRealtime()
                drawFrame()
                handler.post(runFrame)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visibleNow = false
            handler.removeCallbacks(runFrame)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visibleNow = false
            handler.removeCallbacks(runFrame)
            bitmap?.recycle()
            bitmap = null
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) render(canvas)
            } catch (_: IllegalArgumentException) {
                // The launcher may destroy the drawing surface while changing screens.
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun render(canvas: Canvas) {
            val w = if (viewWidth > 0) viewWidth.toFloat() else canvas.width.toFloat()
            val h = if (viewHeight > 0) viewHeight.toFloat() else canvas.height.toFloat()
            canvas.drawColor(Color.rgb(4, 8, 16))
            val image = bitmap ?: return
            if (image.width <= 0 || image.height <= 0 || w <= 0f || h <= 0f) return

            // Static, dimmed fill layer prevents black corners while the foreground image rotates.
            val bgScale = max(w / image.width, h / image.height)
            val bgWidth = image.width * bgScale
            val bgHeight = image.height * bgScale
            val bgRect = RectF(
                (w - bgWidth) / 2f,
                (h - bgHeight) / 2f,
                (w + bgWidth) / 2f,
                (h + bgHeight) / 2f
            )
            backgroundPaint.alpha = if (dimBackground) 108 else 255
            canvas.drawBitmap(image, null, bgRect, backgroundPaint)
            if (dimBackground) canvas.drawRect(0f, 0f, w, h, overlayPaint)

            // Keep the whole photo visible as it turns; the background fills the changing corners.
            val fitScale = min((w * 0.96f) / image.width, (h * 0.74f) / image.height)
            val photoWidth = image.width * fitScale
            val photoHeight = image.height * fitScale
            val elapsed = SystemClock.elapsedRealtime() - startTime
            val periodMs = rotationSeconds * 1000L
            val fraction = (elapsed % periodMs).toFloat() / periodMs.toFloat()
            val direction = if (clockwise) 1f else -1f
            val angle = 360f * fraction * direction

            canvas.save()
            canvas.rotate(angle, w / 2f, h / 2f)
            val foregroundRect = RectF(
                (w - photoWidth) / 2f,
                (h - photoHeight) / 2f,
                (w + photoWidth) / 2f,
                (h + photoHeight) / 2f
            )
            canvas.drawBitmap(image, null, foregroundRect, imagePaint)
            canvas.restore()
        }
    }

    companion object {
        private const val FRAME_DELAY_MS = 33L // ~30 fps; rendering pauses when the wallpaper is not visible.
    }
}
