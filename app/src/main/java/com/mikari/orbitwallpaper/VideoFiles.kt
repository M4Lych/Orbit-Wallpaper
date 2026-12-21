package com.mikari.orbitwallpaper

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** Stores separate, app-private video sources for Home Screen and Charging Display. */
object VideoFiles {
    private const val HOME_VIDEO = "home_wallpaper_video"
    private const val CHARGING_VIDEO = "charging_wallpaper_video"
    private const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L

    fun homeFile(context: Context) = File(context.filesDir, HOME_VIDEO)
    fun chargingFile(context: Context) = File(context.filesDir, CHARGING_VIDEO)
    fun hasHome(context: Context) = homeFile(context).let { it.exists() && it.length() > 0L }
    fun hasCharging(context: Context) = chargingFile(context).let { it.exists() && it.length() > 0L }

    fun copyHome(context: Context, uri: Uri) = copyAndValidate(context, uri, homeFile(context))
    fun copyCharging(context: Context, uri: Uri) = copyAndValidate(context, uri, chargingFile(context))

    fun clearHome(context: Context) { homeFile(context).delete() }
    fun clearCharging(context: Context) { chargingFile(context).delete() }

    private fun copyAndValidate(context: Context, uri: Uri, target: File) {
        val temp = File(context.filesDir, target.name + ".new")
        var total = 0L
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Tidak bisa membuka video yang dipilih.")
            input.use { source ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_IMPORT_BYTES) { "Ukuran video melebihi 100 MB. Pilih video yang lebih kecil." }
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            require(total > 0L) { "File video kosong." }
            validateVideo(temp)
            if (target.exists()) target.delete()
            check(temp.renameTo(target)) { "Gagal menyimpan video." }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun validateVideo(file: File) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            require(width > 0 && height > 0 && duration > 0L) {
                "File tidak terbaca sebagai video. Coba MP4 dengan video H.264."
            }
        } catch (error: Exception) {
            throw IllegalArgumentException(error.message ?: "Video tidak didukung oleh perangkat.")
        } finally {
            try { retriever.release() } catch (_: Exception) { }
        }
    }
}
