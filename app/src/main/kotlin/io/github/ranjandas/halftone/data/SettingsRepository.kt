package io.github.ranjandas.halftone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.ranjandas.halftone.core.AddedApp
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.ProfileSettings
import io.github.ranjandas.halftone.core.SettingsLogic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.halftoneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "halftone_settings",
)

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.halftoneDataStore)

    val storeFlow: Flow<HalftoneStore> = dataStore.data.map { prefs ->
        SettingsLogic.decodeStoreOrFresh(prefs[STORE_JSON_KEY])
    }

    suspend fun updateStore(transform: (HalftoneStore) -> HalftoneStore) {
        dataStore.edit { prefs ->
            val current = SettingsLogic.decodeStoreOrFresh(prefs[STORE_JSON_KEY])
            val next = SettingsLogic.normalizeStore(transform(current))
            prefs[STORE_JSON_KEY] = SettingsLogic.encodeStore(next)
        }
    }

    suspend fun updateCurrentProfileSettings(
        defaultOrder: List<String>,
        defaultAdded: List<AddedApp>,
        allInstalledApps: List<String> = emptyList(),
        transform: (ProfileSettings) -> ProfileSettings,
    ) {
        updateStore { store ->
            val profile = store.profiles.firstOrNull { it.id == store.cur } ?: store.profiles.first()
            val defaults = SettingsLogic.defaultProfileSettings(
                isKids = profile.kids,
                defaultOrder = defaultOrder,
                defaultAdded = defaultAdded,
            )
            val current = SettingsLogic.mergeSettings(
                defaults = defaults,
                patch = store.data[store.cur],
                knownBuiltInApps = defaultOrder,
                allInstalledApps = allInstalledApps,
            )
            val updated = transform(current)
            val diff = SettingsLogic.settingsDiff(defaults, updated)
            val nextData = store.data.toMutableMap()
            if (diff == io.github.ranjandas.halftone.core.ProfileSettingsPatch()) {
                nextData.remove(store.cur)
            } else {
                nextData[store.cur] = diff
            }
            store.copy(data = nextData)
        }
    }

    suspend fun resetCurrentProfile() {
        updateStore { store ->
            val nextData = store.data.toMutableMap().apply { remove(store.cur) }
            store.copy(data = nextData)
        }
    }

    companion object {
        private val STORE_JSON_KEY = stringPreferencesKey("halftone_store_json")

        fun effectiveSettings(
            store: HalftoneStore,
            defaultOrder: List<String>,
            defaultAdded: List<AddedApp>,
            allInstalledApps: List<String> = emptyList(),
        ): ProfileSettings {
            val profile = store.profiles.firstOrNull { it.id == store.cur } ?: store.profiles.first()
            val defaults = SettingsLogic.defaultProfileSettings(
                isKids = profile.kids,
                defaultOrder = defaultOrder,
                defaultAdded = defaultAdded,
            )
            return SettingsLogic.mergeSettings(
                defaults = defaults,
                patch = store.data[store.cur],
                knownBuiltInApps = defaultOrder,
                allInstalledApps = allInstalledApps,
            )
        }
    }
}
