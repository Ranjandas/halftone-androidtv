package io.github.ranjandas.halftone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.ranjandas.halftone.core.CalendarCache
import io.github.ranjandas.halftone.core.CalendarLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.calendarDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "halftone_calendar_cache",
)

data class CalendarUiState(
    val cache: CalendarCache? = null,
    val busy: Boolean = false,
)

class CalendarRepository(
    private val dataStore: DataStore<Preferences>,
    private val httpClient: WeatherHttpClient = HttpUrlConnectionClient(),
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
) {
    constructor(context: Context) : this(context.applicationContext.calendarDataStore)

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    private val refreshMutex = Mutex()

    @Volatile
    private var activeUrl: String = ""

    suspend fun loadCached(url: String?) {
        val target = url?.trim().orEmpty()
        activeUrl = target
        if (target.isEmpty()) {
            _state.value = CalendarUiState(cache = null, busy = false)
            return
        }
        val raw = runCatching { dataStore.data.first()[CACHE_KEY] }.getOrNull()
        val cached = CalendarLogic.decodeCache(raw)?.takeIf { it.url == target }
        _state.value = CalendarUiState(cache = cached, busy = false)
    }

    suspend fun refreshIfNeeded(url: String?, force: Boolean = false) {
        val target = url?.trim().orEmpty()
        activeUrl = target
        if (target.isEmpty()) {
            _state.value = CalendarUiState(cache = null, busy = false)
            return
        }
        refreshMutex.withLock {
            val cur = _state.value
            val validCache = cur.cache?.takeIf { it.url == target }
            val nowMs = nowMsProvider()
            if (!force && !CalendarLogic.needsRefresh(validCache, target, nowMs)) return

            _state.value = CalendarUiState(cache = validCache, busy = true)
            try {
                val icsText = httpClient.getText(target)
                val events = CalendarLogic.parseIcs(icsText)
                if (activeUrl != target) return
                val updated = CalendarCache(
                    url = target,
                    atMs = nowMsProvider(),
                    events = events,
                )
                _state.value = CalendarUiState(cache = updated, busy = false)
                runCatching {
                    dataStore.edit { prefs ->
                        prefs[CACHE_KEY] = CalendarLogic.encodeCache(updated)
                    }
                }
            } catch (_: Throwable) {
                // Keep the last valid cached calendar line silently on transient offline/fetch failures.
                if (activeUrl == target) {
                    _state.value = CalendarUiState(cache = validCache, busy = false)
                }
            }
        }
    }

    suspend fun clearCache() {
        activeUrl = ""
        _state.value = CalendarUiState(cache = null, busy = false)
        runCatching {
            dataStore.edit { prefs -> prefs.remove(CACHE_KEY) }
        }
    }

    companion object {
        private val CACHE_KEY = stringPreferencesKey("halftone_calendar_cache_json")
    }
}
