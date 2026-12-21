package com.mikari.orbitwallpaper

import android.content.Context
import android.graphics.Bitmap

/** Per-file, reference-counted bitmap cache; Home and Charging can use different photos. */
object BitmapStore {
    private data class Entry(
        val key: String,
        val bitmap: Bitmap,
        val modified: Long,
        val length: Long,
        var refs: Int = 0,
        var invalidated: Boolean = false
    )

    private val lock = Any()
    private val entries = mutableMapOf<String, Entry>()

    fun acquire(context: Context, charging: Boolean = false): Bitmap? = synchronized(lock) {
        val file = ImageFiles.sourceFile(context, charging) ?: return@synchronized null
        val key = file.absolutePath
        val modified = file.lastModified()
        val length = file.length()
        val current = entries[key]
        if (current != null && !current.bitmap.isRecycled && current.modified == modified && current.length == length && !current.invalidated) {
            current.refs++
            return@synchronized current.bitmap
        }
        if (current != null && current.refs > 0 && !current.bitmap.isRecycled) {
            current.refs++
            return@synchronized current.bitmap
        }
        current?.bitmap?.let { if (!it.isRecycled) it.recycle() }
        entries.remove(key)
        val decoded = ImageFiles.decodeForWallpaper(context, charging) ?: return@synchronized null
        entries[key] = Entry(key, decoded, modified, length, refs = 1)
        decoded
    }

    fun release(bitmap: Bitmap?) = synchronized(lock) {
        if (bitmap == null) return@synchronized
        val entry = entries.values.firstOrNull { it.bitmap === bitmap } ?: return@synchronized
        if (entry.refs > 0) entry.refs--
        if (entry.refs == 0 && entry.invalidated) {
            if (!entry.bitmap.isRecycled) entry.bitmap.recycle()
            entries.remove(entry.key)
        }
    }

    fun invalidate() = synchronized(lock) {
        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            entry.invalidated = true
            if (entry.refs == 0) {
                if (!entry.bitmap.isRecycled) entry.bitmap.recycle()
                iterator.remove()
            }
        }
    }
}
