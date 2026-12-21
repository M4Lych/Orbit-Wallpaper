# Changelog

## 1.1.0
- Replaced the two-layer wallpaper composition with one opaque, full-screen image layer.
- Added diagonal-based coverage so the image remains edge-to-edge at every rotation angle.
- Added adjustable zoom/distance (1.00x-2.00x).
- Changed the 30 fps Handler loop to Choreographer frame callbacks.
- Uses hardware-accelerated SurfaceHolder Canvas when available.
- Moved bitmap decoding to a background executor.
- Keeps one decoded RGB_565 bitmap and pauses rendering while not visible.
