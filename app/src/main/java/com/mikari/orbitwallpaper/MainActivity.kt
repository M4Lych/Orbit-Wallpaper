package com.mikari.orbitwallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private lateinit var statusText: TextView
    private lateinit var speedText: TextView
    private lateinit var directionButton: Button
    private lateinit var homeZoomText: TextView
    private lateinit var chargingZoomText: TextView
    private lateinit var homeVideoStatus: TextView
    private lateinit var chargingVideoStatus: TextView
    private val speeds = intArrayOf(15, 20, 30, 45, 60, 90, 120, 180, 300, 600)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 13, 24)
        window.navigationBarColor = Color.rgb(8, 13, 24)
        buildUi()
        refreshStatus()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(24))
            setBackgroundColor(Color.rgb(8, 13, 24))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        content.addView(text("LIVE WALLPAPER STUDIO", 11, BLUE, true).apply { letterSpacing = 0.14f }, matchWrap())
        content.addView(text("Orbit Wallpaper", 30, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(4))
        }, matchWrap())
        content.addView(text("Foto atau video kustom untuk Home Screen dan Charging Display.", 14, MUTED, false).apply {
            gravity = Gravity.CENTER
        }, matchWrap())

        val note = text(
            "Home Screen dan Charging Display dapat memakai gambar yang sama atau video yang dipilih secara terpisah. Video diputar berulang tanpa suara. Rotasi 360° tersedia sebagai opsi untuk gambar diam.",
            13, TEXT, false
        ).apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(Color.rgb(19, 29, 46), dp(14))
        }
        content.addView(note, matchWrap().apply { topMargin = dp(20) })

        content.addView(sectionTitle("1  ·  GAMBAR"), matchWrap().apply { topMargin = dp(24) })
        val nasaButton = actionButton("Unduh foto Carina Nebula dari NASA", false)
        content.addView(nasaButton, matchWrap().apply { topMargin = dp(10) })
        nasaButton.setOnClickListener { downloadNasa() }
        val chooseButton = actionButton("Pilih foto dari perangkat", false)
        content.addView(chooseButton, matchWrap().apply { topMargin = dp(9) })
        chooseButton.setOnClickListener { openImagePicker() }
        statusText = text("Belum ada gambar dipilih.", 12, MUTED, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        content.addView(statusText, matchWrap())

        val homeVideoButton = actionButton("Pilih video kustom untuk Home Screen", false)
        content.addView(homeVideoButton, matchWrap().apply { topMargin = dp(14) })
        homeVideoButton.setOnClickListener { openVideoPicker(REQUEST_HOME_VIDEO) }
        val clearHomeVideoButton = actionButton("Hapus video Home · kembali ke gambar", false)
        content.addView(clearHomeVideoButton, matchWrap().apply { topMargin = dp(7) })
        clearHomeVideoButton.setOnClickListener {
            VideoFiles.clearHome(this)
            refreshStatus()
            toast("Video Home dihapus. Mode gambar aktif kembali.")
        }
        homeVideoStatus = text("Belum ada video Home.", 12, MUTED, false).apply { setPadding(0, dp(7), 0, 0) }
        content.addView(homeVideoStatus, matchWrap())

        val homeRotationSwitch = Switch(this).apply {
            text = "Putar gambar Home 360°"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = Prefs.homeRotationEnabled(this@MainActivity)
            setPadding(0, dp(12), 0, dp(8))
            setOnCheckedChangeListener { _, checked ->
                Prefs.setHomeRotationEnabled(this@MainActivity, checked)
                toast(if (checked) "Rotasi Home aktif untuk mode gambar." else "Rotasi Home dimatikan.")
            }
        }
        content.addView(homeRotationSwitch, matchWrap())
        content.addView(text("Jika video Home dipilih, videonya bergerak sendiri dan pengaturan rotasi gambar tidak diterapkan.", 12, MUTED, false), matchWrap())

        content.addView(sectionTitle("2  ·  KECEPATAN PUTAR GAMBAR"), matchWrap().apply { topMargin = dp(26) })
        speedText = text("1 putaran setiap ${Prefs.seconds(this).toSpeedLabel()}", 16, Color.WHITE, true)
        content.addView(speedText, matchWrap().apply { topMargin = dp(12) })
        val speedSeek = styledSeekBar(speeds.lastIndex, speeds.indexOf(Prefs.seconds(this)).takeIf { it >= 0 } ?: 4)
        content.addView(speedSeek, matchWrap().apply { topMargin = dp(4) })
        speedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                val seconds = speeds[progress]
                Prefs.setSeconds(this@MainActivity, seconds)
                speedText.text = "1 putaran setiap ${seconds.toSpeedLabel()}"
            }
            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
        content.addView(text("Rentang 15 detik sampai 10 menit per putaran. Kecepatan ini dipakai ketika rotasi gambar diaktifkan.", 12, MUTED, false), matchWrap())

        content.addView(sectionTitle("3  ·  HOME SCREEN: JARAK / ZOOM"), matchWrap().apply { topMargin = dp(26) })
        homeZoomText = text("Skala ${zoomLabel(Prefs.zoom(this))}", 16, Color.WHITE, true)
        content.addView(homeZoomText, matchWrap().apply { topMargin = dp(12) })
        val homeZoomSeek = styledSeekBar(150, zoomProgress(Prefs.zoom(this)))
        content.addView(homeZoomSeek, matchWrap().apply { topMargin = dp(4) })
        homeZoomSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 0.5f + progress / 100f
                Prefs.setZoom(this@MainActivity, value)
                homeZoomText.text = "Skala ${zoomLabel(value)}"
            }
            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
        content.addView(text("Pengaturan zoom berlaku untuk mode gambar. Video otomatis memenuhi layar dengan pemotongan tengah (center-crop). Pada skala foto di bawah 1,00×, area di luar gambar berwarna hitam.", 12, MUTED, false), matchWrap())

        content.addView(sectionTitle("4  ·  ARAH ROTASI GAMBAR"), matchWrap().apply { topMargin = dp(24) })
        directionButton = actionButton("", false)
        content.addView(directionButton, matchWrap().apply { topMargin = dp(10) })
        directionButton.setOnClickListener {
            Prefs.setClockwise(this, !Prefs.clockwise(this))
            refreshButtons()
        }

        val apply = actionButton("Terapkan sebagai Live Wallpaper", true)
        content.addView(apply, matchWrap().apply { topMargin = dp(26) })
        apply.setOnClickListener { applyWallpaper() }
        content.addView(text("Pilih Home screen / Layar depan pada pratinjau sistem.", 12, MUTED, false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(10), dp(4), 0)
        }, matchWrap())

        // Charging screensaver configuration
        content.addView(sectionTitle("5  ·  CHARGING DISPLAY"), matchWrap().apply { topMargin = dp(32) })
        val chargeNote = text(
            "Saat HP sedang diisi daya dan layar masuk kondisi idle, Android dapat menampilkan Orbit sebagai screensaver. Kamu bisa memilih gambar atau video khusus untuk mode ini, terpisah dari Home Screen.",
            13, TEXT, false
        ).apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(Color.rgb(19, 29, 46), dp(14))
        }
        content.addView(chargeNote, matchWrap().apply { topMargin = dp(10) })

        val chargingVideoButton = actionButton("Pilih video kustom untuk Charging Display", false)
        content.addView(chargingVideoButton, matchWrap().apply { topMargin = dp(14) })
        chargingVideoButton.setOnClickListener { openVideoPicker(REQUEST_CHARGING_VIDEO) }
        val clearChargingVideoButton = actionButton("Hapus video Charging · kembali ke gambar", false)
        content.addView(clearChargingVideoButton, matchWrap().apply { topMargin = dp(7) })
        clearChargingVideoButton.setOnClickListener {
            VideoFiles.clearCharging(this)
            refreshStatus()
            toast("Video Charging dihapus. Mode gambar aktif kembali.")
        }
        chargingVideoStatus = text("Belum ada video Charging.", 12, MUTED, false).apply { setPadding(0, dp(7), 0, 0) }
        content.addView(chargingVideoStatus, matchWrap())

        val chargingRotationSwitch = Switch(this).apply {
            text = "Putar gambar Charging 360°"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = Prefs.chargingRotationEnabled(this@MainActivity)
            setPadding(0, dp(12), 0, dp(8))
            setOnCheckedChangeListener { _, checked ->
                Prefs.setChargingRotationEnabled(this@MainActivity, checked)
                toast(if (checked) "Rotasi Charging aktif untuk mode gambar." else "Rotasi Charging dimatikan.")
            }
        }
        content.addView(chargingRotationSwitch, matchWrap())
        content.addView(text("Jika video Charging dipilih, video akan diputar berulang tanpa suara. Rotasi 360° hanya berlaku untuk gambar diam.", 12, MUTED, false), matchWrap())

        chargingZoomText = text("Skala charging ${zoomLabel(Prefs.chargingZoom(this))}", 16, Color.WHITE, true)
        content.addView(chargingZoomText, matchWrap().apply { topMargin = dp(18) })
        val chargingZoomSeek = styledSeekBar(150, zoomProgress(Prefs.chargingZoom(this)))
        content.addView(chargingZoomSeek, matchWrap().apply { topMargin = dp(4) })
        chargingZoomSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 0.5f + progress / 100f
                Prefs.setChargingZoom(this@MainActivity, value)
                chargingZoomText.text = "Skala charging ${zoomLabel(value)}"
            }
            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
        content.addView(text("Zoom-out dan zoom-in berlaku untuk mode gambar Charging. Video otomatis memenuhi layar dengan pemotongan tengah (center-crop).", 12, MUTED, false), matchWrap())

        val infoSwitch = Switch(this).apply {
            text = "Tampilkan jam, tanggal, dan baterai"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = Prefs.chargingInfo(this@MainActivity)
            setPadding(0, dp(10), 0, dp(10))
            setOnCheckedChangeListener { _, checked -> Prefs.setChargingInfo(this@MainActivity, checked) }
        }
        content.addView(infoSwitch, matchWrap().apply { topMargin = dp(8) })

        val dreamSettings = actionButton("Buka pengaturan Screensaver Android", true)
        content.addView(dreamSettings, matchWrap().apply { topMargin = dp(16) })
        dreamSettings.setOnClickListener { openDreamSettings() }
        content.addView(text("Di Samsung: Pengaturan → Tampilan → Screensaver. Pilih Orbit Charging, lalu atur agar mulai saat mengisi daya. Pada beberapa versi One UI, nama atau letak menu bisa berbeda.", 12, MUTED, false).apply {
            setPadding(dp(4), dp(12), dp(4), 0)
        }, matchWrap())

        content.addView(text("Catatan: screensaver akan menyalakan panel dalam mode redup saat charging dan idle. Animasi tidak terlihat ketika panel benar-benar mati secara elektrik. Untuk OLED, gunakan kecerahan rendah dan jangan biarkan tampilan statis terlalu lama.", 11, Color.rgb(145, 160, 180), false).apply {
            setPadding(dp(4), dp(16), dp(4), 0)
        }, matchWrap())

        content.addView(text("NASA image credit: NASA, STScI, Caltech/IPAC. Image processing: Joseph DePasquale, Alyssa Pagan, Robert Hurt, Dario Fadda, Maxime Rizzo.", 10, Color.rgb(120, 137, 160), false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(26), dp(4), 0)
        }, matchWrap())

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)
        refreshButtons()
    }

    private fun styledSeekBar(maximum: Int, progressValue: Int) = SeekBar(this).apply {
        max = maximum
        progress = progressValue.coerceIn(0, maximum)
        progressTintList = android.content.res.ColorStateList.valueOf(BLUE)
        thumbTintList = android.content.res.ColorStateList.valueOf(BLUE)
    }

    private fun zoomProgress(value: Float): Int = ((value.coerceIn(0.5f, 2.0f) - 0.5f) * 100f).toInt()

    private fun openDreamSettings() {
        try {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
        } catch (_: Exception) {
            toast("Pengaturan Screensaver tidak tersedia pada versi sistem ini. Coba cari 'Screensaver' dari Pengaturan Samsung.")
        }
    }

    private fun openImagePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_IMAGE)
    }

    @Deprecated("Handled for compatibility with the Android document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        when (requestCode) {
            REQUEST_IMAGE -> {
                statusText.text = "Menyimpan gambar..."
                executor.execute {
                    try {
                        ImageFiles.copyUri(this, uri)
                        BitmapStore.invalidate()
                        mainHandler.post {
                            refreshStatus()
                            toast("Foto berhasil disimpan. Terapkan ulang wallpaper bila sedang aktif.")
                        }
                    } catch (error: Exception) {
                        mainHandler.post {
                            refreshStatus()
                            toast(error.message ?: "Gagal membaca gambar.")
                        }
                    }
                }
            }
            REQUEST_HOME_VIDEO, REQUEST_CHARGING_VIDEO -> {
                val homeTarget = requestCode == REQUEST_HOME_VIDEO
                toast("Menyalin video ke Orbit...")
                executor.execute {
                    try {
                        if (homeTarget) VideoFiles.copyHome(this, uri) else VideoFiles.copyCharging(this, uri)
                        mainHandler.post {
                            refreshStatus()
                            toast("Video berhasil disimpan. Terapkan ulang wallpaper atau mulai ulang screensaver untuk memakainya.")
                        }
                    } catch (error: Exception) {
                        mainHandler.post {
                            refreshStatus()
                            toast(error.message ?: "Gagal membaca video.")
                        }
                    }
                }
            }
        }
    }

    private fun openVideoPicker(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, requestCode)
    }

    private fun downloadNasa() {
        statusText.text = "Mengunduh gambar NASA... Perlu koneksi internet."
        executor.execute {
            try {
                ImageFiles.downloadNasa(this)
                BitmapStore.invalidate()
                mainHandler.post {
                    refreshStatus()
                    toast("Foto Carina Nebula berhasil disimpan untuk penggunaan offline.")
                }
            } catch (error: Exception) {
                mainHandler.post {
                    refreshStatus()
                    toast("Unduhan gagal: ${error.message ?: "periksa koneksi internet"}")
                }
            }
        }
    }

    private fun applyWallpaper() {
        if (!VideoFiles.hasHome(this) && !ImageFiles.exists(this)) {
            toast("Pilih foto atau video untuk Home Screen terlebih dahulu.")
            return
        }
        try {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this@MainActivity, OrbitWallpaperService::class.java))
            }
            startActivity(intent)
        } catch (error: Exception) {
            toast("Tidak dapat membuka pengaturan Live Wallpaper: ${error.message}")
        }
    }

    private fun refreshStatus() {
        if (!::statusText.isInitialized) return
        if (ImageFiles.exists(this)) {
            val mb = ImageFiles.file(this).length().toDouble() / (1024.0 * 1024.0)
            statusText.text = "Foto default tersedia · ${"%.1f".format(mb)} MB · untuk layar yang memakai mode gambar"
        } else {
            statusText.text = "Belum ada gambar. Unduh foto NASA atau pilih foto dari galeri."
        }
        if (::homeVideoStatus.isInitialized) {
            homeVideoStatus.text = if (VideoFiles.hasHome(this)) {
                val mb = VideoFiles.homeFile(this).length().toDouble() / (1024.0 * 1024.0)
                "Video Home siap · ${"%.1f".format(mb)} MB · mode video aktif"
            } else "Belum ada video Home · mode gambar digunakan"
        }
        if (::chargingVideoStatus.isInitialized) {
            chargingVideoStatus.text = if (VideoFiles.hasCharging(this)) {
                val mb = VideoFiles.chargingFile(this).length().toDouble() / (1024.0 * 1024.0)
                "Video Charging siap · ${"%.1f".format(mb)} MB · mode video aktif"
            } else "Belum ada video Charging · mode gambar digunakan"
        }
    }

    private fun refreshButtons() {
        if (::directionButton.isInitialized) {
            directionButton.text = if (Prefs.clockwise(this)) "Arah: searah jarum jam" else "Arah: berlawanan jarum jam"
        }
        if (::homeZoomText.isInitialized) homeZoomText.text = "Skala ${zoomLabel(Prefs.zoom(this))}"
        if (::chargingZoomText.isInitialized) chargingZoomText.text = "Skala charging ${zoomLabel(Prefs.chargingZoom(this))}"
    }

    private fun sectionTitle(value: String) = text(value, 13, BLUE, true)

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setLineSpacing(dp(3).toFloat(), 1f)
    }

    private fun actionButton(value: String, primary: Boolean): Button = Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 14f
        setTextColor(if (primary) Color.rgb(8, 17, 28) else Color.WHITE)
        background = rounded(if (primary) BLUE else Color.rgb(24, 37, 57), dp(14))
        minHeight = dp(52)
        stateListAnimator = null
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun zoomLabel(value: Float): String = String.format(java.util.Locale.US, "%.2f×", value)
    private fun Int.toSpeedLabel(): String = when {
        this < 60 -> "$this detik"
        this % 60 == 0 -> "${this / 60} menit"
        else -> "$this detik"
    }
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_IMAGE = 41
        private const val REQUEST_HOME_VIDEO = 42
        private const val REQUEST_CHARGING_VIDEO = 43
        private const val BLUE = 0xFF8BC5E8.toInt()
        private const val MUTED = 0xFFA0AEC4.toInt()
        private const val TEXT = 0xFFC1CDDE.toInt()
    }
}
