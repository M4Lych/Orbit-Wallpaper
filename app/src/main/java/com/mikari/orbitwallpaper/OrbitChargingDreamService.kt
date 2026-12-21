package com.mikari.orbitwallpaper

import android.os.BatteryManager
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.SurfaceTexture
import android.service.dreams.DreamService
import android.text.format.DateFormat
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import java.util.Date
import java.util.concurrent.Executors

/** Charging screensaver. TextureView + the shared GL renderer keeps video visible in DreamService. */
class OrbitChargingDreamService : DreamService() {
    private val mainHandler = android.os.Handler(mainLooper)
    private val decoder = Executors.newSingleThreadExecutor()
    private val choreographer by lazy(LazyThreadSafetyMode.NONE) { Choreographer.getInstance() }
    private var dreamView: ChargingView? = null
    private var textureView: TextureView? = null
    private var outputSurface: Surface? = null
    private var bitmap: android.graphics.Bitmap? = null
    private var videoRenderer: GlVideoRenderer? = null
    private var rotationSeconds = 60
    private var clockwise = true
    private var rotationEnabled = false
    private var zoom = 1f
    private var offsetX = 0f
    private var offsetY = 0f
    private var videoMode = false
    private var showInfo = true
    private var elapsedNanos = 0L
    private var previousFrameNanos = 0L
    private var started = false
    private var loadGeneration = 0

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        isDither = true
        isFilterBitmap = true
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!started || !rotationEnabled || videoMode) return
            if (previousFrameNanos != 0L) {
                val delta = (frameTimeNanos - previousFrameNanos).coerceAtLeast(0L).coerceAtMost(MAX_FRAME_DELTA_NS)
                val period = rotationSeconds.toLong() * NANOS_PER_SECOND
                elapsedNanos = (elapsedNanos + delta) % period
            }
            previousFrameNanos = frameTimeNanos
            dreamView?.invalidate()
            choreographer.postFrameCallback(this)
        }
    }

    private val statusTicker = object : Runnable {
        override fun run() {
            if (!started) return
            if (showInfo) dreamView?.invalidate()
            mainHandler.postDelayed(this, 1_000L)
        }
    }

    private val textureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
            releaseOutputSurface()
            outputSurface = Surface(surfaceTexture)
            if (started && videoMode) startVideo(width, height)
        }

        override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
            videoRenderer?.updateViewport(width, height)
        }

        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
            stopVideo()
            releaseOutputSurface()
            return true
        }

        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setInteractive(false)
        setFullscreen(true)
        setScreenBright(false)
        readPreferences()

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        textureView = TextureView(this).apply {
            visibility = if (videoMode) View.VISIBLE else View.GONE
            isOpaque = true
            surfaceTextureListener = textureListener
        }
        root.addView(textureView, FrameLayout.LayoutParams(-1, -1))
        dreamView = ChargingView()
        root.addView(dreamView, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        started = true
        readPreferences()
        previousFrameNanos = 0L
        elapsedNanos = 0L
        choreographer.removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(statusTicker)
        mainHandler.post(statusTicker)
        val texture = textureView
        if (videoMode) {
            releaseBitmap()
            texture?.visibility = View.VISIBLE
            if (texture?.isAvailable == true && outputSurface == null) {
                texture.surfaceTexture?.let { outputSurface = Surface(it) }
            }
            if (texture?.isAvailable == true) startVideo(texture.width, texture.height)
        } else {
            texture?.visibility = View.GONE
            stopVideo()
            loadBitmap()
        }
        dreamView?.invalidate()
    }

    override fun onDreamingStopped() {
        started = false
        choreographer.removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(statusTicker)
        previousFrameNanos = 0L
        stopVideo()
        releaseBitmap()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        started = false
        choreographer.removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(statusTicker)
        loadGeneration++
        stopVideo()
        releaseOutputSurface()
        textureView?.surfaceTextureListener = null
        textureView = null
        releaseBitmap()
        dreamView = null
        super.onDetachedFromWindow()
    }

    override fun onDestroy() {
        started = false
        choreographer.removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(statusTicker)
        decoder.shutdownNow()
        stopVideo()
        releaseOutputSurface()
        releaseBitmap()
        super.onDestroy()
    }

    private fun readPreferences() {
        rotationSeconds = Prefs.seconds(this)
        clockwise = Prefs.clockwise(this)
        rotationEnabled = Prefs.chargingRotationEnabled(this)
        zoom = Prefs.chargingZoom(this)
        offsetX = Prefs.chargingX(this)
        offsetY = Prefs.chargingY(this)
        showInfo = Prefs.chargingInfo(this)
        videoMode = Prefs.chargingMode(this) == Prefs.MODE_VIDEO && VideoFiles.hasCharging(this)
    }

    private fun startVideo(width: Int, height: Int) {
        if (!started || !videoMode || videoRenderer != null) return
        val surface = outputSurface ?: return
        if (!surface.isValid) return
        val file = VideoFiles.chargingFile(this)
        if (!file.exists()) return
        val transform = GlVideoRenderer.Transform(
            rotationDegrees = Prefs.chargingVideoRotation(this),
            zoom = zoom,
            offsetX = offsetX,
            offsetY = offsetY,
            fitMode = Prefs.chargingFit(this)
        )
        val renderer = GlVideoRenderer(this, surface, file, width.coerceAtLeast(1), height.coerceAtLeast(1), transform) {
            Log.e("GebraCharging", "Charging video: $it")
        }
        videoRenderer = renderer
        renderer.start()
    }

    private fun stopVideo() {
        val previous = videoRenderer
        videoRenderer = null
        previous?.release()
    }

    private fun releaseOutputSurface() {
        try { outputSurface?.release() } catch (_: Exception) { }
        outputSurface = null
    }

    private fun loadBitmap() {
        if (bitmap != null || videoMode) return
        val generation = ++loadGeneration
        decoder.execute {
            val decoded = try { BitmapStore.acquire(this@OrbitChargingDreamService, charging = true) } catch (_: Exception) { null }
            mainHandler.post {
                if (!started || videoMode || generation != loadGeneration) {
                    BitmapStore.release(decoded)
                } else {
                    bitmap = decoded
                    dreamView?.invalidate()
                    if (rotationEnabled && started && !videoMode) {
                        previousFrameNanos = 0L
                        choreographer.removeFrameCallback(frameCallback)
                        choreographer.postFrameCallback(frameCallback)
                    }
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

    private inner class ChargingView : View(this@OrbitChargingDreamService) {
        private val infoPanelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99050A12.toInt() }
        private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f * resources.displayMetrics.density
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            setShadowLayer(5f * resources.displayMetrics.density, 0f, 2f * resources.displayMetrics.density, Color.BLACK)
        }
        private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2EAF5.toInt()
            textSize = 13f * resources.displayMetrics.density
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        private val panelBounds = RectF()
        private var cachedTimeText = ""
        private var cachedDateText = ""
        private var cachedBattery = -1
        private var lastTimeRead = 0L
        private var lastBatteryRead = 0L

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            if (!videoMode) {
                val period = rotationSeconds.toLong() * NANOS_PER_SECOND
                val progress = if (rotationEnabled) elapsedNanos.toDouble() / period.toDouble() else 0.0
                val direction = if (clockwise) 1.0 else -1.0
                val angle = (progress * 360.0 * direction).toFloat()
                OrbitRenderer.draw(canvas, bitmap, w, h, angle, zoom, imagePaint, offsetX, offsetY)
            }
            if (showInfo) drawChargingInfo(canvas, w, h)
        }

        private fun drawChargingInfo(canvas: Canvas, w: Float, h: Float) {
            val density = resources.displayMetrics.density
            val nowMillis = System.currentTimeMillis()
            if (nowMillis - lastTimeRead >= 1_000L || cachedTimeText.isEmpty()) {
                val now = Date(nowMillis)
                cachedTimeText = DateFormat.getTimeFormat(this@OrbitChargingDreamService).format(now)
                cachedDateText = DateFormat.getDateFormat(this@OrbitChargingDreamService).format(now)
                lastTimeRead = nowMillis
            }
            if (nowMillis - lastBatteryRead >= 15_000L || lastBatteryRead == 0L) {
                cachedBattery = batteryPercent()
                lastBatteryRead = nowMillis
            }
            val detail = if (cachedBattery >= 0) "CHARGING  ·  $cachedBattery%" else "CHARGING"
            val panelHeight = 112f * density
            val margin = 18f * density
            val slot = (nowMillis / 60_000L % 4L).toInt()
            val panelWidth = w - 2f * margin
            val panelLeft = when (slot) {
                1 -> margin
                2 -> w - panelWidth - margin
                3 -> margin
                else -> (w - panelWidth) / 2f
            }
            val panelTop = if (slot >= 2) margin + 36f * density else h - panelHeight - margin
            panelBounds.set(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight)
            canvas.drawRoundRect(panelBounds, 20f * density, 20f * density, infoPanelPaint)
            val textCenter = panelLeft + panelWidth / 2f
            canvas.drawText(cachedTimeText, textCenter, panelTop + 52f * density, clockPaint)
            canvas.drawText("$cachedDateText   ·   $detail", textCenter, panelTop + 82f * density, detailPaint)
        }

        private fun batteryPercent(): Int {
            val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            return if (level >= 0) (level * 100 / scale).coerceIn(0, 100) else -1
        }
    }

    companion object {
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val MAX_FRAME_DELTA_NS = 100_000_000L
    }
}
