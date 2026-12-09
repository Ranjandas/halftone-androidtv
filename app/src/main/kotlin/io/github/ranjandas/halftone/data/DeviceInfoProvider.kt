package io.github.ranjandas.halftone.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import io.github.ranjandas.halftone.BuildConfig
import io.github.ranjandas.halftone.home.HomeTakeoverPreferences
import io.github.ranjandas.halftone.ui.wallpaper.WallpaperRendererKind
import kotlin.math.roundToInt

data class AppAboutInfo(
    val versionName: String,
    val versionCode: Int,
    val buildDate: String,
    val buildTimestamp: String,
    val gitSha: String,
    val buildType: String,
    val isDefaultHomeLauncher: Boolean,
    val deviceModel: String,
    val androidVersion: String,
    val apiLevel: Int,
    val displayResolution: String,
    val refreshRateHz: Int,
    val rendererKind: WallpaperRendererKind,
    val repoUrl: String,
    val guideUrl: String,
    val isAccessibilityHomeEnabled: Boolean = false,
)

object DeviceInfoProvider {

    fun collect(context: Context): AppAboutInfo {
        val dm = context.resources.displayMetrics
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val refreshRateHz = (display?.refreshRate ?: 60f).roundToInt().coerceAtLeast(1)

        val widthPx = dm.widthPixels.coerceAtLeast(0)
        val heightPx = dm.heightPixels.coerceAtLeast(0)
        val resolution = if (widthPx > 0 && heightPx > 0) "${widthPx}×${heightPx}" else "Unknown"

        val mfr = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceModel = when {
            mfr.isEmpty() -> model.ifEmpty { "Android TV" }
            model.startsWith(mfr, ignoreCase = true) -> model
            else -> "$mfr $model"
        }

        return AppAboutInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildDate = BuildConfig.BUILD_DATE,
            buildTimestamp = BuildConfig.BUILD_TIMESTAMP,
            gitSha = BuildConfig.GIT_SHA,
            buildType = if (BuildConfig.DEBUG) "Debug" else "Release",
            isDefaultHomeLauncher = isDefaultHomeLauncher(context),
            deviceModel = deviceModel,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            displayResolution = resolution,
            refreshRateHz = refreshRateHz,
            rendererKind = WallpaperRendererKind.forSdk(),
            repoUrl = BuildConfig.REPO_URL,
            guideUrl = BuildConfig.GUIDE_URL,
            isAccessibilityHomeEnabled = HomeTakeoverPreferences.isAccessibilityServiceEnabled(context),
        )
    }

    @Suppress("DEPRECATION")
    fun isDefaultHomeLauncher(context: Context): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun openHomeSettings(context: Context): Boolean {
        val homeIntent = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(homeIntent) }.isSuccess) return true
        return openDeviceSettings(context)
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
        return openDeviceSettings(context)
    }

    fun openStockLauncher(context: Context): Boolean {
        val stockIntent = HomeTakeoverPreferences.findStockLauncherIntent(context) ?: return false
        HomeTakeoverPreferences.pauseForStockLauncher(context)
        return runCatching {
            context.startActivity(stockIntent)
            true
        }.getOrDefault(false)
    }

    fun openDeviceSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openDreamSettings(context: Context): Boolean {
        val dreamIntent = Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(dreamIntent) }.isSuccess) return true
        return openDeviceSettings(context)
    }
}
