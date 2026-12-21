package com.mikari.orbitwallpaper

import android.content.Context

/** Persistent, independent preferences for the Home Screen and Charging Display. */
object Prefs {
    const val MODE_IMAGE = "image"
    const val MODE_VIDEO = "video"
    const val FIT_COVER = 0
    const val FIT_CONTAIN = 1

    private const val FILE = "orbit_wallpaper_settings"
    private const val KEY_SECONDS = "rotation_seconds"
    private const val KEY_CLOCKWISE = "clockwise"
    private const val KEY_HOME_ZOOM = "image_zoom"
    private const val KEY_CHARGING_ZOOM = "charging_image_zoom"
    private const val KEY_HOME_ROTATE_IMAGE = "home_rotation_enabled"
    private const val KEY_CHARGING_ROTATE_IMAGE = "charging_rotation_enabled"
    private const val KEY_CHARGING_INFO = "charging_show_info"
    private const val KEY_HOME_MODE = "home_media_mode"
    private const val KEY_CHARGING_MODE = "charging_media_mode"
    private const val KEY_HOME_VIDEO_ROTATION = "home_video_rotation"
    private const val KEY_CHARGING_VIDEO_ROTATION = "charging_video_rotation"
    private const val KEY_HOME_X = "home_center_x"
    private const val KEY_HOME_Y = "home_center_y"
    private const val KEY_CHARGING_X = "charging_center_x"
    private const val KEY_CHARGING_Y = "charging_center_y"
    private const val KEY_HOME_FIT = "home_fit_mode"
    private const val KEY_CHARGING_FIT = "charging_fit_mode"
    private const val KEY_THEME = "app_theme"

    fun seconds(context: Context): Int = prefs(context).getInt(KEY_SECONDS, 60).coerceIn(15, 600)
    fun setSeconds(context: Context, value: Int) { prefs(context).edit().putInt(KEY_SECONDS, value.coerceIn(15, 600)).apply() }
    fun clockwise(context: Context): Boolean = prefs(context).getBoolean(KEY_CLOCKWISE, true)
    fun setClockwise(context: Context, value: Boolean) { prefs(context).edit().putBoolean(KEY_CLOCKWISE, value).apply() }

    // When upgrading from v1.3.x, infer the old implicit video mode once if a saved video exists.
    fun homeMode(context: Context): String = prefs(context).getString(KEY_HOME_MODE, null)
        ?: if (VideoFiles.hasHome(context)) MODE_VIDEO else MODE_IMAGE
    fun setHomeMode(context: Context, value: String) { prefs(context).edit().putString(KEY_HOME_MODE, normalizedMode(value)).apply() }
    fun chargingMode(context: Context): String = prefs(context).getString(KEY_CHARGING_MODE, null)
        ?: if (VideoFiles.hasCharging(context)) MODE_VIDEO else MODE_IMAGE
    fun setChargingMode(context: Context, value: String) { prefs(context).edit().putString(KEY_CHARGING_MODE, normalizedMode(value)).apply() }

