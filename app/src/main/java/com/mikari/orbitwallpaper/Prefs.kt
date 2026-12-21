package com.mikari.orbitwallpaper

import android.content.Context

object Prefs {
    private const val FILE = "orbit_wallpaper_settings"
    private const val KEY_SECONDS = "rotation_seconds"
    private const val KEY_CLOCKWISE = "clockwise"
    private const val KEY_ZOOM = "image_zoom"

    fun seconds(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY_SECONDS, 60)

    fun setSeconds(context: Context, value: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(KEY_SECONDS, value).apply()
    }

    fun clockwise(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_CLOCKWISE, true)

    fun setClockwise(context: Context, value: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_CLOCKWISE, value).apply()
    }

    /** 1.0 is the minimum scale that keeps the image full-screen throughout a full turn. */
    fun zoom(context: Context): Float =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getFloat(KEY_ZOOM, 1.0f)

    fun setZoom(context: Context, value: Float) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putFloat(KEY_ZOOM, value.coerceIn(1.0f, 2.0f)).apply()
    }
}
