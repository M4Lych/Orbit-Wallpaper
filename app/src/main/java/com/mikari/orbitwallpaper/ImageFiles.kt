package com.mikari.orbitwallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Keeps Home and Charging photos independent, while migrating the old shared image transparently. */
object ImageFiles {
    const val NASA_IMAGE_URL = "https://assets.science.nasa.gov/dynamicimage/assets/science/missions/rst/releases/2026/12/STScI-01M9127D0NP9VQR3GVYXKY7AYM.jpg?fit=clip&h=2000&w=2000"
    private const val HOME_NAME = "home_wallpaper_image"
    private const val CHARGING_NAME = "charging_wallpaper_image"
    private const val LEGACY_NAME = "active_wallpaper_image"
    private const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L

    fun homeFile(context: Context) = File(context.filesDir, HOME_NAME)
    fun chargingFile(context: Context) = File(context.filesDir, CHARGING_NAME)
    private fun legacyFile(context: Context) = File(context.filesDir, LEGACY_NAME)

    /** Effective source file; Charging falls back to Home if no separate charging image exists. */
    fun sourceFile(context: Context, charging: Boolean): File? {
        val specific = if (charging) chargingFile(context) else homeFile(context)
        if (specific.isFile && specific.length() > 0L) return specific
        if (charging) {
            val home = homeFile(context)
            if (home.isFile && home.length() > 0L) return home
        }
        val legacy = legacyFile(context)
        if (legacy.isFile && legacy.length() > 0L) return legacy
        return null
    }

    fun exists(context: Context, charging: Boolean = false): Boolean = sourceFile(context, charging) != null

    fun copyUri(context: Context, uri: Uri, charging: Boolean = false) {
        val target = if (charging) chargingFile(context) else homeFile(context)
        val temporary = File(context.filesDir, target.name + ".new")
        var total = 0L
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Tidak bisa membuka foto yang dipilih.")
            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_IMPORT_BYTES) { "Ukuran foto melebihi 100 MB. Pilih versi yang lebih kecil." }
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            require(total > 0L) { "File foto kosong." }
            validateImage(temporary)
            if (target.exists() && !target.delete()) throw IllegalStateException("Tidak bisa mengganti foto lama.")
            check(temporary.renameTo(target)) { "Gagal menyimpan foto." }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    fun downloadNasa(context: Context, charging: Boolean = false) {
        val target = if (charging) chargingFile(context) else homeFile(context)
        val temporary = File(context.filesDir, target.name + ".download")
        val connection = (URL(NASA_IMAGE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Gebra/1.4 (Android live wallpaper)")
        }
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) throw IllegalStateException("Server NASA merespons HTTP ${connection.responseCode}.")
            if (connection.contentLengthLong > MAX_IMPORT_BYTES) throw IllegalStateException("Gambar melebihi batas 100 MB.")
            var total = 0L
            connection.inputStream.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_IMPORT_BYTES) throw IllegalStateException("Unduhan melebihi batas 100 MB.")
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            if (total <= 0L) throw IllegalStateException("Unduhan NASA kosong.")
            validateImage(temporary)
            if (target.exists() && !target.delete()) throw IllegalStateException("Tidak bisa mengganti foto lama.")
            if (!temporary.renameTo(target)) throw IllegalStateException("Gagal menyimpan gambar NASA.")
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    fun decodeForWallpaper(context: Context, charging: Boolean = false): Bitmap? {
        val image = sourceFile(context, charging) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(image.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 4096 || bounds.outHeight / sample > 4096 ||
            (bounds.outWidth.toLong() / sample) * (bounds.outHeight.toLong() / sample) > 12_000_000L) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
        return BitmapFactory.decodeFile(image.absolutePath, options)
    }

    private fun validateImage(file: File) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) throw IllegalArgumentException("File yang dipilih bukan gambar yang didukung.")
    }
}
