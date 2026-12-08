# Halftone for Android TV

A calm, colour e-paper style launcher for Android TV, rewritten natively in Kotlin and Jetpack Compose for TV from [Halftone for Tizen](https://github.com/Ranjandas/halftone). It looks like matte paper printed in soft inks, with a GPU-accelerated halftone wallpaper.

- **Website and user guide:** https://ranjandas.github.io/halftone-androidtv/ (coming in Milestone 4)
- **Original Tizen project:** https://github.com/Ranjandas/halftone

## Architecture

- `:halftone-core`: Pure JVM Kotlin library containing themes, day-part math, weather/calendar parsing, profiles/PIN logic, settings diffing & migrations, OLED pixel-shift math, and halftone icon darkness calculation.
- `:app`: Native Android TV launcher (`minSdk 26`, `targetSdk 35`) built with Jetpack Compose for TV, AGSL GPU shaders (API 33+) with a hardware Canvas/GPU fallback (API 26–32), DataStore persistence, and bundled SIL OFL typefaces (Literata & Figtree).

## Build & Test

```sh
./gradlew :halftone-core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Halftone is an independent, open-source project and is not affiliated with Google or Android TV.
