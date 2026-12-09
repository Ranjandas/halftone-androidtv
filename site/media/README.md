# Website Screenshots & Videos (`site/media/`)

Drop real 16:9 captures (recommended `1920×1080`) into this directory and the website will automatically replace the matching halftone placeholders on `site/index.html` — no HTML edits needed.

| Filename | Slot on `index.html` | Notes |
| --- | --- | --- |
| `hero-demo.mp4` | Hero TV Bezel (looping demo video) | H.264 MP4, 1080p, 10–20s clip works best |
| `hero-poster.png` | Hero TV Bezel poster / fallback image | Shown before video loads or if no MP4 is present |
| `christmas-home.png` | Showcase 01 — Seasonal Christmas | Home screen with Christmas theme & elves |
| `morning-home.png` | Showcase 02 — Morning Paper | Home screen with Morning Paper theme |
| `eink-theme.png` | Showcase 03 — Pure E-Ink | Home screen with E-Ink grayscale theme |
| `ambient-screensaver.png` | Showcase 04 — Ambient & Screensaver | Ambient clock or Android TV Screensaver |
| `settings-themes.png` | Showcase 05 — Settings & Themes | Settings drawer showing the 9-card theme grid |
| `weather-calendar.png` | Showcase 06 — Weather & Calendar | Weather card & private iCal next event |

## Quick capture via ADB

```sh
adb exec-out screencap -p > site/media/christmas-home.png
adb shell screenrecord --time-limit 15 /sdcard/hero-demo.mp4 && adb pull /sdcard/hero-demo.mp4 site/media/hero-demo.mp4
```
