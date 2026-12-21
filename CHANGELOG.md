# Changelog

## 1.3.0
- Added separate custom video sources for Home Screen and Charging Display.
- Added local video import (up to 100 MB per display) with basic video metadata validation.
- Added native Android `MediaPlayer` playback with looping enabled, muted audio, and center-crop scaling.
- Video playback is tied to each service lifecycle and is released when the wallpaper becomes invisible or the charging dream stops.
- Added independent optional 360-degree rotation switches for still images on Home Screen and Charging Display. Rotation is OFF by default.
- Still-image zoom remains independently configurable for Home Screen and Charging Display. Videos automatically center-crop to fill the display.
- Charging Display can use a video different from the Home Screen video.

## 1.2.0
- Added `OrbitChargingDreamService` based on Android `DreamService` for charging/idle screensaver mode.
- Added system screensaver settings shortcut and Samsung setup instructions.
- Added independent Charging Display zoom control and optional time/date/battery overlay.
- Expanded Home Screen zoom and Charging Display zoom to 0.50x–2.00x; sub-1.00x uses an opaque black surround rather than revealing the previous wallpaper.
- Added shared reference-counted `BitmapStore` so Home wallpaper and charging screensaver reuse one decoded bitmap within the process.
- Home wallpaper releases its bitmap while not visible; Charging Dream releases it when stopped.
- Shared rendering helper keeps single-layer opaque rendering in both modes.

## 1.1.0
- Replaced the two-layer wallpaper composition with one opaque, full-screen image layer.
- Added diagonal-based coverage for a full turn.
- Added zoom control.
- Changed the 30 fps Handler loop to Choreographer frame callbacks.
- Uses hardware-accelerated SurfaceHolder Canvas when available.
- Moves bitmap decoding off the main/render thread and pauses while not visible.
