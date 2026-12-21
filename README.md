# Orbit Wallpaper 1.1.0

A native Android live wallpaper that rotates one still image directly on the Home screen. It uses Android `WallpaperService`; it does not create or play a video.

## Changes in 1.1.0

- Removed the stationary/background copy. The wallpaper now renders exactly one image layer, so the old wallpaper is not visible underneath it.
- The image is scaled to cover the screen through the complete 360-degree turn. The minimum crop uses the screen diagonal so the corners remain covered at every angle.
- Added a zoom/distance slider from 1.00x to 2.00x. 1.00x is the farthest setting that still fills the entire screen throughout rotation; higher values zoom in and crop more of the photo.
- Replaced the 30-fps timer loop with Android `Choreographer` frame callbacks, which follow display vsync.
- Uses `SurfaceHolder.lockHardwareCanvas()` where supported, with a normal Canvas fallback.
- Pauses frame rendering while the wallpaper is not visible.
- Clears each frame with an opaque color and draws the active photo once. The previous wallpaper and a duplicate static photo are not used as a background layer.

## Features

- Real Android Live Wallpaper service for the Home screen.
- Choose any local image through Android's document picker.
- Optional download of NASA's Carina Nebula image; cached locally for offline use.
- Adjustable 360-degree rotation period from 15 seconds to 10 minutes.
- Clockwise and counter-clockwise rotation.
- Adjustable zoom/distance from 1.00x to 2.00x.
- Downsamples large images before decoding and uses RGB_565 to reduce bitmap memory.
- Only one decoded bitmap is held and drawn; there is no second full-size background bitmap.

## Important framing note

A portrait screen must still be fully covered when the photo turns sideways. To avoid revealing the previous wallpaper or black corners, the minimum scale uses the screen's diagonal as the coverage size. This necessarily crops more of the photo than a normal still wallpaper. The zoom slider lets the user move closer, but cannot zoom out below 1.00x without allowing gaps to appear during part of the turn.

## Build with Android Studio

Open this folder as an Android project. Use JDK 17, Gradle 8.9, and Android SDK platform 35. Run the `assembleDebug` Gradle task.

## Build APK using GitHub Actions (phone-friendly)

1. Create a new GitHub repository and upload the contents of this folder (include `.github/workflows`).
2. Open the repository's **Actions** tab.
3. Select **Build Orbit Wallpaper APK** and tap **Run workflow**, or push a commit to `main` / `master`.
4. When the run finishes, download the `orbit-wallpaper-debug-apk` artifact from the workflow summary.
5. Extract the artifact ZIP and install `app-debug.apk` on the phone.

## Use on the phone

1. Install and open Orbit Wallpaper.
2. Tap **Unduh foto Carina Nebula dari NASA** (internet needed once), or choose an image from the phone.
3. Adjust rotation speed, zoom, and direction.
4. Tap **Terapkan sebagai Live Wallpaper**.
5. In Android / Samsung's wallpaper preview, choose **Home screen / Layar depan**.

Settings are read when the wallpaper service starts or becomes visible. Reopen/apply the live wallpaper after changing settings if the current preview does not refresh.

## Device notes

- Minimum Android: 8.0 (API 26); intended test device: Samsung Galaxy M21 on Android 12.
- Rendering follows display frame callbacks and uses hardware Canvas where the device supports it. Actual smoothness still depends on the phone's GPU, image dimensions, thermal state, and One UI power management.
- The animation pauses when Android reports that the wallpaper is not visible.
- A live wallpaper consumes more power than a static image. Slower rotations (60-180 seconds per turn) are recommended for everyday use.

## NASA image source

Carina Nebula Complex, NASA's Nancy Grace Roman Space Telescope.
NASA page: https://science.nasa.gov/asset/roman/carina-nebula-complex/
Credit: NASA, STScI, Caltech/IPAC; image processing: Joseph DePasquale (STScI), Alyssa Pagan (STScI), Robert Hurt (Caltech/IPAC), Dario Fadda (Caltech/IPAC), and Maxime Rizzo (NASA-GSFC).

The NASA image is downloaded as a web rendition when the user taps the download button; it is not bundled into the APK.

## Updating from 1.0.0

Try installing the new APK over the old one first. If Android rejects the update because the debug signing certificate differs, save the source photo outside the app, uninstall the old Orbit Wallpaper app, then install 1.1.0 and import the photo again. Uninstalling clears the old app's private image and preferences.
