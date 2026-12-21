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
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import java.util.concurrent.Executors

/** Gebra settings app. Features are grouped into focused categories instead of one long page. */
class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var darkTheme = false
    private var currentCategory: String? = null

    private var homeStatus: TextView? = null
    private var chargingStatus: TextView? = null

    private val speeds = intArrayOf(15, 20, 30, 45, 60, 90, 120, 180, 300, 600)

    private data class Palette(
        val background: Int,
        val surface: Int,
        val text: Int,
        val muted: Int,
        val accent: Int,
        val accentText: Int,
        val border: Int
    )

    private val palette: Palette
        get() = if (darkTheme) Palette(
            background = 0xFF101820.toInt(), surface = 0xFF1A2732.toInt(), text = 0xFFF2F6F8.toInt(),
            muted = 0xFFB0BEC8.toInt(), accent = 0xFF80CBC4.toInt(), accentText = 0xFF10201F.toInt(), border = 0xFF30414D.toInt()
        ) else Palette(
            background = 0xFFF4F8F7.toInt(), surface = Color.WHITE, text = 0xFF17252B.toInt(),
            muted = 0xFF66777C.toInt(), accent = 0xFF218A78.toInt(), accentText = Color.WHITE, border = 0xFFE1EAE7.toInt()
        )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        darkTheme = Prefs.theme(this) == "dark"
        showDashboard()
    }

    override fun onResume() {
        super.onResume()
        darkTheme = Prefs.theme(this) == "dark"
        updateSystemBars()
    }

    private fun updateSystemBars() {
        val p = palette
        window.statusBarColor = p.background
        window.navigationBarColor = p.background
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            window.decorView.systemUiVisibility = if (darkTheme) 0 else
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    private fun showDashboard() {
        currentCategory = null
        val p = palette
        val scroll = ScrollView(this).apply { setBackgroundColor(p.background); isFillViewport = true }
        val content = column().apply { setPadding(dp(22), dp(28), dp(22), dp(34)) }

        content.addView(label("LIVE MEDIA WALLPAPER", 11, p.accent, true).apply { letterSpacing = 0.16f })
        content.addView(label("Gebra", 34, p.text, true).apply { setPadding(0, dp(4), 0, dp(2)) })
        content.addView(label("Make your screen feel alive.", 15, p.muted, false))
        content.addView(spacer(22))
        addCategoryCard(content, "home", "Home Screen", "Foto atau video untuk wallpaper layar depan.", "01")
        addCategoryCard(content, "charging", "Charging Display", "Tampilan animasi saat perangkat mengisi daya dan idle.", "02")
        addCategoryCard(content, "appearance", "Appearance", "Tema, tampilan aplikasi, dan preferensi visual.", "03")
        addCategoryCard(content, "tools", "Playback & Performance", "Kontrol media, kualitas, dan perilaku pemutaran.", "04")
        addCategoryCard(content, "about", "Credits & License", "Informasi project, pengembang, dan lisensi.", "05")

        content.addView(spacer(18))
        content.addView(label("Gebra 1.4.0  ·  Android 8.0+", 12, p.muted, false).apply { gravity = Gravity.CENTER })
        scroll.addView(content)
        setContentView(scroll)
        updateSystemBars()
    }

    private fun addCategoryCard(parent: LinearLayout, id: String, title: String, subtitle: String, number: String) {
        val p = palette
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(17), dp(16), dp(17))
            background = rounded(p.surface, dp(18), p.border)
            isClickable = true
            isFocusable = true
        }
        val numberView = label(number, 12, p.accent, true).apply { gravity = Gravity.CENTER; width = dp(38) }
        val details = column().apply {
            addView(label(title, 17, p.text, true))
            addView(label(subtitle, 12, p.muted, false).apply { setPadding(0, dp(4), 0, 0) })
        }
        val arrow = label("›", 27, p.muted, false).apply { gravity = Gravity.CENTER; width = dp(28) }
        card.addView(numberView)
        card.addView(details, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
        card.addView(arrow)
        card.setOnClickListener { showCategory(id) }
        parent.addView(card, matchWrap().apply { bottomMargin = dp(11) })
    }

    private fun showCategory(id: String) {
        currentCategory = id
        val p = palette
        val scroll = ScrollView(this).apply { setBackgroundColor(p.background); isFillViewport = true }
        val content = column().apply { setPadding(dp(20), dp(18), dp(20), dp(34)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val back = smallButton("‹  Menu", false)
        back.setOnClickListener { showDashboard() }
        header.addView(back)
        header.addView(label("GEBRA", 11, p.accent, true).apply { gravity = Gravity.RIGHT }, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(header)
        content.addView(spacer(18))

        when (id) {
            "home" -> buildMediaCategory(content, charging = false)
            "charging" -> buildMediaCategory(content, charging = true)
            "appearance" -> buildAppearanceCategory(content)
            "tools" -> buildToolsCategory(content)
            "about" -> buildAboutCategory(content)
            else -> showDashboard()
        }
        scroll.addView(content)
        setContentView(scroll)
        updateSystemBars()
    }

    private fun buildMediaCategory(parent: LinearLayout, charging: Boolean) {
        val p = palette
        val title = if (charging) "Charging Display" else "Home Screen"
        val sub = if (charging) "DREAM / SCREENSAVER" else "LIVE WALLPAPER"
        parent.addView(label(title, 29, p.text, true))
        parent.addView(label(sub, 11, p.accent, true).apply { setPadding(0, dp(4), 0, dp(7)) })
        parent.addView(label(
            if (charging) "Mode charging berdiri sendiri. Pilih foto atau video berbeda dari wallpaper layar depan. Android menjalankan layar ini ketika screensaver aktif saat charging dan idle."
            else "Mode Home Screen berdiri sendiri. Pilih foto atau video, atur framing, lalu terapkan melalui pratinjau Live Wallpaper Android.",
            13, p.muted, false
        ))
        parent.addView(section("MEDIA SOURCE"))
        val selectedMode = if (charging) Prefs.chargingMode(this) else Prefs.homeMode(this)
        val modes = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val photo = radio("Foto", "image", selectedMode == Prefs.MODE_IMAGE)
        val video = radio("Video", "video", selectedMode == Prefs.MODE_VIDEO)
        modes.addView(photo); modes.addView(video)
        modes.setOnCheckedChangeListener { _, checkedId ->
            val mode = if (checkedId == video.id) Prefs.MODE_VIDEO else Prefs.MODE_IMAGE
            if (charging) Prefs.setChargingMode(this, mode) else Prefs.setHomeMode(this, mode)
            refreshCategoryStatus(charging)
            toast(if (mode == Prefs.MODE_VIDEO) "Mode video dipilih. Pilih video untuk kategori ini bila belum ada." else "Mode foto dipilih.")
        }
        parent.addView(modes, matchWrap().apply { topMargin = dp(8) })

        parent.addView(section(if (charging) "CHARGING PHOTO" else "HOME PHOTO"))
        val imageSelect = actionButton("Pilih foto dari galeri", false)
        imageSelect.setOnClickListener { openImagePicker(if (charging) REQUEST_CHARGING_IMAGE else REQUEST_HOME_IMAGE) }
        parent.addView(imageSelect, topMargin())
        val nasa = actionButton("Unduh foto Carina Nebula dari NASA", false)
        nasa.setOnClickListener { downloadNasa(charging) }
        parent.addView(nasa, topMargin(8))
        val photoClear = actionButton("Hapus foto khusus", false)
        photoClear.setOnClickListener {
            val file = if (charging) ImageFiles.chargingFile(this) else ImageFiles.homeFile(this)
            file.delete(); BitmapStore.invalidate(); refreshCategoryStatus(charging)
            toast("Foto khusus dihapus. Charging akan memakai foto Home jika tersedia.")
        }
        parent.addView(photoClear, topMargin(8))

        parent.addView(section(if (charging) "CHARGING VIDEO" else "HOME VIDEO"))
        val videoSelect = actionButton("Pilih video kustom", false)
        videoSelect.setOnClickListener { openVideoPicker(if (charging) REQUEST_CHARGING_VIDEO else REQUEST_HOME_VIDEO) }
        parent.addView(videoSelect, topMargin())
        val videoClear = actionButton("Hapus video kustom", false)
        videoClear.setOnClickListener {
            if (charging) { VideoFiles.clearCharging(this); Prefs.setChargingMode(this, Prefs.MODE_IMAGE) }
            else { VideoFiles.clearHome(this); Prefs.setHomeMode(this, Prefs.MODE_IMAGE) }
            refreshCategoryStatus(charging)
            toast("Video dihapus. Mode foto diaktifkan.")
        }
        parent.addView(videoClear, topMargin(8))

        val status = label("", 12, p.muted, false).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(p.surface, dp(12), p.border)
        }
        if (charging) chargingStatus = status else homeStatus = status
        parent.addView(status, topMargin(10))
        refreshCategoryStatus(charging)

        parent.addView(section("FRAMING / POSITION"))
        val zoomInitial = if (charging) Prefs.chargingZoom(this) else Prefs.zoom(this)
        addSlider(parent, "Zoom / scale", "${fmt(zoomInitial)}×", 150, ((zoomInitial - 0.5f) * 100).toInt(), valueText = { "${fmt(0.5f + it / 100f)}×" }) { progress ->
            val value = 0.5f + progress / 100f
            if (charging) Prefs.setChargingZoom(this, value) else Prefs.setZoom(this, value)
        }
        val xInitial = if (charging) Prefs.chargingX(this) else Prefs.homeX(this)
        addSlider(parent, "Center X", signedPercent(xInitial), 100, ((xInitial + 0.5f) * 100).toInt(), valueText = { signedPercent(it / 100f - 0.5f) }) { progress ->
            val value = (progress / 100f) - 0.5f
            if (charging) Prefs.setChargingX(this, value) else Prefs.setHomeX(this, value)
        }
        val yInitial = if (charging) Prefs.chargingY(this) else Prefs.homeY(this)
        addSlider(parent, "Center Y", signedPercent(yInitial), 100, ((yInitial + 0.5f) * 100).toInt(), valueText = { signedPercent(it / 100f - 0.5f) }) { progress ->
            val value = (progress / 100f) - 0.5f
            if (charging) Prefs.setChargingY(this, value) else Prefs.setHomeY(this, value)
        }
        parent.addView(label("Geser titik pusat X/Y untuk mengatur komposisi. Nilai negatif menggeser ke kiri/atas, nilai positif ke kanan/bawah.", 12, p.muted, false), topMargin(4))

        val reset = actionButton("Reset framing", false)
        reset.setOnClickListener {
            if (charging) {
                Prefs.setChargingZoom(this, 1f); Prefs.setChargingX(this, 0f); Prefs.setChargingY(this, 0f)
                Prefs.setChargingVideoRotation(this, 0)
            } else {
                Prefs.setZoom(this, 1f); Prefs.setHomeX(this, 0f); Prefs.setHomeY(this, 0f)
                Prefs.setHomeVideoRotation(this, 0)
            }
            showCategory(if (charging) "charging" else "home")
        }
        parent.addView(reset, topMargin(10))

        parent.addView(section("IMAGE ROTATION"))
        val spinSwitch = Switch(this).apply {
            text = "Putar foto 360°"
            textSize = 14f
            setTextColor(p.text)
            isChecked = if (charging) Prefs.chargingRotationEnabled(this@MainActivity) else Prefs.homeRotationEnabled(this@MainActivity)
            buttonTintList = android.content.res.ColorStateList.valueOf(p.accent)
            setOnCheckedChangeListener { _, checked ->
                if (charging) Prefs.setChargingRotationEnabled(this@MainActivity, checked) else Prefs.setHomeRotationEnabled(this@MainActivity, checked)
            }
        }
        parent.addView(spinSwitch, topMargin(8))
        parent.addView(label("Rotasi 360° hanya untuk foto. Untuk video, atur sudut rotasi secara manual di bagian berikutnya.", 12, p.muted, false), topMargin(2))
        val speed = Prefs.seconds(this)
        val speedIndex = speeds.indexOf(speed).takeIf { it >= 0 } ?: 4
        val speedValue = label("Satu putaran setiap ${speed.toSpeedLabel()}", 13, p.text, true)
        parent.addView(speedValue, topMargin(10))
        val speedBar = seekBar(speeds.lastIndex, speedIndex)
        speedBar.setOnSeekBarChangeListener(simpleSeek { progress ->
            val seconds = speeds[progress]
            Prefs.setSeconds(this, seconds)
            speedValue.text = "Satu putaran setiap ${seconds.toSpeedLabel()}"
        })
        parent.addView(speedBar, topMargin())
        val direction = actionButton(if (Prefs.clockwise(this)) "Arah: searah jarum jam" else "Arah: berlawanan jarum jam", false)
        direction.setOnClickListener { Prefs.setClockwise(this, !Prefs.clockwise(this)); direction.text = if (Prefs.clockwise(this)) "Arah: searah jarum jam" else "Arah: berlawanan jarum jam" }
        parent.addView(direction, topMargin(8))

        parent.addView(section("VIDEO ROTATION"))
        val angle = if (charging) Prefs.chargingVideoRotation(this) else Prefs.homeVideoRotation(this)
        val angleLabel = label("Rotasi video: $angle°", 13, p.text, true)
        parent.addView(angleLabel, topMargin(8))
        val angleBar = seekBar(360, angle)
        angleBar.setOnSeekBarChangeListener(simpleSeek { degrees ->
            if (charging) Prefs.setChargingVideoRotation(this, degrees) else Prefs.setHomeVideoRotation(this, degrees)
            angleLabel.text = "Rotasi video: $degrees°"
        })
        parent.addView(angleBar, topMargin())
        parent.addView(label("Rentang 0°–360°. Video horizontal bisa diputar 90° agar orientasinya tegak. Posisi dan zoom tetap dapat disesuaikan.", 12, p.muted, false), topMargin(3))

        parent.addView(section("VIDEO DISPLAY"))
        val fitGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val fit = if (charging) Prefs.chargingFit(this) else Prefs.homeFit(this)
        val cover = radio("Penuhi layar", "cover", fit == Prefs.FIT_COVER)
        val contain = radio("Tampilkan utuh", "contain", fit == Prefs.FIT_CONTAIN)
        fitGroup.addView(cover); fitGroup.addView(contain)
        fitGroup.setOnCheckedChangeListener { _, checkedId ->
            val selected = if (checkedId == contain.id) Prefs.FIT_CONTAIN else Prefs.FIT_COVER
            if (charging) Prefs.setChargingFit(this, selected) else Prefs.setHomeFit(this, selected)
        }
        parent.addView(fitGroup, topMargin(8))
        parent.addView(label("Penuhi layar dapat memotong tepi video. Tampilkan utuh mempertahankan seluruh frame dan dapat menyisakan area hitam.", 12, p.muted, false), topMargin(2))

        if (charging) {
            parent.addView(section("CHARGING OVERLAY"))
            val info = Switch(this).apply {
                text = "Tampilkan jam, tanggal, dan baterai"
                textSize = 14f
                setTextColor(p.text)
                isChecked = Prefs.chargingInfo(this@MainActivity)
                buttonTintList = android.content.res.ColorStateList.valueOf(p.accent)
                setOnCheckedChangeListener { _, checked -> Prefs.setChargingInfo(this@MainActivity, checked) }
            }
            parent.addView(info, topMargin(8))
            val dream = actionButton("Buka pengaturan Screensaver Android", true)
            dream.setOnClickListener { openDreamSettings() }
            parent.addView(dream, topMargin(18))
            parent.addView(label("Di Samsung: Pengaturan → Tampilan → Screensaver → pilih Gebra Charging. Atur screensaver agar dimulai saat charging. Menu dapat berbeda menurut versi One UI.", 12, p.muted, false), topMargin(8))
            parent.addView(label("Catatan: charging screensaver menyalakan panel dalam kondisi redup. Animasi tidak dapat tampil ketika panel benar-benar mati. Perubahan framing diterapkan saat screensaver dijalankan kembali.", 11, p.muted, false), topMargin(8))
        } else {
            val apply = actionButton("Terapkan sebagai Live Wallpaper", true)
            apply.setOnClickListener { applyWallpaper() }
            parent.addView(apply, topMargin(20))
            parent.addView(label("Pilih Gebra pada pratinjau sistem, lalu terapkan ke Home Screen / Layar depan. Terapkan ulang setelah mengubah framing atau media.", 12, p.muted, false), topMargin(7))
        }
    }

    private fun buildAppearanceCategory(parent: LinearLayout) {
        val p = palette
        parent.addView(label("Appearance", 29, p.text, true))
        parent.addView(label("Clean, fresh, and easy to navigate.", 14, p.muted, false), topMargin(4))
        parent.addView(section("APP THEME"))
        val group = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val light = radio("Light", "light", !darkTheme)
        val dark = radio("Dark", "dark", darkTheme)
        group.addView(light); group.addView(dark)
        group.setOnCheckedChangeListener { _, checkedId ->
            val newTheme = if (checkedId == dark.id) "dark" else "light"
            Prefs.setTheme(this, newTheme)
            darkTheme = newTheme == "dark"
            showCategory("appearance")
        }
        parent.addView(group, topMargin(8))
        parent.addView(section("VISUAL DEFAULTS"))
        parent.addView(label("Gebra menggunakan layout per kategori agar pengaturan tidak menumpuk dalam satu halaman panjang. Warna aksen, card, tipografi, dan jarak dibuat konsisten.", 13, p.muted, false))
        parent.addView(section("WALLPAPER FRAMING"))
        parent.addView(label("Titik pusat X/Y, zoom, crop, dan sudut rotasi disimpan terpisah untuk Home Screen dan Charging Display.", 13, p.muted, false))
    }

    private fun buildToolsCategory(parent: LinearLayout) {
        val p = palette
        parent.addView(label("Playback & Performance", 27, p.text, true))
        parent.addView(label("Kontrol pemutaran dan perilaku resource.", 14, p.muted, false), topMargin(4))
        parent.addView(section("PLAYBACK"))
        parent.addView(label("• Video diputar berulang (loop).\n• Audio video selalu dimatikan.\n• Video dihentikan ketika wallpaper tidak terlihat atau screensaver berhenti.\n• Gambar dibaca ke bitmap yang dibatasi ukurannya.\n• Video menggunakan decoder hardware bila didukung perangkat.", 13, p.text, false))
        parent.addView(section("IMPORT GUIDELINES"))
        parent.addView(label("Foto: JPG, PNG, WebP hingga 100 MB.\nVideo: MP4/H.264 direkomendasikan, maksimum 200 MB. Untuk Galaxy M21, mulailah dari 720p dan klip pendek untuk menguji kelancaran.", 13, p.muted, false))
        parent.addView(section("BATTERY & OLED"))
        parent.addView(label("Gunakan kecerahan screensaver rendah. Gebra menghentikan decoder saat DreamService tidak aktif. Hindari elemen statis berkontras tinggi yang terus berada di posisi sama untuk mengurangi risiko burn-in.", 13, p.muted, false))
        parent.addView(section("KNOWN PLATFORM LIMITS"))
        parent.addView(label("Android/One UI dapat membatasi screensaver ketika mode hemat daya aktif. Live wallpaper video juga bergantung pada codec dan kemampuan decoder perangkat. Power-off penuh tidak dapat menjalankan aplikasi Android.", 13, p.muted, false))
    }

    private fun buildAboutCategory(parent: LinearLayout) {
        val p = palette
        parent.addView(label("Credits & License", 29, p.text, true))
        parent.addView(section("PROJECT"))
        parent.addView(label("Gebra — Live Media Wallpaper\nVersion 1.4.0\nPackage: com.mikari.orbitwallpaper\nMinimum Android: 8.0 (API 26)", 13, p.text, false))
        parent.addView(section("CREDITS"))
        parent.addView(label("Project direction & developer\nM4Lych Dev", 14, p.text, true))
        parent.addView(label("AI-assisted development, code drafting, and implementation support\nMikari Shirayuki Models", 13, p.muted, false), topMargin(10))
        parent.addView(label("Temporary application icon\nArtwork supplied by the project owner. Replace this image when the final Gebra icon is ready.", 13, p.muted, false), topMargin(10))
        parent.addView(section("LICENSE"))
        parent.addView(label("Gebra source code is distributed under the MIT License. Third-party media, user-selected wallpapers, and supplied artwork remain subject to their respective copyright and usage terms.", 13, p.muted, false))
        parent.addView(label("Full MIT License text is included as LICENSE in the source package and repository root.", 12, p.muted, false), topMargin(8))
        parent.addView(section("ACKNOWLEDGEMENTS"))
        parent.addView(label("Android Open Source Project APIs, OpenGL ES, and platform media APIs. NASA imagery credit is shown in the image source and NASA usage terms apply to the selected NASA asset.", 12, p.muted, false))
    }

    private fun refreshCategoryStatus(charging: Boolean) {
        val status = if (charging) chargingStatus else homeStatus
        if (status == null) return
        val mode = if (charging) Prefs.chargingMode(this) else Prefs.homeMode(this)
        val hasImage = ImageFiles.exists(this, charging)
        val hasVideo = if (charging) VideoFiles.hasCharging(this) else VideoFiles.hasHome(this)
        val selected = if (mode == Prefs.MODE_VIDEO) {
            if (hasVideo) "Video siap" else "Mode Video dipilih · belum ada video"
        } else {
            if (hasImage) "Foto siap" else "Mode Foto dipilih · belum ada foto"
        }
        val photoFile = if (charging) ImageFiles.sourceFile(this, true) else ImageFiles.sourceFile(this, false)
        val videoFile = if (charging) VideoFiles.chargingFile(this) else VideoFiles.homeFile(this)
        val file = if (mode == Prefs.MODE_VIDEO) videoFile.takeIf { hasVideo } else photoFile
        val size = file?.let { " · ${String.format(Locale.US, "%.1f", it.length() / 1048576.0)} MB" } ?: ""
        status.text = "$selected$size"
    }

    private fun openImagePicker(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "image/*" }
        @Suppress("DEPRECATION") startActivityForResult(intent, requestCode)
    }

    private fun openVideoPicker(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "video/*" }
        @Suppress("DEPRECATION") startActivityForResult(intent, requestCode)
    }

    @Deprecated("Handled for compatibility with the Android document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        val charging = requestCode == REQUEST_CHARGING_IMAGE || requestCode == REQUEST_CHARGING_VIDEO
        val category = if (charging) "charging" else "home"
        when (requestCode) {
            REQUEST_HOME_IMAGE, REQUEST_CHARGING_IMAGE -> {
                toast("Menyimpan foto...")
                executor.execute {
                    try {
                        ImageFiles.copyUri(this, uri, charging)
                        BitmapStore.invalidate()
                        mainHandler.post {
                            if (charging) Prefs.setChargingMode(this, Prefs.MODE_IMAGE) else Prefs.setHomeMode(this, Prefs.MODE_IMAGE)
                            showCategory(category)
                            toast("Foto tersimpan untuk ${if (charging) "Charging Display" else "Home Screen"}.")
                        }
                    } catch (error: Exception) { mainHandler.post { toast(error.message ?: "Gagal menyimpan foto.") } }
                }
            }
            REQUEST_HOME_VIDEO, REQUEST_CHARGING_VIDEO -> {
                toast("Memeriksa dan menyalin video...")
                executor.execute {
                    try {
                        if (charging) VideoFiles.copyCharging(this, uri) else VideoFiles.copyHome(this, uri)
                        mainHandler.post {
                            if (charging) Prefs.setChargingMode(this, Prefs.MODE_VIDEO) else Prefs.setHomeMode(this, Prefs.MODE_VIDEO)
                            showCategory(category)
                            toast("Video tersimpan. Mode Video diaktifkan.")
                        }
                    } catch (error: Exception) { mainHandler.post { toast(error.message ?: "Video tidak dapat dibuka.") } }
                }
            }
        }
    }

    private fun downloadNasa(charging: Boolean) {
        toast("Mengunduh foto NASA. Koneksi internet diperlukan.")
        executor.execute {
            try {
                ImageFiles.downloadNasa(this, charging)
                BitmapStore.invalidate()
                mainHandler.post {
                    if (charging) Prefs.setChargingMode(this, Prefs.MODE_IMAGE) else Prefs.setHomeMode(this, Prefs.MODE_IMAGE)
                    showCategory(if (charging) "charging" else "home")
                    toast("Foto NASA tersimpan untuk penggunaan offline.")
                }
            } catch (error: Exception) { mainHandler.post { toast("Unduhan gagal: ${error.message ?: "periksa koneksi"}") } }
        }
    }

    private fun applyWallpaper() {
        val valid = if (Prefs.homeMode(this) == Prefs.MODE_VIDEO) VideoFiles.hasHome(this) else ImageFiles.exists(this, false)
        if (!valid) { toast("Pilih media untuk mode Home Screen terlebih dahulu."); return }
        try {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@MainActivity, OrbitWallpaperService::class.java))
            }
            startActivity(intent)
        } catch (error: Exception) { toast("Tidak dapat membuka pratinjau wallpaper: ${error.message}") }
    }

    private fun openDreamSettings() {
        try { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
        catch (_: Exception) { toast("Menu Screensaver tidak tersedia. Cari 'Screensaver' dari Pengaturan Samsung.") }
    }

    private fun addSlider(
        parent: LinearLayout,
        title: String,
        initialLabel: String,
        maximum: Int,
        initialProgress: Int,
        valueText: (Int) -> String = { it.toString() },
        onChanged: (Int) -> Unit
    ) {
        val p = palette
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val name = label(title, 13, p.text, true)
        val value = label(initialLabel, 12, p.accent, true).apply { gravity = Gravity.RIGHT }
        row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(value, LinearLayout.LayoutParams(dp(100), -2))
        parent.addView(row, topMargin(10))
        val bar = seekBar(maximum, initialProgress)
        bar.setOnSeekBarChangeListener(simpleSeek { progress -> value.text = valueText(progress); onChanged(progress) })
        parent.addView(bar, topMargin(2))
    }

    private fun simpleSeek(action: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) { if (fromUser) action(progress) }
        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
    }

    private fun seekBar(maximum: Int, progress: Int) = SeekBar(this).apply {
        max = maximum
        this.progress = progress.coerceIn(0, maximum)
        progressTintList = android.content.res.ColorStateList.valueOf(palette.accent)
        thumbTintList = android.content.res.ColorStateList.valueOf(palette.accent)
    }

    private fun radio(textValue: String, tagValue: String, selected: Boolean) = RadioButton(this).apply {
        text = textValue
        tag = tagValue
        id = View.generateViewId()
        textSize = 14f
        setTextColor(palette.text)
        isChecked = selected
        buttonTintList = android.content.res.ColorStateList.valueOf(palette.accent)
        setPadding(dp(4), dp(4), dp(16), dp(4))
    }

    private fun section(value: String): TextView = label(value, 11, palette.accent, true).apply {
        setPadding(0, dp(24), 0, dp(6))
        letterSpacing = 0.09f
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun spacer(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setLineSpacing(dp(3).toFloat(), 1f)
    }
    private fun actionButton(value: String, primary: Boolean): Button = Button(this).apply {
        text = value; isAllCaps = false; textSize = 14f; minHeight = dp(50); stateListAnimator = null
        setTextColor(if (primary) palette.accentText else palette.text)
        background = rounded(if (primary) palette.accent else palette.surface, dp(14), if (primary) palette.accent else palette.border)
    }
    private fun smallButton(value: String, primary: Boolean) = actionButton(value, primary).apply { minHeight = dp(42); textSize = 13f }
    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius.toFloat(); setStroke(dp(1), stroke)
    }
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun topMargin(value: Int = 6) = matchWrap().apply { topMargin = dp(value) }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun fmt(value: Float) = String.format(Locale.US, "%.2f", value)
    private fun signedPercent(value: Float) = "${if (value > 0f) "+" else ""}${(value * 100).toInt()}%"
    private fun Int.toSpeedLabel(): String = when { this < 60 -> "$this detik"; this % 60 == 0 -> "${this / 60} menit"; else -> "$this detik" }
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()

    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }

    companion object {
        private const val REQUEST_HOME_IMAGE = 51
        private const val REQUEST_CHARGING_IMAGE = 52
        private const val REQUEST_HOME_VIDEO = 53
        private const val REQUEST_CHARGING_VIDEO = 54
    }
}
