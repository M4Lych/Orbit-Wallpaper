# Changelog

## 1.4.0 — Gebra

### Branding and UI
- Renamed the app from Orbit Wallpaper to **Gebra** while keeping the existing Android application ID (`com.mikari.orbitwallpaper`) to preserve app-data upgrade compatibility.
- Replaced the single long settings page with category navigation: Home Screen, Charging Display, Appearance, Playback & Performance, and Credits & License.
- Introduced a clean Light theme and optional Dark theme.
- Added a temporary square launcher icon cropped from artwork supplied by the project owner.
- Added M4Lych Dev and Mikari Shirayuki Models credits and an MIT source-code license.

### Media modes
- Added explicit independent Photo / Video mode selection for Home Screen and Charging Display.
- Added independent Home and Charging photos; Charging falls back to the Home photo if no separate photo is selected.
- Kept separate Home and Charging videos.
- Added independent video orientation controls from 0° to 360°.
- Added independent X/Y focal-point controls and zoom for both destinations.
- Added video Fill Screen / Show Entire Frame choices.

### Rendering and playback
- Added a shared OpenGL ES video renderer for WallpaperService and DreamService, applying rotation, zoom, and focal-point transforms to video frames.
- Replaced Charging Dream's video output with TextureView + OpenGL rendering to address cases where video appeared in system preview but not in the active screensaver.
- Kept continuous 360° rotation as an optional feature for still photos only.
- Kept looping and muted video playback; release decoder resources when services are hidden or stopped.

### Platform and performance
- Increased the video import limit to 200 MB; photo import limit remains 100 MB.
- Added per-file reference-counted image bitmap caching for separate Home and Charging photos.
- Kept package/application ID and compatible preference keys unchanged for in-place upgrades.
- Added migration fallbacks for the previous shared photo and previously saved videos.

### Notes
- Source structure and resources were reviewed. A complete Android Gradle build and physical Galaxy M21 playback test have not yet been run in this environment.

## 1.4.0 — Gebra rebrand and media controls

- Renamed the app display name and project to **Gebra** while retaining the existing Android application ID for data compatibility.
- Replaced the temporary launcher icon with a square 512×512 crop of the artwork supplied by the project owner.
- Reorganized settings into Home Screen, Charging Display, Appearance, Playback & Performance, and Credits & License categories.
- Added explicit, independent Photo / Video modes for Home Screen and Charging Display.
- Added a shared OpenGL ES video renderer to support arbitrary 0°–360° video rotation, zoom, focal-point X/Y offsets, and Fill / Contain framing.
- Switched the charging video output to a TextureView-backed renderer to address video not appearing in the active screensaver while appearing in system preview.
- Added muted looping playback, per-destination media storage, import validation, and resource cleanup when wallpaper/screensaver services stop.
- Added MIT source-code license and project credits for M4Lych Dev and Mikari Shirayuki Models.
- Hardened renderer shutdown by waiting briefly for EGL cleanup before the host surface is released.
- Preserve the exact 360° video rotation setting (visually equivalent to 0°) in preferences.
