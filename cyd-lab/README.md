# CYD Lab (Android)

A lightweight Android WebView shell for a public Wokwi ESP32-2432S028R / Cheap Yellow Display project.

## What it does

- Opens a CYD project with an editable Arduino sketch and simulated board.
- Uses Wokwi's online build/simulation pipeline for sketch compilation and execution.
- The BIN toolbar action sends F1 to Wokwi's editor; choose Upload Firmware and Start Simulation and select a .bin file in Android's file picker.
- Provides a quick reference for the virtual Wi-Fi network.

## Network behaviour

The emulated ESP32 can join Wokwi-GUEST with an empty password (channel 6 in Arduino examples). Wokwi routes outbound Internet traffic through its public IoT gateway. The phone uses its normal active Internet connection to reach Wokwi, but the firmware does not get direct access to Android's local network, hotspot clients, or localhost. Public-gateway traffic is monitored and may be limited; do not use it for private credentials or sensitive data.

## Firmware upload

For ESP32, Wokwi accepts .bin, .elf, .uf2, and flasher_args.json. For a full flash image, merge the bootloader, partition table, and application into one .bin before upload. Application-only images may require the correct flash offset and partition layout.

## Build APK

The project is built by GitHub Actions using Java 17, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Gradle 8.9, Android SDK 35, and explicit platform-tools installation.

Output: app/build/outputs/apk/debug/app-debug.apk.

## Important limitation

This is an online simulator client, not a standalone ESP32 emulator engine. Wokwi supplies the CYD board model, compiler, and simulation runtime. A network connection and (for saving projects) a Wokwi account may be required. This shell does not claim full electrical equivalence to every CYD clone or revision.
