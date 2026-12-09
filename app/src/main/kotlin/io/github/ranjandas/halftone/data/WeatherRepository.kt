package io.github.ranjandas.halftone.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.ranjandas.halftone.BuildConfig
import io.github.ranjandas.halftone.core.ForecastData
import io.github.ranjandas.halftone.core.Place
import io.github.ranjandas.halftone.core.PlaceResult
import io.github.ranjandas.halftone.core.WeatherCache
import io.github.ranjandas.halftone.core.WeatherModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "halftone_weather_cache",
)

interface WeatherHttpClient {
    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String
}

class HttpUrlConnectionClient(
    private val timeoutMs: Int = 15_000,
) : WeatherHttpClient {
    override suspend fun getText(url: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json, text/calendar, text/plain")
                setRequestProperty(
                    "User-Agent",
                    "HalftoneAndroidTV/${BuildConfig.VERSION_NAME} (${BuildConfig.REPO_URL})",
                )
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IOException("HTTP $code")
                }
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
}

interface WeatherProvider {
    suspend fun fetchForecast(place: Place): ForecastData
}

class OpenMeteoWeatherProvider(
    private val http: WeatherHttpClient,
) : WeatherProvider {
    override suspend fun fetchForecast(place: Place): ForecastData {
        val raw = http.getText(WeatherModel.forecastUrl(place))
        return WeatherModel.parseOpenMeteoForecast(raw)
            ?: throw IOException("Unexpected Open-Meteo response")
    }
}

class MetNorwayWeatherProvider(
    private val http: WeatherHttpClient,
) : WeatherProvider {
    override suspend fun fetchForecast(place: Place): ForecastData {
        val headers = mapOf(
            "User-Agent" to "HalftoneAndroidTV/${BuildConfig.VERSION_NAME} (${BuildConfig.REPO_URL})",
        )
        val locationJson = http.getText(WeatherModel.metNorwayForecastUrl(place), headers)
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val sunriseJson = runCatching {
            http.getText(WeatherModel.metNorwaySunriseUrl(place, today), headers)
        }.getOrNull()
        return WeatherModel.parseMetNorwayForecast(locationJson, sunriseJson)
            ?: throw IOException("Unexpected MET Norway response")
    }
}

data class WeatherUiState(
    val cache: WeatherCache? = null,
    val failed: Boolean = false,
    val busy: Boolean = false,
)

class WeatherRepository(
    private val dataStore: DataStore<Preferences>,
    private val httpClient: WeatherHttpClient = HttpUrlConnectionClient(),
    private val primaryProvider: WeatherProvider = OpenMeteoWeatherProvider(httpClient),
    private val fallbackProvider: WeatherProvider = MetNorwayWeatherProvider(httpClient),
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
) {
    constructor(context: Context) : this(context.applicationContext.weatherDataStore)

    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    @Volatile
    private var activePlaceKey: String = ""

    @Volatile
    private var lastTriedMs: Long = 0L

    @Volatile
    private var consecutiveFailures: Int = 0

    @Volatile
    private var pendingForceRefresh: Boolean = false

    fun nextRetryDelayMs(): Long = if (_state.value.failed) {
        retryBackoffMs(consecutiveFailures)
    } else {
        NORMAL_POLL_MS
    }

    suspend fun loadCached(place: Place) {
        activePlaceKey = WeatherModel.placeKey(place)
        val raw = runCatching { dataStore.data.first()[CACHE_KEY] }.getOrNull()
        val cached = WeatherModel.decodeCache(raw)?.takeIf { it.key == activePlaceKey }
        _state.value = WeatherUiState(cache = cached, failed = false, busy = false)
    }

    suspend fun refreshIfNeeded(place: Place, force: Boolean = false) {
        val targetKey = WeatherModel.placeKey(place)
        activePlaceKey = targetKey
        val cur = _state.value
        val validCache = cur.cache?.takeIf { it.key == targetKey }
        val nowMs = nowMsProvider()

        if (cur.busy) {
            if (force) pendingForceRefresh = true
            return
        }
        if (!force && !WeatherModel.needsRefresh(validCache, place, nowMs)) return
        if (!force && cur.failed && nowMs - lastTriedMs < retryBackoffMs(consecutiveFailures)) return

        pendingForceRefresh = false
        _state.value = cur.copy(cache = validCache, busy = true)
        lastTriedMs = nowMs

        try {
            val data = runCatching { primaryProvider.fetchForecast(place) }
                .recoverCatching { fallbackProvider.fetchForecast(place) }
                .getOrThrow()

            if (activePlaceKey != targetKey) return

            consecutiveFailures = 0
            pendingForceRefresh = false
            val newCache = WeatherCache(key = targetKey, atMs = nowMsProvider(), data = data)
            _state.value = WeatherUiState(cache = newCache, failed = false, busy = false)
            runCatching {
                dataStore.edit { prefs ->
                    prefs[CACHE_KEY] = WeatherModel.encodeCache(newCache)
                }
            }
        } catch (_: Throwable) {
            if (activePlaceKey != targetKey) return
            consecutiveFailures++
            val retryNow = pendingForceRefresh
            pendingForceRefresh = false
            _state.value = WeatherUiState(cache = validCache, failed = true, busy = false)
            if (retryNow) {
                refreshIfNeeded(place, force = true)
            }
        }
    }

    suspend fun clearForPlaceChange(newPlace: Place) {
        activePlaceKey = WeatherModel.placeKey(newPlace)
        lastTriedMs = 0L
        consecutiveFailures = 0
        pendingForceRefresh = false
        _state.value = WeatherUiState(cache = null, failed = false, busy = false)
        runCatching {
            dataStore.edit { it.remove(CACHE_KEY) }
        }
    }

    suspend fun searchPlaces(query: String): List<PlaceResult> {
        val raw = httpClient.getText(WeatherModel.placeSearchUrl(query))
        return WeatherModel.parseOpenMeteoPlaces(raw)
    }

    suspend fun detectPlace(): PlaceResult {
        val raw = httpClient.getText("https://ipapi.co/json/")
        return WeatherModel.parseIpApiPlace(raw) ?: throw IOException("No location")
    }

    fun registerConnectivityCallback(
        context: Context,
        onOnline: () -> Unit,
    ): () -> Unit {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onOnline()
            }
        }
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
            true
        }.getOrDefault(false)
        return {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }

    companion object {
        const val WX_RETRY_MS: Long = 5_000L
        private const val NORMAL_POLL_MS: Long = 60_000L
        private val CACHE_KEY = stringPreferencesKey("halftone_weather_cache_json")

        internal fun retryBackoffMs(failures: Int): Long = when {
            failures <= 1 -> 5_000L
            failures == 2 -> 15_000L
            else -> 60_000L
        }
    }
}
