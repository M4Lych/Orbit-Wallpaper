package com.mikari.orbitwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.hypot
import kotlin.math.min

/** Shared one-bitmap drawing logic for both the Home wallpaper and charging screensaver. */
object OrbitRenderer {
    fun draw(
        canvas: Canvas,
        bitmap: Bitmap?,
        width: Float,
        height: Float,
        angleDegrees: Float,
        zoom: Float,
        imagePaint: Paint
    ) {
        // The opaque canvas replaces the previous frame and never reveals the old wallpaper.
        canvas.drawColor(Color.BLACK)
        val image = bitmap ?: return
        if (image.isRecycled || image.width <= 0 || image.height <= 0 || width <= 0f || height <= 0f) return

        // 1.0x covers the screen corners throughout a complete turn. Values below 1.0x
        // intentionally zoom out; the uncovered area is the opaque black canvas.
        val diagonal = hypot(width.toDouble(), height.toDouble()).toFloat()
        val shortestSide = min(image.width, image.height).toFloat()
        val scale = (diagonal / shortestSide) * zoom.coerceIn(0.5f, 2.0f) * EDGE_OVERDRAW
        val drawWidth = image.width * scale
        val drawHeight = image.height * scale
        val cx = width / 2f
        val cy = height / 2f
        val destination = RectF(
            cx - drawWidth / 2f,
            cy - drawHeight / 2f,
            cx + drawWidth / 2f,
            cy + drawHeight / 2f
        )
        canvas.save()
        canvas.rotate(angleDegrees, cx, cy)
        canvas.drawBitmap(image, null, destination, imagePaint)
        canvas.restore()
    }

    private const val EDGE_OVERDRAW = 1.015f
}
