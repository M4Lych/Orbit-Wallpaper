# Gebra — Live Media Wallpaper

**Gebra 1.4.0** is an Android live-media wallpaper and charging screensaver project. The application uses separate media settings for the Home Screen and Charging Display.

## Highlights

- Independent **Photo / Video** selection for Home Screen and Charging Display.
- Select separate photos and videos for each destination.
- Optional 360-degree continuous rotation for still photos.
- Manual video orientation from 0° to 360°.
- Independent zoom and focal-point (X/Y) controls for each destination.
- Video display modes: **Fill screen** (cover) or **Show entire frame** (contain).
- Silent looping video playback.
- Charging overlay with clock, date, and battery percentage.
- Category-based settings UI with Light and Dark themes.
- Android `WallpaperService` for Home Screen and `DreamService` for charging screensaver.
- OpenGL ES video renderer. Hardware decoding is used when supported by the device.

## Important behavior

- Home Screen and Charging Display each store an explicit media mode. Choosing Video does not silently change the mode of the other destination.
- Charging Display uses a `TextureView` surface and the shared OpenGL renderer. This avoids the previous `SurfaceView` stacking issue where video could appear in the system preview but not reliably in the active screensaver.
- The video renderer applies rotation, scale, and X/Y offsets before drawing to the output surface.
- Still-image rotation and video orientation are separate controls. Continuous 360° rotation applies only to still photos; video angle is a fixed user-selected orientation.
- Videos are looped and muted. The app releases the decoder when the WallpaperService is hidden or DreamService stops.
- The charging screensaver can only be shown while Android is running. A fully powered-off phone cannot run an installed app; screensaver mode turns the panel on at a dim level.
- Android / One UI may decide when a DreamService is started. Set **Gebra Charging** as the system screensaver and select the charging trigger where available.

## Video guidance

- MP4 with H.264 video is recommended for broad Android compatibility.
- The import limit is 200 MB per video.
- Start with 720p video on devices with limited RAM, then test higher resolutions.
- Video angle can be set in one-degree increments from 0° to 360°.
- **Fill screen** crops edges as needed. **Show entire frame** preserves the complete frame and may show black bars.

## Photo guidance

- JPG, PNG, and WebP are accepted up to 100 MB.
- Charging Display can use its own photo. If none is selected, it falls back to the Home Screen photo.
- Existing v1.3.x photos, videos, and compatible preferences are retained through a small storage migration; previously saved videos are detected as the initial media mode when upgrading.
- Imported media is copied into Gebra's private app storage so the live services do not depend on temporary document-picker grants.

## Build

The project targets Android 8.0 (API 26) and uses Kotlin with Android Gradle Plugin 8.7.3.

```bash
gradle --no-daemon assembleDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions workflow: **Build Gebra APK**. It uploads an artifact named `gebra-debug-apk`.

## Install / setup

1. Build and install the debug APK.
2. Open Gebra and configure the Home Screen category.
3. Select Photo or Video, import the media, adjust zoom and focal point, and set video angle if required.
4. Tap **Apply as Live Wallpaper**, then choose the Home Screen in Android's wallpaper preview.
5. Configure Charging Display separately.
6. Open Android Screensaver settings, choose **Gebra Charging**, and set the charging trigger if your One UI version exposes it.

## Compatibility note

This project has been structured for Android 8.0+ and is intended to be built by GitHub Actions with JDK 17 and Gradle 8.9. Hardware-specific playback still needs device testing. Different Android video decoders may reject particular codecs, profiles, frame rates, or resolutions.

## Credits

- **Project direction and developer:** M4Lych Dev
- **AI-assisted implementation and code-modeling support:** Mikari Shirayuki Models
- **Temporary launcher artwork:** supplied by the project owner; replace it when the final Gebra icon is ready.

## License

Source code: MIT License. See [`LICENSE`](LICENSE).

Third-party media, NASA assets, and user-selected artwork remain subject to their respective copyrights and usage terms. The MIT license applies to the project source code, not to media files that users import or download.

## Upgrade note for debug builds

The Android application ID remains `com.mikari.orbitwallpaper` so app-private media and settings can remain available across upgrades **when the signing certificate is the same**. GitHub Actions debug builds can use a different debug signing key on different runners. If Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the new APK was signed with a different key: back up selected media first, uninstall the older debug APK, then install the new one. For seamless future updates, configure a persistent release keystore in GitHub Actions secrets rather than distributing ephemeral debug signatures.
