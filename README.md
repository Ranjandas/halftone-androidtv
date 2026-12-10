<p align="center">
  <img src="site/icon.png" alt="Halftone for Android TV" width="112" />
</p>

<h1 align="center">Halftone for Android TV</h1>

<p align="center">
  <strong>A calm, colour e-paper launcher for Android TV and Google TV.</strong><br/>
  Matte paper, soft printed inks, zero ads, and a GPU-accelerated halftone wallpaper engine — built natively in Kotlin and Jetpack Compose for TV.
</p>

<p align="center">
  <a href="https://github.com/Ranjandas/halftone-androidtv/releases"><img src="https://img.shields.io/github/v/release/Ranjandas/halftone-androidtv?include_prereleases&style=flat-square&color=b84038" alt="Latest Release" /></a>
  <a href="https://github.com/Ranjandas/halftone-androidtv/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Ranjandas/halftone-androidtv/ci.yml?style=flat-square&label=CI" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Android%20TV-API%2026%2B-35684e?style=flat-square" alt="Android TV API 26+" />
  <a href="LICENSE"><img src="https://img.shields.io/github/license/Ranjandas/halftone-androidtv?style=flat-square" alt="MIT License" /></a>
</p>

<p align="center">
  <a href="https://ranjandas.github.io/halftone-androidtv/">Website</a> ·
  <a href="https://ranjandas.github.io/halftone-androidtv/install.html">Install Guide</a> ·
  <a href="https://ranjandas.github.io/halftone-androidtv/guide.html">User Guide</a> ·
  <a href="https://github.com/Ranjandas/halftone-androidtv/releases">Download APK</a>
</p>

---

## Why Halftone?

Modern TV home screens have turned the living room into a billboard. **Halftone** brings back the quiet feel of printed paper and colour e-ink: a broadsheet-style masthead, a clear clock, live local weather, your apps (with optional halftone-printed icons), and nothing trying to sell you anything.

## Features

### Printed Palettes & GPU Halftone Engine
- **8 curated paper themes:** **Newsprint**, **Seaglass**, **Riso**, **Kraft**, **Moss**, **Night Paper**, pure grayscale **E-Ink**, and an animated seasonal **Christmas** theme (with automatic Day Pastel & Night Navy palettes).
- **Follows the day:** Automatically shifts palettes across morning, afternoon, evening, and night using real local sunrise/sunset times.
- **Native GPU shaders:** Powered by an Android 13+ **AGSL `RuntimeShader`** with an automatic hardware Canvas fallback for Android 8.0–12 (API 26–32), across 8 halftone patterns including live **Weather** animations.
- **Seasonal Christmas theme:** Gently falling snow, Santa's sleigh and gliding angel in the upper sky, warm twinkling lights, and **Pip & Holly** — two little elves who sit on your app cards, wave, and calmly wander from card to card. Includes a **Christmas for all profiles** household toggle.
- **Motion modes:** Choose between **Flowing**, **E-Ink steps**, or **Still** (zero motion, instant transitions).

### Home Screen, Apps & TV Inputs
- **Clean editorial layout:** Broadsheet masthead with edition number, Word of the Day, sunrise/sunset, and next calendar event, paired with a large readable clock and weather card.
- **All installed apps or curated shelf:** Toggle **Show all installed apps** to bring every installed TV app onto the home screen automatically, or curate and reorder your favourites with long-press **OK**.
- **Halftone icon printing:** Style app icons as colour halftone prints, monochrome ink, or original full colour.
- **True Home launcher + no-ADB Home takeover:** Registers `CATEGORY_HOME` and `CATEGORY_LEANBACK_HOME`, and includes an optional **Accessibility Home-button takeover** so users on Google TV / Android TV can make Halftone their default launcher right from TV settings — no ADB required.
- **Connected TV inputs:** Automatically lists and switches HDMI/tuner inputs via `TvInputManager` (and hides the row on streaming sticks with no inputs).

