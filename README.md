# Halftone for Android TV

A calm, colour e-paper style launcher for Android TV and Google TV, rewritten natively in Kotlin and Jetpack Compose for TV from [Halftone for Tizen](https://github.com/Ranjandas/halftone). It looks like matte paper printed in soft inks, powered by a GPU-accelerated halftone wallpaper engine.

- **Website:** https://ranjandas.github.io/halftone-androidtv/
- **Interactive preview:** https://ranjandas.github.io/halftone-androidtv/preview/
- **Install guide:** https://ranjandas.github.io/halftone-androidtv/install.html
- **User guide:** https://ranjandas.github.io/halftone-androidtv/guide.html
- **Releases & APK downloads:** https://github.com/Ranjandas/halftone-androidtv/releases
- **Original Tizen project:** https://github.com/Ranjandas/halftone

## Highlights

- **GPU halftone wallpaper:** Native AGSL `RuntimeShader` (Android 13+ / API 33+) with automatic hardware Canvas shader fallback (Android 8.0–12 / API 26–32), across 8 themes (including pure grayscale **E-Ink** and an animated seasonal **Christmas** theme), solar **Follows the day**, and 8 patterns including animated **Weather** conditions.
- **Live weather & calendar:** Open-Meteo primary forecasts with keyless MET Norway fallback, place search or IP auto-detection, offline caching, and private iCal (`.ics` / `webcal://`) next-event line.
- **Profiles, Kids PIN & OLED care:** Up to 6 family profiles, Kids mode & 4-digit Kids PIN, sub-pixel shift, idle Ambient mode, gentle wind-down warmth, break reminder, and a native Android TV `DreamService` screensaver.
- **True Home launcher & TV inputs:** Registers `CATEGORY_HOME` + `CATEGORY_LEANBACK_HOME` and switches connected HDMI/tuner inputs via `TvInputManager` (auto-hides inputs on streaming sticks).
- **Tizen-compatible Backup & Restore:** Reads and writes `halftone-settings.json` (`kind = "halftone-settings"`, schema v4–v6) over SAF/local file, web link, or an ephemeral Wi-Fi **Phone or computer (QR)** web companion.
- **About Halftone:** Shows exact version, version code, build date/timestamp, Git commit SHA, build type, Default Home status, display info, GPU renderer, privacy summary, and a QR code to the online user guide.

## Sideload via ADB

Download `Halftone-AndroidTV-v0.5.0.apk` from [GitHub Releases](https://github.com/Ranjandas/halftone-androidtv/releases) and install on an Android TV / Google TV device with Wireless debugging (or port `5555`) enabled:

```sh
adb pair <TV_IP>:<PAIRING_PORT>   # once for Wireless debugging
adb connect <TV_IP>:<DEBUG_PORT>
adb install -r Halftone-AndroidTV-v0.5.0.apk
adb shell am start -n io.github.ranjandas.halftone/.MainActivity
```

## Architecture

- `:halftone-core`: Pure JVM Kotlin library containing themes, day-part math, weather/calendar/TV-input parsing, profiles/PIN logic, settings diffing/migrations/backups, OLED pixel-shift math, and halftone icon darkness calculation.
- `:app`: Native Android TV launcher (`minSdk 26`, `targetSdk 35`) built with Jetpack Compose for TV, AGSL + hardware Canvas shaders, DataStore persistence, native `DreamService` screensaver, ephemeral `LanBackupServer`, and bundled SIL OFL typefaces (Literata & Figtree).

## Build, Test & Release

```sh
# Unit tests, Compose UI tests, Android lint, and debug APK
./gradlew :halftone-core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# Release APK (locally with debug key fallback, or configure KEYSTORE_FILE/KEY_ALIAS/KEYSTORE_PASSWORD/KEY_PASSWORD)
HALFTONE_ALLOW_DEBUG_SIGN=true ./gradlew :app:assembleRelease
```

Tagged `v*` pushes run `.github/workflows/release.yml` automatically. Configure GitHub repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` to sign tagged release APKs with a permanent release certificate.

Halftone is MIT-licensed, open-source software and is not affiliated with Google or Android TV.
