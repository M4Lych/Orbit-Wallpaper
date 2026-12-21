package com.mikari.orbitwallpaper

import android.content.Context
import android.graphics.Bitmap

/**
 * Process-wide, reference-counted bitmap cache shared by the Home wallpaper and charging dream.
 * Both surfaces use the same decoded bitmap whenever their lifecycles overlap.
 */
object BitmapStore {
    private val lock = Any()
    private var cached: Bitmap? = null
    private var references = 0
    private var cachedModified = -1L
    private var cachedLength = -1L
    private var invalidated = false

    fun acquire(context: Context): Bitmap? = synchronized(lock) {
        val file = ImageFiles.file(context)
        if (!file.exists() || file.length() <= 0L) return@synchronized null

        val modified = file.lastModified()
        val length = file.length()
        val existing = cached
        val matches = existing != null && !existing.isRecycled &&
            cachedModified == modified && cachedLength == length && !invalidated

        if (matches) {
            references++
            return@synchronized existing
        }

        // Do not decode a second large bitmap while another surface still owns the old one.
        if (existing != null && !existing.isRecycled && references > 0) {
            references++
            return@synchronized existing
        }

        recycleCachedLocked()
        val decoded = ImageFiles.decodeForWallpaper(context) ?: return@synchronized null
        cached = decoded
        cachedModified = modified
        cachedLength = length
        invalidated = false
        references = 1
        decoded
    }

    fun release(bitmap: Bitmap?) = synchronized(lock) {
        if (bitmap == null) return@synchronized
        if (bitmap === cached && references > 0) references--
        if (references == 0 && invalidated) recycleCachedLocked()
    }

    /** Call after replacing the source image. An in-use bitmap is retained until its final release. */
    fun invalidate() = synchronized(lock) {
        invalidated = true
        if (references == 0) recycleCachedLocked()
    }

    private fun recycleCachedLocked() {
        cached?.let { if (!it.isRecycled) it.recycle() }
        cached = null
        references = 0
        cachedModified = -1L
        cachedLength = -1L
        invalidated = false
    }
}
