# CYD Lab 2.0

Android app with two modes.

- OFFLINE bundles Espressif ESP-EMU v1.6.0 WebAssembly files inside the APK. It runs supported ESP32-family firmware locally in Android WebView; firmware stays on the device.
- CYD ONLINE opens the Wokwi CYD project with its online source editor, compiler and board simulation.

## Offline mode limits

The offline emulator accepts a merged firmware image; it does not compile Arduino source code in the app. Browser emulation has no real Internet path by default. Wi-Fi association and DHCP are simulated internally. A relay is needed for external networking.

This is an ESP32 SoC emulator, not yet a complete CYD board model. In particular, the CYD TFT and touch controller are not yet connected as virtual peripherals. The online Wokwi mode remains available for a board-level visual simulation.

## Build

GitHub Actions downloads the pinned Espressif ESP-EMU v1.6.0 WASM release, puts its web bundle in Android assets, and builds the APK. Java 17, AGP 8.7.3, Kotlin 2.0.21, Gradle 8.9 and Android SDK 35 are used. Android SDK setup explicitly installs platform-tools.


The build workflow extracts the release archive with its top-level directory stripped, then verifies both the local web entry point and the WebAssembly runtime before compiling the APK. The launcher icon is a custom CYD-inspired vector asset.
