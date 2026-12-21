package com.mikari.orbitwallpaper

import android.app.BatteryManager
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.text.format.DateFormat
import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import java.util.Date
import java.util.concurrent.Executors

/** Charging screensaver. Uses a still image (optionally rotating) or a separate looping video. */
class OrbitChargingDreamService : DreamService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val decoder = Executors.newSingleThreadExecutor()
    private val choreographer by lazy(LazyThreadSafetyMode.NONE) { Choreographer.getInstance() }
    private var dreamView: ChargingView? = null
    private var surfaceView: SurfaceView? = null
    private var bitmap: android.graphics.Bitmap? = null
    private var videoPlayer: MediaPlayer? = null
    private var surfaceReady = false
    private var rotationSeconds = 60
    private var clockwise = true
    private var rotationEnabled = false
    private var zoom = 1f
    private var showInfo = true
    private var elapsedNanos = 0L
    private var previousFrameNanos = 0L
    private var started = false
    private var loadGeneration = 0
    private var videoMode = false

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
            if (!started || !showInfo) return
            dreamView?.invalidate()
            mainHandler.postDelayed(this, 1_000L)
        }
    }

    private val surfaceCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) {
            surfaceReady = true
            if (started && videoMode) startVideo()
        }
        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
        override fun surfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            stopVideo()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setInteractive(false)
        setFullscreen(true)
        setScreenBright(false)
        window?.decorView?.setBackgroundColor(Color.BLACK)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        surfaceView = SurfaceView(this).apply {
            visibility = View.GONE
            holder.setFormat(android.graphics.PixelFormat.OPAQUE)
            holder.addCallback(surfaceCallback)
            isFocusable = false
        }
        root.addView(surfaceView, FrameLayout.LayoutParams(-1, -1))
        dreamView = ChargingView()
        root.addView(dreamView, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        readPreferences()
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

        if (videoMode) {
            releaseBitmap()
            surfaceView?.visibility = View.VISIBLE
            startVideo()
        } else {
            surfaceView?.visibility = View.GONE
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
        surfaceView?.holder?.removeCallback(surfaceCallback)
        stopVideo()
        releaseBitmap()
        dreamView = null
        surfaceView = null
        super.onDetachedFromWindow()
    }

    override fun onDestroy() {
        started = false
        choreographer.removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(statusTicker)
        decoder.shutdownNow()
        stopVideo()
        releaseBitmap()
        super.onDestroy()
    }

    private fun readPreferences() {
        rotationSeconds = Prefs.seconds(this).coerceIn(15, 600)
        clockwise = Prefs.clockwise(this)
        rotationEnabled = Prefs.chargingRotationEnabled(this)
        zoom = Prefs.chargingZoom(this).coerceIn(MIN_ZOOM, MAX_ZOOM)
        showInfo = Prefs.chargingInfo(this)
        videoMode = VideoFiles.hasCharging(this)
    }

    private fun startVideo() {
        if (!started || !videoMode || !surfaceReady || videoPlayer != null) return
        val file = VideoFiles.chargingFile(this)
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
            player.setDisplay(surfaceView?.holder)
            player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
            player.setOnPreparedListener { prepared ->
                if (videoPlayer === prepared && started && surfaceReady) {
                    try { prepared.start() } catch (_: IllegalStateException) { stopVideo() }
                } else if (videoPlayer === prepared) {
                    stopVideo()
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

    private fun loadBitmap() {
        if (bitmap != null || videoMode) return
        val generation = ++loadGeneration
        decoder.execute {
            val decoded = try { BitmapStore.acquire(this@OrbitChargingDreamService) } catch (_: Exception) { null }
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
            if (videoMode) canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            if (!videoMode) {
                val period = rotationSeconds.toLong() * NANOS_PER_SECOND
                val progress = if (rotationEnabled) elapsedNanos.toDouble() / period.toDouble() else 0.0
                val direction = if (clockwise) 1.0 else -1.0
                val angle = (progress * 360.0 * direction).toFloat()
                OrbitRenderer.draw(canvas, bitmap, w, h, angle, zoom, imagePaint)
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
            val minuteSlot = (nowMillis / 60_000L % 4L).toInt()
            val panelWidth = w - 2f * margin
            val panelLeft = when (minuteSlot) {
                1 -> margin
                2 -> w - panelWidth - margin
                3 -> margin
                else -> (w - panelWidth) / 2f
            }
            val panelTop = if (minuteSlot >= 2) margin + 36f * density else h - panelHeight - margin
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
        private const val MIN_ZOOM = 0.5f
        private const val MAX_ZOOM = 2.0f
    }
}
