package com.mikari.orbitwallpaper

import android.content.Context

object Prefs {
    private const val FILE = "orbit_wallpaper_settings"
    private const val KEY_SECONDS = "rotation_seconds"
    private const val KEY_CLOCKWISE = "clockwise"
    private const val KEY_ZOOM = "image_zoom"
    private const val KEY_CHARGING_ZOOM = "charging_image_zoom"
    private const val KEY_CHARGING_INFO = "charging_show_info"
    private const val KEY_HOME_ROTATION = "home_rotation_enabled"
    private const val KEY_CHARGING_ROTATION = "charging_rotation_enabled"

    fun seconds(context: Context): Int = prefs(context).getInt(KEY_SECONDS, 60)
    fun setSeconds(context: Context, value: Int) = prefs(context).edit().putInt(KEY_SECONDS, value.coerceIn(15, 600)).apply()

    fun clockwise(context: Context): Boolean = prefs(context).getBoolean(KEY_CLOCKWISE, true)
    fun setClockwise(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_CLOCKWISE, value).apply()

    /** Values below 1.0 zoom out and may expose the solid black canvas, never the old wallpaper. */
    fun zoom(context: Context): Float = prefs(context).getFloat(KEY_ZOOM, 1.0f)
    fun setZoom(context: Context, value: Float) = prefs(context).edit().putFloat(KEY_ZOOM, value.coerceIn(MIN_ZOOM, MAX_ZOOM)).apply()

    fun chargingZoom(context: Context): Float = prefs(context).getFloat(KEY_CHARGING_ZOOM, 1.0f)
    fun setChargingZoom(context: Context, value: Float) = prefs(context).edit().putFloat(KEY_CHARGING_ZOOM, value.coerceIn(MIN_ZOOM, MAX_ZOOM)).apply()

    fun chargingInfo(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_INFO, true)
    fun setChargingInfo(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_CHARGING_INFO, value).apply()

    /** Optional 360-degree rotation is supported for still-image sources. */
    fun homeRotationEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_HOME_ROTATION, false)
    fun setHomeRotationEnabled(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_HOME_ROTATION, value).apply()

    fun chargingRotationEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_ROTATION, false)
    fun setChargingRotationEnabled(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_CHARGING_ROTATION, value).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private const val MIN_ZOOM = 0.5f
    private const val MAX_ZOOM = 2.0f
}
