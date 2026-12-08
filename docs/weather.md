# Weather provider

Decision (December 2026): **[Open-Meteo](https://open-meteo.com/)** as the primary forecast and geocoding provider, with **[MET Norway (`api.met.no`)](https://api.met.no/)** as an automatic keyless fallback on native Android TV.

## Primary: Open-Meteo

| Need | Open-Meteo |
| --- | --- |
| Free tier | Free for non-commercial use: 600 calls/min, 5,000/hr, 10,000/day per IP. Halftone refreshes once every 30 minutes (~50 calls/day per TV). |
| Terms for an open-source TV launcher | Covers free non-commercial apps with no ads or subscriptions. Data is CC BY 4.0, so Halftone credits Open-Meteo on the weather card and in About Halftone. |
| API key | None. No secrets ship in the APK. |
| Forecast data | Blends ECMWF IFS HRES (9 km, Cycle 50R1), DWD ICON, NOAA GFS/HRRR, Météo-France, JMA, and GEM. *(Note: BOM ACCESS-G open-data delivery remains paused since June 2025, so Australian locations use ECMWF IFS + GFS/ICON.)* |
| Single-request fields | Current temperature, humidity, wind speed, WMO weather code, `is_day`; 5-day highs/lows/codes; **sunrise and sunset** for each day (driving *Follows the day* and the Morning edition); plus global place search by name. |

### Open-Meteo endpoints used

- Forecast: `https://api.open-meteo.com/v1/forecast?latitude=…&longitude=…&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&timezone=auto&forecast_days=6`
- Place search: `https://geocoding-api.open-meteo.com/v1/search?name=…&count=5&language=en&format=json`

## Automatic Keyless Fallback: MET Norway (`api.met.no`)

On Tizen, MET Norway could not be used from browser JavaScript because browsers restrict setting a custom `User-Agent` header. Native Android (`OkHttp` / `HttpURLConnection`) can set a compliant `User-Agent` (`HalftoneAndroidTV/<version> (https://github.com/Ranjandas/halftone-androidtv)`).

When Open-Meteo fails or rate-limits a device, Milestone 2's `WeatherProvider` automatically falls back to MET Norway (`Locationforecast 2.0` + `Sunrise 3.0`) so the weather card and *Follows the day* keep working seamlessly. MET Norway data is CC BY 4.0 and requires no API key.

## Alternatives considered

- **OpenWeatherMap, WeatherAPI, Tomorrow.io, Pirate Weather:** All require API keys/accounts; embedding a key in an open-source APK exposes it to anyone who unpacks the APK.
- **NOAA / NWS (`weather.gov`):** Keyless and public domain, but US-only.
