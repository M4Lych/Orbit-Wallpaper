# Orbit Wallpaper 1.3.0

Orbit Wallpaper is a native Android live wallpaper plus an optional charging screensaver. Home Screen uses Android `WallpaperService`; Charging Display uses Android `DreamService`. Each display can use a still image or its own custom video.

## What's new in 1.3.0

- Added a custom video picker for **Home Screen** and a separate custom video picker for **Charging Display**.
- Each display can use a different local video. Removing that video's selection returns the corresponding display to still-image mode.
- Videos loop continuously, play muted, and use center-crop scaling to fill the display.
- The app copies selected video files into private app storage (maximum 100 MB per display), so the original URI does not need to remain available.
- Added separate **Rotate still image 360°** switches for Home Screen and Charging Display. Both switches default to OFF. Rotation period and direction are configurable when image rotation is enabled.
- Still-image zoom remains separate for Home Screen and Charging Display. Video currently uses automatic center-crop and does not use the still-image zoom slider.
- Video playback is released when the wallpaper is no longer visible or the charging screensaver stops.

## Media behavior

- **Home Screen:** choose a still image (NASA Carina Nebula or a local photo) or select a custom video. A selected Home video takes priority over the still image.
- **Charging Display:** choose a still image (the shared photo) or select a separate custom video. A selected Charging video takes priority over the still image.
- **360° rotation:** optional and independent for each display; applies to still images only. Videos already contain motion and play normally without being rotated as a whole.
- **Audio:** custom videos are muted.
- **Recommended input:** MP4 with H.264 video. Other formats depend on the codecs available on the device. A file may pass metadata validation yet still fail to play if the device decoder does not support its codec/profile.

## Features

- Android Home Screen Live Wallpaper.
- Android DreamService charging screensaver.
- Separate custom video selection for both displays.
- Optional still-image 360-degree rotation with speed and direction settings.
- Select a local image or download the NASA Carina Nebula image once for offline use.
- Independent Home Screen and Charging Display zoom controls (0.50x–2.00x) for still images.
- Optional charging clock, date and battery percentage.
- One decoded still-image bitmap shared within the application process; the two displays do not intentionally keep separate decoded full-size copies.
- Large images are downsampled before decode and use RGB_565 to reduce memory usage.
- Charging display requests non-bright (dim) screensaver mode.

## Build using GitHub Actions (phone-friendly)

1. Upload the contents of this folder to a GitHub repository, including `.github/workflows`.
2. Open the repository's **Actions** tab.
3. Select **Build Orbit Wallpaper APK** and tap **Run workflow**, or push a commit to `main` / `master`.
4. Download the `orbit-wallpaper-debug-apk` artifact from the completed workflow.
5. Extract the artifact ZIP and install `app-debug.apk`.

The workflow uses JDK 17 and Gradle 8.9. The project targets Android SDK 35 and supports Android 8.0 (API 26) and newer.

## Set the Home Screen wallpaper

1. Install and open Orbit Wallpaper.
2. Choose a photo (or download the NASA image) **or** select a custom video for Home Screen.
3. Optionally enable **Putar gambar Home 360°** when using a still image.
4. Adjust the Home Screen zoom if using a still image.
5. Tap **Terapkan sebagai Live Wallpaper**.
6. In Android's wallpaper preview, select **Home screen / Layar depan**.

## Enable the charging screensaver on Samsung

1. Open Orbit Wallpaper and choose the still image or a custom Charging Display video.
2. Optionally enable **Putar gambar Charging 360°** when using a still image.
3. Adjust Charging Display zoom if using a still image and choose whether to show clock/date/battery information.
4. Tap **Buka pengaturan Screensaver Android**.
5. In Samsung Settings, open **Tampilan / Display → Screensaver**.
6. Choose **Orbit Charging**. Set the screensaver to start **while charging** (wording can differ by One UI version).
7. Leave the phone idle while connected to a charger. Android/Samsung starts the screensaver according to system idle timing and charging rules.

If the menu is not opened directly, search for "Screensaver" in Samsung Settings. Some firmware versions may hide or alter the Android screensaver menu. Orbit cannot force itself to start if the system does not offer or enable third-party screensavers.

## Important display limitation

A display cannot show an image while its AMOLED pixels are truly switched off. Charging Display is an Android system screensaver: when the phone is charging and idle, Android wakes the panel in a dimmed, non-interactive display mode and runs Orbit Charging. Touching the screen or using system gestures can dismiss the screensaver.

Use a low screen brightness. OLED screens can develop image retention from bright, static UI elements; the optional information panel shifts position periodically, but this does not eliminate all display wear risk.

## Zoom behavior for still images

- **1.00x** is the baseline scale designed to cover the screen corners during a full 360-degree turn.
- **Below 1.00x** zooms out and shows a solid black background wherever the image no longer covers the screen. This prevents the old wallpaper from showing through and avoids a second full-size background bitmap.
- **Above 1.00x** zooms in and crops more of the photograph.
- Home Screen and Charging Display use separate zoom values.
- Video uses the Android media player's center-crop scaling to fill the display; the still-image zoom sliders do not affect videos in this version.

## Memory and playback lifecycle

`BitmapStore` provides one process-wide bitmap cache with reference counting for still images. The Home wallpaper releases its bitmap when it becomes invisible; the charging screensaver acquires the cached image when it starts. Custom videos are decoded by Android's native `MediaPlayer` and are muted. The app releases the media player when its surface is destroyed, the wallpaper becomes invisible, or the charging dream stops. Actual playback compatibility and power use depend on video codec, resolution, frame rate, GPU, thermal state, and device firmware.

## NASA image source

Carina Nebula Complex, NASA's Nancy Grace Roman Space Telescope.
NASA page: https://science.nasa.gov/asset/roman/carina-nebula-complex/
Credit: NASA, STScI, Caltech/IPAC; image processing: Joseph DePasquale (STScI), Alyssa Pagan (STScI), Robert Hurt (Caltech/IPAC), Dario Fadda (Caltech/IPAC), and Maxime Rizzo (NASA-GSFC).

The image is downloaded on demand; it is not bundled into the APK.

## Device testing note

The project is configured for a Samsung Galaxy M21 / Android 12-compatible API range, but it still needs a real build and device test. Screensaver availability and trigger timing are controlled by Samsung/Android firmware and system settings, not by the app alone. Actual animation smoothness, video decoder compatibility, and battery use depend on source media, GPU, codec, frame rate, thermal state, brightness, and power management.
