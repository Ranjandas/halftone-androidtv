# Website Screenshots & Videos (`site/media/`)

Drop real 16:9 captures (recommended `1920×1080`, saved as JPEG at ~85 quality — halftone wallpapers are 2–3 MB as PNG) into this directory and the website will automatically replace the matching halftone placeholders on `site/index.html` — no HTML edits needed as long as the filenames match the table below.

| Filename | Slot on `index.html` | Notes |
| --- | --- | --- |
| `hero-demo.mp4` | Hero TV Bezel (looping demo video) | H.264 MP4, 10–20s loop, muted. Current clip is 1280×720 @ 24 fps (see note below) |
| `hero-poster.jpg` | Hero TV Bezel poster / fallback image | Shown before video loads or if no MP4 is present |
| `christmas-home.jpg` | Showcase 01 — Seasonal Christmas | Home screen with Christmas theme & elves |
| `newsprint-home.jpg` | Showcase 02 — Newsprint | Home screen with Newsprint theme |
| `eink-theme.jpg` | Showcase 03 — Pure E-Ink | Home screen with E-Ink grayscale theme |
| `ambient-screensaver.jpg` | Showcase 04 — Ambient & Screensaver | Ambient clock or Android TV Screensaver |
| `settings-themes.jpg` | Showcase 05 — Settings & Themes | Settings drawer showing the 9-card theme grid |
| `weather-calendar.jpg` | Showcase 06 — Weather & Calendar | Weather card & private iCal next event |

## Quick capture via ADB

```sh
adb exec-out screencap -p > christmas-home.png
sips -s format jpeg -s formatOptions 86 christmas-home.png --out site/media/christmas-home.jpg   # macOS; or ImageMagick -quality 86

# screenrecord's frame rate drops with capture size on a 4K Google TV Streamer
# (~6 fps at 1920×1080, ~15 fps at 1280×720, ~20 fps at 1024×576), so record small and upscale:
adb shell screenrecord --size 1024x576 --bit-rate 10000000 --time-limit 19 /sdcard/hero.mp4
adb pull /sdcard/hero.mp4 hero-raw.mp4
ffmpeg -i hero-raw.mp4 -vf "fps=24,scale=1280:720:flags=lanczos,format=yuv420p" \
  -c:v libx264 -preset slow -crf 21 -movflags +faststart -an site/media/hero-demo.mp4
```
