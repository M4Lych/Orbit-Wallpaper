# Orbit Wallpaper

A lightweight native Android live wallpaper that rotates a still image on the **Home screen**. It uses Android's `WallpaperService` and draws the image directly to the wallpaper surface; it does not generate or play a video.

## Features

- Real Android Live Wallpaper service (not a home-screen widget or lock-screen video).
- Choose any local image through Android's document picker.
- Optional one-tap download of NASA's Carina Nebula image. It is cached locally and works offline after download.
- Continuous 360-degree rotation, adjustable from 15 seconds to 10 minutes per turn.
- Clockwise / counter-clockwise direction.
- Static image fill layer behind the rotating photo to avoid black corners on a portrait display.
- Rendering is about 30 fps and stops while Android reports the wallpaper is not visible.
- Downsamples very large selected images before decoding to reduce memory use.

## Build with Android Studio

Open this folder as an Android project. Use JDK 17, Gradle 8.9, and Android SDK platform 35. Run the `assembleDebug` Gradle task.

## Build APK using GitHub Actions (phone-friendly)

1. Create a new GitHub repository and upload the contents of this folder (the `.github` folder must be included).
2. Open the repository's **Actions** tab.
3. Select **Build Orbit Wallpaper APK** and tap **Run workflow**, or push a commit to `main` / `master`.
4. When the run finishes, open its summary and download the `orbit-wallpaper-debug-apk` artifact.
5. Extract the artifact ZIP and install `app-debug.apk` on the Android phone.

## Use on the phone

1. Install and open Orbit Wallpaper.
2. Tap **Unduh foto Carina Nebula dari NASA** (internet needed once), or choose an image from the phone.
3. Set rotation speed and direction.
4. Tap **Terapkan sebagai Live Wallpaper**.
5. In Android / Samsung's wallpaper preview, choose **Home screen / Layar depan**. The exact wording depends on One UI. Do not choose Lock screen if you only want the Home screen animated.

## Device notes

- Minimum Android: 8.0; intended test device: Samsung Galaxy M21 on Android 12.
- For battery life, the animation is paused when the wallpaper service is not visible. Launcher behaviour can vary.
- This is a 2D rotation of a still image around the centre. A dimmed, enlarged copy of the same image fills the background while the foreground copy turns, so corners do not show black gaps.
- A live wallpaper may use more power than a static photo. Slower rotation intervals are recommended for everyday use.

## NASA image source

Carina Nebula Complex, NASA's Nancy Grace Roman Space Telescope.
NASA page: https://science.nasa.gov/asset/roman/carina-nebula-complex/
Credit: NASA, STScI, Caltech/IPAC; image processing: Joseph DePasquale (STScI), Alyssa Pagan (STScI), Robert Hurt (Caltech/IPAC), Dario Fadda (Caltech/IPAC), and Maxime Rizzo (NASA-GSFC).

The app downloads the 2000-pixel web rendition from NASA's asset CDN when the user presses the download button. The image is not bundled in the APK.
