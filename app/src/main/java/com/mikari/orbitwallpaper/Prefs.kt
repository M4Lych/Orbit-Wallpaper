package com.mikari.orbitwallpaper

import android.content.Context

object Prefs {
    private const val FILE = "orbit_wallpaper_settings"
    private const val KEY_SECONDS = "rotation_seconds"
    private const val KEY_CLOCKWISE = "clockwise"
    private const val KEY_DIM_BACKGROUND = "dim_background"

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

    fun dimBackground(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_DIM_BACKGROUND, true)

    fun setDimBackground(context: Context, value: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_DIM_BACKGROUND, value).apply()
    }
}