### Live Weather & Private Calendar
- **Keyless live weather:** Uses [Open-Meteo](https://open-meteo.com/) as primary forecast provider with automatic [MET Norway](https://api.met.no/) fallback, place search or IP auto-location, offline caching, and hourly + 5-day outlooks. See [`docs/weather.md`](docs/weather.md).
- **Private iCal agenda:** Paste any read-only `.ics` or `webcal://` URL to show your next upcoming event in the masthead.

### Family Profiles, Kids PIN & OLED Care
- **Up to 6 profiles:** Individual themes, app order, visibility, and icon styles per person, with an optional **"Who's watching?"** launch picker.
- **Kids mode & 4-digit PIN:** Lock Settings and adult profiles behind a D-pad-friendly 4-digit PIN.
- **OLED burn-in protection:** Periodic sub-pixel shift, idle **Ambient** mode, gentle quiet-hours warmth, watching-time break nudge, and a native Android TV **`DreamService`** system screensaver.

### Backup, Restore & About
- **Portable JSON backups:** Export and import `halftone-settings.json` (`kind = "halftone-settings"`) via local storage/SAF, a web URL, or an ephemeral local Wi-Fi **QR code web companion** from your phone or laptop.
- **Transparent About screen:** Displays version, version code, UTC build date/timestamp, Git commit SHA, build type, Default Home status, display metrics, active GPU renderer, privacy summary, and a QR code to the User Guide.

---

## Installation

### Option 1: Install directly on your TV (no computer needed)
1. Download the latest `Halftone-AndroidTV-v*.apk` from [GitHub Releases](https://github.com/Ranjandas/halftone-androidtv/releases) using a TV file manager or Downloader app.
2. Allow installing unknown apps when prompted and install Halftone.
3. Open Halftone → **Home settings** → **Default launcher** to enable the built-in **Home button takeover** (via Android Accessibility) or set Halftone as your default Home app.

See the full step-by-step [Install Guide](https://ranjandas.github.io/halftone-androidtv/install.html).

### Option 2: Sideload via ADB
Enable **Developer options → Wireless debugging** (or Network debugging) on your Android TV / Google TV device:

```sh
adb pair <TV_IP>:<PAIRING_PORT>   # once for Wireless debugging
adb connect <TV_IP>:<DEBUG_PORT>
adb install -r Halftone-AndroidTV-v0.5.5.apk
adb shell am start -n io.github.ranjandas.halftone/.MainActivity
```

---

## Privacy

Halftone has **zero analytics, zero telemetry, zero ads, and zero accounts**.
- All settings, profiles, and PINs stay on your TV in Android DataStore.
- The only outbound network requests are the ones you opt into: weather forecasts (Open-Meteo / MET Norway), optional place geocoding, and your optional `.ics` calendar URL.
- The QR Backup companion runs strictly on your local Wi-Fi network and shuts down immediately when you close the overlay.

---

## Architecture

| Module | Purpose |
| --- | --- |
| `:halftone-core` | Pure JVM Kotlin library: themes & palettes, solar day-part math, weather/iCal/TV-input models, profiles & PIN rules, settings diffing/migrations/backups, OLED pixel-shift math, and halftone icon darkness calculation. |
| `:app` | Native Android TV launcher (`minSdk 26`, `targetSdk 35`) in Jetpack Compose for TV: AGSL & Canvas wallpaper renderers, DataStore persistence, Accessibility Home-button takeover service, native `DreamService` screensaver, ephemeral `LanBackupServer`, and bundled SIL OFL typefaces (Literata & Figtree). |
| `site/` | Static documentation website, install guide, and user guide deployed automatically to GitHub Pages. |

---

## Building, Testing & Production Signing

### Local Development & Tests

```sh
# Run JVM core tests, Compose Robolectric UI tests, Android Lint, and build debug APK
./gradlew :halftone-core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

### Production Release Builds & Signing Keys

Every production APK must be signed with the **same release keystore** so users can upgrade in place (`v0.5.5` → `v0.6.0` → `v1.0.0`) without uninstalling and losing their settings.

1. **Generate a permanent keystore (once, locally — never commit it):**
   ```sh
   keytool -genkeypair -v \
     -keystore halftone-release.keystore \
     -alias halftone \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Build a signed release APK locally:**
   ```sh
   KEYSTORE_FILE=/path/to/halftone-release.keystore \
   KEYSTORE_PASSWORD=... \
   KEY_ALIAS=halftone \
   KEY_PASSWORD=... \
   ./gradlew :app:assembleRelease
   ```
   *(For quick local release testing without a production keystore, pass `HALFTONE_ALLOW_DEBUG_SIGN=true ./gradlew :app:assembleRelease`.)*
3. **Automated GitHub Releases:** Add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` under **GitHub → Settings → Secrets and variables → Actions**. Pushing a matching `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml) to verify `version.properties`, run tests, sign the release APK, and publish it to GitHub Releases.

Full signing & release checklist: [`docs/releasing.md`](docs/releasing.md).

---

## License

Halftone is open-source software licensed under the [MIT License](LICENSE). It is an independent project and is not affiliated with Google or Android TV.
