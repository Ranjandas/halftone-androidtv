package io.github.ranjandas.halftone.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class DailyForecast(
    val icon: String,
    val hi: Int,
    val lo: Int,
    val date: String,
)

@Serializable
data class ForecastData(
    val t: Int,
    val c: String,
    val i: String,
    val isDay: Boolean,
    val hi: Int,
    val lo: Int,
    val h: Int,
    val w: Int,
    val d: List<DailyForecast>,
    val days: List<String> = emptyList(),
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
    val provider: String = "Open-Meteo",
    val utcOffsetSeconds: Int? = null,
)

@Serializable
data class WeatherCache(
    val key: String,
    val atMs: Long,
    val data: ForecastData,
)

data class PlaceResult(
    val name: String,
    val detail: String,
    val lat: Double,
    val lon: Double,
)

enum class WeatherStatusState {
    LOADING,
    LIVE,
    OFFLINE,
    OLD,
    NONE,
}

data class WeatherStatus(
    val state: WeatherStatusState,
    val text: String,
)

object WeatherModel {
    const val WEATHER_REFRESH_MS: Long = 30L * 60 * 1000
    const val WEATHER_STALE_MS: Long = 3L * 60 * 60 * 1000

    private val json = Json { ignoreUnknownKeys = true }

    val WMO: Map<Int, Pair<String, String>> = mapOf(
        0 to ("sun" to "Clear"),
        1 to ("sun" to "Mainly clear"),
        2 to ("pc" to "Partly cloudy"),
        3 to ("cloud" to "Overcast"),
        45 to ("fog" to "Fog"),
        48 to ("fog" to "Fog"),
        51 to ("rain" to "Light drizzle"),
        53 to ("rain" to "Drizzle"),
        55 to ("rain" to "Heavy drizzle"),
        56 to ("rain" to "Freezing drizzle"),
        57 to ("rain" to "Freezing drizzle"),
        61 to ("rain" to "Light rain"),
        63 to ("rain" to "Rain"),
        65 to ("rain" to "Heavy rain"),
        66 to ("rain" to "Freezing rain"),
        67 to ("rain" to "Freezing rain"),
        71 to ("snow" to "Light snow"),
        73 to ("snow" to "Snow"),
        75 to ("snow" to "Heavy snow"),
        77 to ("snow" to "Snow grains"),
        80 to ("rain" to "Showers"),
        81 to ("rain" to "Showers"),
        82 to ("rain" to "Heavy showers"),
        85 to ("snow" to "Snow showers"),
        86 to ("snow" to "Snow showers"),
        95 to ("storm" to "Thunderstorm"),
        96 to ("storm" to "Thunderstorm"),
        97 to ("storm" to "Thunderstorm"),
        99 to ("storm" to "Thunderstorm"),
    )

    fun describeWeather(code: Int?): Pair<String, String> =
        if (code != null) (WMO[code] ?: ("cloud" to "Cloudy")) else ("cloud" to "Cloudy")

    fun placeKey(place: Place): String =
        String.format(Locale.US, "%.2f,%.2f", place.lat, place.lon)

    fun forecastUrl(place: Place): String {
        val lat = String.format(Locale.US, "%.2f", place.lat)
        val lon = String.format(Locale.US, "%.2f", place.lon)
        return "https://api.open-meteo.com/v1/forecast?" +
            "latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
            "&timezone=auto&forecast_days=6"
    }

