package io.github.ranjandas.halftone.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.ProfileSettingsPatch
import io.github.ranjandas.halftone.data.AppRepository
import io.github.ranjandas.halftone.data.BackupRepository
import io.github.ranjandas.halftone.data.CalendarRepository
import io.github.ranjandas.halftone.data.SettingsRepository
import io.github.ranjandas.halftone.data.TvInputRepository
import io.github.ranjandas.halftone.data.WeatherHttpClient
import io.github.ranjandas.halftone.data.WeatherRepository
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1920dp-h1080dp-land-mdpi")
class HalftoneAppLifecycleTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `handles ON_RESUME lifecycle events cleanly without crashing or disturbing UI`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val settingsRepo = SettingsRepository(
            PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("settings.preferences_pb") },
            ),
        )
        // Use STILL motion so composeRule clock doesn't block on infinite wallpaper animation
        settingsRepo.updateStore {
            HalftoneStore(data = mapOf("you" to ProfileSettingsPatch(motion = "still")))
        }
        val fakeHttp = object : WeatherHttpClient {
            override suspend fun getText(url: String, headers: Map<String, String>): String = "{}"
        }
        val weatherRepo = WeatherRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("weather.preferences_pb") },
            ),
            httpClient = fakeHttp,
        )
        val calendarRepo = CalendarRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("calendar.preferences_pb") },
            ),
            httpClient = fakeHttp,
        )
        val appRepo = AppRepository(context)
        val tvInputRepo = TvInputRepository(context)
        val backupRepo = BackupRepository(context, httpClient = fakeHttp)
        val fakeOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.STARTED
            }
            override val lifecycle: Lifecycle get() = registry
        }

        // HalftoneApp runs a periodic 1s clock ticker; control clock manually in test
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides fakeOwner) {
                HalftoneApp(
                    settingsRepository = settingsRepo,
                    appRepository = appRepo,
                    weatherRepository = weatherRepo,
                    calendarRepository = calendarRepo,
                    tvInputRepository = tvInputRepo,
                    backupRepository = backupRepo,
                    rendererOverride = WallpaperRendererKind.HARDWARE_CANVAS,
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.runOnIdle {
            fakeOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.runOnIdle {
            fakeOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            fakeOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.onNodeWithTag("settings_tile").assertExists()
        composeRule.onNodeWithText("Apps").assertExists()
    }

    @Test
    fun `pressing Back on Home with backStartsAmbient disabled is consumed and never finishes Activity`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val settingsRepo = SettingsRepository(
            PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("settings_back.preferences_pb") },
            ),
        )
        settingsRepo.updateStore {
            HalftoneStore(data = mapOf("you" to ProfileSettingsPatch(motion = "still", backStartsAmbient = false)))
        }
        val fakeHttp = object : WeatherHttpClient {
            override suspend fun getText(url: String, headers: Map<String, String>): String = "{}"
        }
        val weatherRepo = WeatherRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("weather_back.preferences_pb") },
            ),
            httpClient = fakeHttp,
        )
        val calendarRepo = CalendarRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("calendar_back.preferences_pb") },
            ),
            httpClient = fakeHttp,
        )
        val appRepo = AppRepository(context)
        val tvInputRepo = TvInputRepository(context)
        val backupRepo = BackupRepository(context, httpClient = fakeHttp)
        var fallbackFinishCalled = false
        val backDispatcher = androidx.activity.OnBackPressedDispatcher {
            fallbackFinishCalled = true
        }
        val backOwner = object : androidx.activity.OnBackPressedDispatcherOwner {
            val registry = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
            override val lifecycle: Lifecycle get() = registry
            override val onBackPressedDispatcher: androidx.activity.OnBackPressedDispatcher get() = backDispatcher
        }

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                androidx.activity.compose.LocalOnBackPressedDispatcherOwner provides backOwner,
            ) {
                HalftoneApp(
                    settingsRepository = settingsRepo,
                    appRepository = appRepo,
                    weatherRepository = weatherRepo,
                    calendarRepository = calendarRepo,
                    tvInputRepository = tvInputRepo,
                    backupRepository = backupRepo,
                    rendererOverride = WallpaperRendererKind.HARDWARE_CANVAS,
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.runOnIdle {
            backDispatcher.onBackPressed()
        }
        composeRule.mainClock.advanceTimeBy(200L)
        org.junit.Assert.assertFalse(
            "Expected Back on Home to be consumed without invoking Activity fallback finish()",
            fallbackFinishCalled,
        )
        composeRule.onNodeWithTag("settings_tile").assertExists()
    }
}
