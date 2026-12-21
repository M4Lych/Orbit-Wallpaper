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
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var statusText: TextView
    private lateinit var speedText: TextView
    private lateinit var directionButton: Button
    private lateinit var zoomText: TextView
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

        val eyebrow = text("LIVE WALLPAPER STUDIO", 11, Color.rgb(139, 197, 232), true).apply {
            letterSpacing = 0.14f
        }
        content.addView(eyebrow, matchWrap())
        val title = text("Orbit Wallpaper", 30, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(4))
        }
        content.addView(title, matchWrap())
        content.addView(text("Buat foto bergerak langsung di Home Screen — tanpa video.", 14, Color.rgb(177, 190, 210), false).apply {
            gravity = Gravity.CENTER
        }, matchWrap())

        val note = text("Satu foto memenuhi layar dan berputar langsung. Tidak ada salinan gambar statis di belakangnya; skala otomatis menjaga layar tetap tertutup sepanjang putaran.", 13, Color.rgb(193, 205, 222), false)
        note.setPadding(dp(14), dp(14), dp(14), dp(14))
        note.background = rounded(Color.rgb(19, 29, 46), dp(14))
        val noteParams = matchWrap().apply { topMargin = dp(20) }
        content.addView(note, noteParams)

        val photoTitle = sectionTitle("1  ·  GAMBAR")
        val photoTitleParams = matchWrap().apply { topMargin = dp(24) }
        content.addView(photoTitle, photoTitleParams)
        val nasaButton = actionButton("Unduh foto Carina Nebula dari NASA", primary = false)
        content.addView(nasaButton, matchWrap().apply { topMargin = dp(10) })
        nasaButton.setOnClickListener { downloadNasa() }
        val chooseButton = actionButton("Pilih foto dari perangkat", primary = false)
        content.addView(chooseButton, matchWrap().apply { topMargin = dp(9) })
        chooseButton.setOnClickListener { openImagePicker() }
        statusText = text("Belum ada gambar dipilih.", 12, Color.rgb(177, 190, 210), false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        content.addView(statusText, matchWrap())

        val speedTitle = sectionTitle("2  ·  KECEPATAN PUTAR")
        content.addView(speedTitle, matchWrap().apply { topMargin = dp(26) })
        speedText = text("1 putaran setiap ${Prefs.seconds(this).toSpeedLabel()}", 16, Color.WHITE, true)
        content.addView(speedText, matchWrap().apply { topMargin = dp(12) })
        val seek = SeekBar(this).apply {
            max = speeds.lastIndex
            progress = speeds.indexOf(Prefs.seconds(this@MainActivity)).takeIf { it >= 0 } ?: 4
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(139, 197, 232))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(139, 197, 232))
        }
        content.addView(seek, matchWrap().apply { topMargin = dp(4) })
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                val seconds = speeds[progress]
                Prefs.setSeconds(this@MainActivity, seconds)
                speedText.text = "1 putaran setiap ${seconds.toSpeedLabel()}"
            }
            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
        val speedHint = text("Rentang 15 detik sampai 10 menit per putaran. Kecepatan, arah, dan zoom diterapkan saat wallpaper dibuka atau diterapkan ulang.", 12, Color.rgb(160, 174, 196), false)
        content.addView(speedHint, matchWrap())

        val zoomTitle = sectionTitle("3  ·  JARAK / PEMBESARAN")
        content.addView(zoomTitle, matchWrap().apply { topMargin = dp(26) })
        zoomText = text("Zoom ${zoomLabel(Prefs.zoom(this))}", 16, Color.WHITE, true)
        content.addView(zoomText, matchWrap().apply { topMargin = dp(12) })
        val zoomSeek = SeekBar(this).apply {
            max = 100
            progress = (((Prefs.zoom(this@MainActivity).coerceIn(1f, 2f) - 1f) * 100f).toInt())
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(139, 197, 232))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(139, 197, 232))
        }
        content.addView(zoomSeek, matchWrap().apply { topMargin = dp(4) })
        zoomSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                val zoom = 1f + (progress / 100f)
                Prefs.setZoom(this@MainActivity, zoom)
                zoomText.text = "Zoom ${zoomLabel(zoom)}"
            }
            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
        content.addView(text("1.00× adalah jarak terjauh yang tetap menutup layar sepanjang 360°. Geser ke kanan untuk mendekat; bagian tepi foto akan semakin terpotong.", 12, Color.rgb(160, 174, 196), false), matchWrap())

        val directionTitle = sectionTitle("4  ·  ARAH PUTAR")
        content.addView(directionTitle, matchWrap().apply { topMargin = dp(24) })
        directionButton = actionButton("", primary = false)
        content.addView(directionButton, matchWrap().apply { topMargin = dp(10) })
        directionButton.setOnClickListener {
            Prefs.setClockwise(this, !Prefs.clockwise(this))
            refreshButtons()
        }

        val apply = actionButton("Terapkan sebagai Live Wallpaper", primary = true)
        content.addView(apply, matchWrap().apply { topMargin = dp(28) })
        apply.setOnClickListener { applyWallpaper() }
        val footer = text("Setelah layar pratinjau sistem terbuka, pilih Home screen / Layar depan. Nama opsi dapat berbeda pada versi One UI.", 12, Color.rgb(160, 174, 196), false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(12), dp(4), 0)
        }
        content.addView(footer, matchWrap())
        val credits = text("NASA image credit: NASA, STScI, Caltech/IPAC. Image processing: Joseph DePasquale, Alyssa Pagan, Robert Hurt, Dario Fadda, Maxime Rizzo.", 10, Color.rgb(120, 137, 160), false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(24), dp(4), 0)
        }
        content.addView(credits, matchWrap())

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)
        refreshButtons()
    }

    private fun openImagePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_IMAGE)
    }

    @Deprecated("Handled for compatibility with the simple Android-only project")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMAGE || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        statusText.text = "Menyimpan gambar..."
        executor.execute {
            try {
                ImageFiles.copyUri(this, uri)
                mainHandler.post {
                    refreshStatus()
                    toast("Foto berhasil disimpan. Sekarang terapkan wallpaper.")
                }
            } catch (error: Exception) {
                mainHandler.post {
                    refreshStatus()
                    toast(error.message ?: "Gagal membaca gambar.")
                }
            }
        }
    }

    private fun downloadNasa() {
        statusText.text = "Mengunduh gambar NASA... Perlu koneksi internet."
        executor.execute {
            try {
                ImageFiles.downloadNasa(this)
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
        if (!ImageFiles.exists(this)) {
            toast("Pilih foto atau unduh gambar NASA terlebih dahulu.")
            return
        }
        try {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this@MainActivity, OrbitWallpaperService::class.java)
                )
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
            statusText.text = "Gambar siap · ${"%.1f".format(mb)} MB · tersimpan offline"
        } else {
            statusText.text = "Belum ada gambar. Unduh foto NASA atau pilih foto dari galeri."
        }
    }

    private fun refreshButtons() {
        if (::directionButton.isInitialized) {
            directionButton.text = if (Prefs.clockwise(this)) "Arah: searah jarum jam" else "Arah: berlawanan jarum jam"
        }
        if (::zoomText.isInitialized) {
            zoomText.text = "Zoom ${zoomLabel(Prefs.zoom(this))}"
        }
    }

    private fun sectionTitle(value: String) = text(value, 13, Color.rgb(139, 197, 232), true)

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
        background = rounded(if (primary) Color.rgb(139, 197, 232) else Color.rgb(24, 37, 57), dp(14))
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
    }
}
