package com.mikari.orbitwallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object ImageFiles {
    const val NASA_IMAGE_URL = "https://assets.science.nasa.gov/dynamicimage/assets/science/missions/rst/releases/2026/12/STScI-01M9127D0NP9VQR3GVYXKY7AYM.jpg?fit=clip&h=2000&w=2000"
    private const val IMAGE_NAME = "active_wallpaper_image"
    private const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L

    fun file(context: Context): File = File(context.filesDir, IMAGE_NAME)
    fun exists(context: Context): Boolean = file(context).let { it.exists() && it.length() > 0L }

    fun copyUri(context: Context, uri: Uri) {
        val destination = File(context.filesDir, "$IMAGE_NAME.new")
        var total = 0L
        context.contentResolver.openInputStream(uri).use { nullableInput ->
            val input = requireNotNull(nullableInput) { "Tidak bisa membuka foto yang dipilih." }
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_IMPORT_BYTES) { "Ukuran foto melebihi 100 MB. Pilih versi yang lebih kecil." }
                    output.write(buffer, 0, count)
                }
                output.flush()
            }
        }
        require(total > 0L) { "File foto kosong." }
        validateImage(destination)
        val target = file(context)
        if (target.exists()) target.delete()
        check(destination.renameTo(target)) { "Gagal menyimpan foto." }
    }

    fun downloadNasa(context: Context) {
        val connection = (URL(NASA_IMAGE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OrbitWallpaper/1.0 (Android live wallpaper)")
        }
        val temporary = File(context.filesDir, "$IMAGE_NAME.download")
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Server NASA merespons HTTP ${connection.responseCode}.")
            }
            val declaredLength = connection.contentLengthLong
            if (declaredLength > MAX_IMPORT_BYTES) throw IllegalStateException("Gambar terlalu besar untuk diunduh di perangkat ini.")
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
            if (total == 0L) throw IllegalStateException("Unduhan NASA kosong.")
            validateImage(temporary)
            val target = file(context)
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) throw IllegalStateException("Gagal menyimpan gambar NASA.")
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    fun decodeForWallpaper(context: Context): Bitmap? {
        val image = file(context)
        if (!image.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(image.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 4096 || bounds.outHeight / sample > 4096 ||
            (bounds.outWidth.toLong() / sample) * (bounds.outHeight.toLong() / sample) > 12_000_000L) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(image.absolutePath, options)
    }

    private fun validateImage(file: File) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw IllegalArgumentException("File yang dipilih bukan gambar yang didukung.")
        }
    }
}