    fun placeSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en&format=json"
    }

    fun metNorwayForecastUrl(place: Place): String {
        val lat = String.format(Locale.US, "%.4f", place.lat)
        val lon = String.format(Locale.US, "%.4f", place.lon)
        return "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=$lat&lon=$lon"
    }

    fun metNorwaySunriseUrl(place: Place, dateIso: String): String {
        val lat = String.format(Locale.US, "%.4f", place.lat)
        val lon = String.format(Locale.US, "%.4f", place.lon)
        return "https://api.met.no/weatherapi/sunrise/3.0/sun?lat=$lat&lon=$lon&date=$dateIso"
    }

    fun parseOpenMeteoForecast(rawJson: String): ForecastData? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val current = root["current"] as? JsonObject ?: return null
        val daily = root["daily"] as? JsonObject ?: return null
        val times = (daily["time"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: return null
        val temp = current["temperature_2m"]?.jsonPrimitive?.doubleOrNull ?: return null
        val wmoCodes = (daily["weather_code"] as? JsonArray) ?: return null
        val maxTemps = (daily["temperature_2m_max"] as? JsonArray) ?: return null
        val minTemps = (daily["temperature_2m_min"] as? JsonArray) ?: return null
        if (times.isEmpty() || maxTemps.isEmpty() || minTemps.isEmpty()) return null

        val currentCode = current["weather_code"]?.jsonPrimitive?.intOrNull
        val (icon, label) = describeWeather(currentCode)
        val humidity = current["relative_humidity_2m"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
        val wind = current["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
        val isDay = (current["is_day"]?.jsonPrimitive?.intOrNull ?: 1) != 0

        val todayHi = maxTemps[0].jsonPrimitive.doubleOrNull?.roundToInt() ?: temp.roundToInt()
        val todayLo = minTemps[0].jsonPrimitive.doubleOrNull?.roundToInt() ?: temp.roundToInt()

        val daysList = mutableListOf<DailyForecast>()
        val count = minOf(5, times.size - 1, wmoCodes.size - 1, maxTemps.size - 1, minTemps.size - 1)
        for (k in 0 until count) {
            val idx = k + 1
            val dayIcon = describeWeather(wmoCodes[idx].jsonPrimitive.intOrNull).first
            val dHi = maxTemps[idx].jsonPrimitive.doubleOrNull?.roundToInt() ?: continue
            val dLo = minTemps[idx].jsonPrimitive.doubleOrNull?.roundToInt() ?: continue
            daysList += DailyForecast(icon = dayIcon, hi = dHi, lo = dLo, date = times[idx])
        }

        val sunrise = (daily["sunrise"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        val sunset = (daily["sunset"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        val utcOffsetSeconds = root["utc_offset_seconds"]?.jsonPrimitive?.intOrNull

        return ForecastData(
            t = temp.roundToInt(),
            c = label,
            i = icon,
            isDay = isDay,
            hi = todayHi,
            lo = todayLo,
            h = humidity,
            w = wind,
            d = daysList,
            days = times,
            sunrise = sunrise,
            sunset = sunset,
            provider = "Open-Meteo",
            utcOffsetSeconds = utcOffsetSeconds,
        )
    }

    /**
     * Converts [now] into the weather location's local time using Open-Meteo's [ForecastData.utcOffsetSeconds]
     * when available, falling back to [now] in the TV's local zone (#94).
     */
    fun locationNow(now: ZonedDateTime, forecast: ForecastData?): ZonedDateTime {
        val offsetSec = forecast?.utcOffsetSeconds ?: return now
        return runCatching { now.withZoneSameInstant(ZoneOffset.ofTotalSeconds(offsetSec)) }.getOrDefault(now)
    }

    /**
     * Determines whether it is currently daytime at the weather location without mixing
     * the TV's time zone with the location's sunrise/sunset times (#94).
     */
    fun isLocationDay(now: ZonedDateTime, forecast: ForecastData?): Boolean {
        if (forecast == null) return true
        val offsetSec = forecast.utcOffsetSeconds ?: return forecast.isDay
        val locNow = runCatching { now.withZoneSameInstant(ZoneOffset.ofTotalSeconds(offsetSec)) }.getOrNull()
            ?: return forecast.isDay
        val locDateIso = locNow.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val sun = DayPartCalculator.sunTimes(forecast.days, forecast.sunrise, forecast.sunset, locDateIso)
            ?: return forecast.isDay
        val locMins = locNow.hour * 60 + locNow.minute
        return locMins in sun.riseMinutes until sun.setMinutes
    }

    fun parseOpenMeteoPlaces(rawJson: String): List<PlaceResult> {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return emptyList()
        val results = root["results"] as? JsonArray ?: return emptyList()
        return results.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val lat = obj["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = obj["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val admin1 = obj["admin1"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val country = obj["country"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val detail = listOfNotNull(admin1, country).joinToString(", ")
            PlaceResult(name = name, detail = detail, lat = lat, lon = lon)
        }
    }

    fun parseIpApiPlace(rawJson: String): PlaceResult? {
        val obj = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val lat = obj["latitude"]?.jsonPrimitive?.doubleOrNull ?: return null
        val lon = obj["longitude"]?.jsonPrimitive?.doubleOrNull ?: return null
        val name = obj["city"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "Your area"
        val region = obj["region"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val country = obj["country_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        return PlaceResult(
            name = name,
            detail = listOfNotNull(region, country).joinToString(", "),
            lat = lat,
            lon = lon,
        )
    }

    fun describeMetNorwaySymbol(symbolCode: String?): Pair<String, String> {
        if (symbolCode.isNullOrBlank()) return "cloud" to "Cloudy"
        val base = symbolCode.lowercase(Locale.US)
            .removeSuffix("_day")
            .removeSuffix("_night")
            .removeSuffix("_polartwilight")
        return when {
            "thunder" in base -> "storm" to "Thunderstorm"
            "sleet" in base -> "snow" to "Sleet"
            "snow" in base -> "snow" to if ("heavy" in base) "Heavy snow" else if ("light" in base) "Light snow" else "Snow"
            "rain" in base || "drizzle" in base -> "rain" to when {
                "heavy" in base -> "Heavy rain"
                "light" in base -> "Light rain"
                "shower" in base -> "Showers"
                else -> "Rain"
            }
            "fog" in base -> "fog" to "Fog"
            base == "cloudy" -> "cloud" to "Overcast"
            base.startsWith("partlycloudy") || base.startsWith("fair") -> "pc" to "Partly cloudy"
            base.startsWith("clearsky") -> "sun" to "Clear"
            else -> "cloud" to "Cloudy"
        }
    }

    /**
     * Parses MET Norway Locationforecast 2.0 compact JSON (+ optional Sunrise 3.0 JSON)
     * as a keyless automatic fallback when Open-Meteo is unreachable.
     */
    fun parseMetNorwayForecast(
        locationJson: String,
        sunriseJson: String? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ForecastData? {
        val root = runCatching { json.parseToJsonElement(locationJson).jsonObject }.getOrNull() ?: return null
        val properties = root["properties"] as? JsonObject ?: return null
        val series = properties["timeseries"] as? JsonArray ?: return null
        if (series.isEmpty()) return null

        data class Sample(
            val localDateTime: ZonedDateTime,
            val dateIso: String,
            val temp: Double,
            val humidity: Double,
            val windMs: Double,
            val symbol: String?,
        )

        val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE
        val localIsoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

        val samples = series.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val timeStr = obj["time"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val instant = runCatching { Instant.parse(timeStr) }.getOrNull() ?: return@mapNotNull null
            val zdt = instant.atZone(zoneId)
            val data = obj["data"] as? JsonObject ?: return@mapNotNull null
            val details = (data["instant"] as? JsonObject)?.get("details") as? JsonObject ?: return@mapNotNull null
            val temp = details["air_temperature"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val humidity = details["relative_humidity"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val windMs = details["wind_speed"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val next1 = ((data["next_1_hours"] as? JsonObject)?.get("summary") as? JsonObject)?.get("symbol_code")?.jsonPrimitive?.contentOrNull
            val next6 = ((data["next_6_hours"] as? JsonObject)?.get("summary") as? JsonObject)?.get("symbol_code")?.jsonPrimitive?.contentOrNull
            val next12 = ((data["next_12_hours"] as? JsonObject)?.get("summary") as? JsonObject)?.get("symbol_code")?.jsonPrimitive?.contentOrNull
            Sample(
                localDateTime = zdt,
                dateIso = zdt.format(dateFmt),
                temp = temp,
                humidity = humidity,
                windMs = windMs,
                symbol = next1 ?: next6 ?: next12,
            )
        }
        if (samples.isEmpty()) return null

        val current = samples.first()
        val (currIcon, currLabel) = describeMetNorwaySymbol(current.symbol)
        val currSym = current.symbol.orEmpty().lowercase(Locale.US)
        val isDay = when {
            currSym.endsWith("_night") -> false
            currSym.endsWith("_day") -> true
            else -> current.localDateTime.hour in 6..18
        }

        val byDay = samples.groupBy { it.dateIso }
        val dayKeys = byDay.keys.sorted()
        val todaySamples = byDay[dayKeys.first()].orEmpty()
        val todayHi = todaySamples.maxOfOrNull { it.temp }?.roundToInt() ?: current.temp.roundToInt()
        val todayLo = todaySamples.minOfOrNull { it.temp }?.roundToInt() ?: current.temp.roundToInt()

        val nextDays = dayKeys.drop(1).take(5).map { d ->
            val list = byDay.getValue(d)
            val hi = list.maxOf { it.temp }.roundToInt()
            val lo = list.minOf { it.temp }.roundToInt()
            val midday = list.minByOrNull { kotlin.math.abs(it.localDateTime.hour - 13) } ?: list.first()
            DailyForecast(
                icon = describeMetNorwaySymbol(midday.symbol).first,
                hi = hi,
                lo = lo,
                date = d,
            )
        }

        val (riseIso, setIso) = parseMetNorwaySun(sunriseJson, zoneId, localIsoFmt)
        return ForecastData(
            t = current.temp.roundToInt(),
            c = currLabel,
            i = currIcon,
            isDay = isDay,
            hi = todayHi,
            lo = todayLo,
            h = current.humidity.roundToInt(),
            w = (current.windMs * 3.6).roundToInt(),
            d = nextDays,
            days = dayKeys,
            sunrise = if (riseIso != null) listOf(riseIso) else emptyList(),
            sunset = if (setIso != null) listOf(setIso) else emptyList(),
            provider = "MET Norway",
        )
    }

    private fun parseMetNorwaySun(
        sunriseJson: String?,
        zoneId: ZoneId,
        localIsoFmt: DateTimeFormatter,
    ): Pair<String?, String?> {
        if (sunriseJson.isNullOrBlank()) return null to null
        val root = runCatching { json.parseToJsonElement(sunriseJson).jsonObject }.getOrNull() ?: return null to null
        val props = root["properties"] as? JsonObject ?: return null to null
        val riseRaw = (props["sunrise"] as? JsonObject)?.get("time")?.jsonPrimitive?.contentOrNull
        val setRaw = (props["sunset"] as? JsonObject)?.get("time")?.jsonPrimitive?.contentOrNull

        fun toLocal(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                Instant.parse(raw).atZone(zoneId).format(localIsoFmt)
            }.recoverCatching {
                ZonedDateTime.parse(raw).withZoneSameInstant(zoneId).format(localIsoFmt)
            }.getOrNull()
        }
        return toLocal(riseRaw) to toLocal(setRaw)
    }

    fun needsRefresh(
        cache: WeatherCache?,
        place: Place,
        nowMs: Long,
        intervalMs: Long = WEATHER_REFRESH_MS,
    ): Boolean = cache == null || cache.key != placeKey(place) || (nowMs - cache.atMs) >= intervalMs

    fun weatherStatus(
        cache: WeatherCache?,
        failed: Boolean,
        nowMs: Long,
        h24: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): WeatherStatus {
        if (cache == null) {
            return if (failed) {
                WeatherStatus(WeatherStatusState.NONE, "Weather unavailable")
            } else {
                WeatherStatus(WeatherStatusState.LOADING, "Getting the weather…")
            }
        }
        val zdt = Instant.ofEpochMilli(cache.atMs).atZone(zoneId)
        val parts = ClockAndEdition.clockParts(zdt.hour, zdt.minute, h24)
        val whenText = "${parts.hours}:${parts.minutes}" +
            if (parts.suffix.isNotEmpty()) " ${parts.suffix.lowercase(Locale.US)}" else ""

        return when {
            nowMs - cache.atMs > WEATHER_STALE_MS -> WeatherStatus(WeatherStatusState.OLD, "Last updated $whenText")
            failed -> WeatherStatus(WeatherStatusState.OFFLINE, "Offline · updated $whenText")
            else -> WeatherStatus(WeatherStatusState.LIVE, "Updated $whenText")
        }
    }

    fun encodeCache(cache: WeatherCache): String = json.encodeToString(cache)

    fun decodeCache(rawJson: String?): WeatherCache? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<WeatherCache>(rawJson) }.getOrNull()
    }
}
