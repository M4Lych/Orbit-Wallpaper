package com.mikari.orbitwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.hypot
import kotlin.math.min

/** Canvas renderer for still photos. A fresh opaque frame always replaces the previous frame. */
object OrbitRenderer {
    fun draw(
        canvas: Canvas,
        bitmap: Bitmap?,
        width: Float,
        height: Float,
        angleDegrees: Float,
        zoom: Float,
        imagePaint: Paint,
        offsetX: Float = 0f,
        offsetY: Float = 0f
    ) {
        canvas.drawColor(Color.BLACK)
        val image = bitmap ?: return
        if (image.isRecycled || image.width <= 0 || image.height <= 0 || width <= 0f || height <= 0f) return
        val diagonal = hypot(width.toDouble(), height.toDouble()).toFloat()
        val shortestSide = min(image.width, image.height).toFloat()
        val scale = (diagonal / shortestSide) * zoom.coerceIn(0.5f, 2.0f) * EDGE_OVERDRAW
        val drawWidth = image.width * scale
        val drawHeight = image.height * scale
        val cx = width / 2f + offsetX.coerceIn(-0.5f, 0.5f) * width
        val cy = height / 2f + offsetY.coerceIn(-0.5f, 0.5f) * height
        val destination = RectF(cx - drawWidth / 2f, cy - drawHeight / 2f, cx + drawWidth / 2f, cy + drawHeight / 2f)
        canvas.save()
        canvas.rotate(angleDegrees, cx, cy)
        canvas.drawBitmap(image, null, destination, imagePaint)
        canvas.restore()
    }

    private const val EDGE_OVERDRAW = 1.015f
}