    fun homeRotationEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_HOME_ROTATE_IMAGE, false)
    fun setHomeRotationEnabled(context: Context, value: Boolean) { prefs(context).edit().putBoolean(KEY_HOME_ROTATE_IMAGE, value).apply() }
    fun chargingRotationEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_ROTATE_IMAGE, false)
    fun setChargingRotationEnabled(context: Context, value: Boolean) { prefs(context).edit().putBoolean(KEY_CHARGING_ROTATE_IMAGE, value).apply() }

    fun zoom(context: Context): Float = prefs(context).getFloat(KEY_HOME_ZOOM, 1f).coerceIn(MIN_ZOOM, MAX_ZOOM)
    fun setZoom(context: Context, value: Float) { prefs(context).edit().putFloat(KEY_HOME_ZOOM, value.coerceIn(MIN_ZOOM, MAX_ZOOM)).apply() }
    fun chargingZoom(context: Context): Float = prefs(context).getFloat(KEY_CHARGING_ZOOM, 1f).coerceIn(MIN_ZOOM, MAX_ZOOM)
    fun setChargingZoom(context: Context, value: Float) { prefs(context).edit().putFloat(KEY_CHARGING_ZOOM, value.coerceIn(MIN_ZOOM, MAX_ZOOM)).apply() }

    fun homeVideoRotation(context: Context): Int = prefs(context).getInt(KEY_HOME_VIDEO_ROTATION, 0).coerceIn(0, 360)
    fun setHomeVideoRotation(context: Context, value: Int) { prefs(context).edit().putInt(KEY_HOME_VIDEO_ROTATION, value.coerceIn(0, 360)).apply() }
    fun chargingVideoRotation(context: Context): Int = prefs(context).getInt(KEY_CHARGING_VIDEO_ROTATION, 0).coerceIn(0, 360)
    fun setChargingVideoRotation(context: Context, value: Int) { prefs(context).edit().putInt(KEY_CHARGING_VIDEO_ROTATION, value.coerceIn(0, 360)).apply() }

    // Position offsets are normalized fractions of the viewport; -0.5..0.5 moves by up to half a screen.
    fun homeX(context: Context): Float = prefs(context).getFloat(KEY_HOME_X, 0f).coerceIn(-0.5f, 0.5f)
    fun setHomeX(context: Context, value: Float) { prefs(context).edit().putFloat(KEY_HOME_X, value.coerceIn(-0.5f, 0.5f)).apply() }
    fun homeY(context: Context): Float = prefs(context).getFloat(KEY_HOME_Y, 0f).coerceIn(-0.5f, 0.5f)
    fun setHomeY(context: Context, value: Float) { prefs(context).edit().putFloat(KEY_HOME_Y, value.coerceIn(-0.5f, 0.5f)).apply() }
    fun chargingX(context: Context): Float = prefs(context).getFloat(KEY_CHARGING_X, 0f).coerceIn(-0.5f, 0.5f)
    fun setChargingX(context: Context, value: Float) { prefs(context).edit().putFloat(KEY_CHARGING_X, value.coerceIn(-0.5f, 0.5f)).apply() }
    fun chargingY(context: Context): Float = prefs(context).getFloat(KEY_CHARGING_Y, 0f).coerceIn(-0.5f, 0.5f)
    fun setChargingY(context: Context, value: Float) { prefs(context).edit().putFloat(KEY_CHARGING_Y, value.coerceIn(-0.5f, 0.5f)).apply() }

    fun homeFit(context: Context): Int = prefs(context).getInt(KEY_HOME_FIT, FIT_COVER).coerceIn(FIT_COVER, FIT_CONTAIN)
    fun setHomeFit(context: Context, value: Int) { prefs(context).edit().putInt(KEY_HOME_FIT, value.coerceIn(FIT_COVER, FIT_CONTAIN)).apply() }
    fun chargingFit(context: Context): Int = prefs(context).getInt(KEY_CHARGING_FIT, FIT_COVER).coerceIn(FIT_COVER, FIT_CONTAIN)
    fun setChargingFit(context: Context, value: Int) { prefs(context).edit().putInt(KEY_CHARGING_FIT, value.coerceIn(FIT_COVER, FIT_CONTAIN)).apply() }

    fun chargingInfo(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_INFO, true)
    fun setChargingInfo(context: Context, value: Boolean) { prefs(context).edit().putBoolean(KEY_CHARGING_INFO, value).apply() }
    fun theme(context: Context): String = prefs(context).getString(KEY_THEME, "light") ?: "light"
    fun setTheme(context: Context, value: String) { prefs(context).edit().putString(KEY_THEME, if (value == "dark") "dark" else "light").apply() }

    private fun normalizedMode(value: String) = if (value == MODE_VIDEO) MODE_VIDEO else MODE_IMAGE
    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private const val MIN_ZOOM = 0.5f
    private const val MAX_ZOOM = 2.0f
}
