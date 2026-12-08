package io.github.ranjandas.halftone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.ranjandas.halftone.data.AppRepository
import io.github.ranjandas.halftone.data.SettingsRepository
import io.github.ranjandas.halftone.ui.HalftoneApp

class MainActivity : ComponentActivity() {
    private val settingsRepository by lazy { SettingsRepository(applicationContext) }
    private val appRepository by lazy { AppRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            HalftoneApp(
                settingsRepository = settingsRepository,
                appRepository = appRepository,
            )
        }
    }
}
