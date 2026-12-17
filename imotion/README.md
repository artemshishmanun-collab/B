# iMotion

Single-APK Android application with a launcher settings panel and a Modern LSPosed module entry point.

## Current milestone: safe bootstrap
- Russian / English settings UI.
- Local preferences for enable, speed, and animation style.
- Diagnostic status code with one-tap copy.
- Modern Xposed API 102 metadata and entry class.
- Initial LSPosed scope is limited to the app itself. No SystemUI or system_server hooks are installed.

**Important:** This build is not yet an iOS-like system-wide animation engine. The settings panel is a working scaffold; the enable switch does not alter system transitions. Samsung One UI animation hooks must be implemented and validated separately before enabling any system process scope.

## Build
From this directory: `gradle assembleDebug`.
