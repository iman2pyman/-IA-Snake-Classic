# IA Snake Classic

An Android Kotlin starter implementation inspired by the monochrome LCD look and simple controls of the Nokia 1100-era Snake game.

## Build
- Android Studio Ladybug or newer
- JDK 17
- Android SDK 35

Open this folder in Android Studio and run the `app` configuration.

## Current prototype
- Monochrome green LCD-style playfield
- Pixel-grid snake and food
- Four-direction touch buttons and swipe/tap direction input
- Score, start/pause, restart, collision and speed increase

## Fidelity note
This is the first playable foundation, not yet a verified frame-for-frame reproduction of Nokia 1100 Snake II. The exact original maze layouts, level progression, timing, and screen typography need device/reference validation before claiming a faithful recreation.


## Continuous integration
GitHub Actions builds a debug APK on every push to `main` and uploads it as the `IA-Snake-Classic-debug` artifact.
