package io.github.ranjandas.halftone.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.KeyEvent

/**
 * Pure decision logic for the optional Accessibility Home-button takeover on Google TV /
 * Android TV devices that hide the standard Default Home launcher picker.
 */
object HomeTakeoverPolicy {

    const val DEBOUNCE_MS: Long = 450L
    const val DEFAULT_STOCK_PAUSE_MS: Long = 15_000L

    /**
     * Known stock Android TV / Google TV home launcher packages.
     */
    val STOCK_TV_LAUNCHERS: Set<String> = setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        "com.amazon.tv.launcher",
        "com.sony.dtv.homelauncher",
        "com.tcl.tv.launcher",
        "com.mitv.tvhome",
    )

    enum class KeyAction {
        /** Do not touch the event; let Android handle it normally. */
        PASS_THROUGH,
        /** Consume the event without relaunching (e.g. matching ACTION_UP after ACTION_DOWN). */
        CONSUME_ONLY,
        /** Consume the event and bring Halftone's MainActivity to the foreground. */
        LAUNCH_HALFTONE,
    }

    fun evaluateKeyEvent(
        keyCode: Int,
        action: Int,
        overrideEnabled: Boolean,
        pausedUntilMs: Long,
        nowMs: Long,
        lastLaunchMs: Long,
    ): KeyAction {
        if (keyCode != KeyEvent.KEYCODE_HOME) return KeyAction.PASS_THROUGH
        if (!overrideEnabled) return KeyAction.PASS_THROUGH
        if (nowMs < pausedUntilMs) return KeyAction.PASS_THROUGH

        return when (action) {
            KeyEvent.ACTION_DOWN -> {
                if (nowMs - lastLaunchMs >= DEBOUNCE_MS) {
                    KeyAction.LAUNCH_HALFTONE
                } else {
                    KeyAction.CONSUME_ONLY
                }
            }
            KeyEvent.ACTION_UP -> KeyAction.CONSUME_ONLY
            else -> KeyAction.PASS_THROUGH
        }
    }

    fun shouldTakeOverWindow(
        packageName: String?,
        ownPackageName: String,
        overrideEnabled: Boolean,
        pausedUntilMs: Long,
        nowMs: Long,
        lastLaunchMs: Long,
    ): Boolean {
        if (!overrideEnabled) return false
        if (packageName.isNullOrBlank() || packageName == ownPackageName) return false
        if (nowMs < pausedUntilMs) return false
        if (nowMs - lastLaunchMs < DEBOUNCE_MS) return false
        return packageName in STOCK_TV_LAUNCHERS
    }

    fun isServiceListedInEnabledSetting(
        enabledServices: String?,
        packageName: String,
        serviceClassName: String,
    ): Boolean {
        if (enabledServices.isNullOrBlank()) return false
        val fullName = "$packageName/$serviceClassName"
        val shortName = if (serviceClassName.startsWith(packageName)) {
            "$packageName/${serviceClassName.removePrefix(packageName)}"
        } else {
            fullName
        }
        return enabledServices
            .split(':')
            .map { it.trim() }
            .any { it.equals(fullName, ignoreCase = true) || it.equals(shortName, ignoreCase = true) }
    }
}

/**
 * Synchronous SharedPreferences backing store for Accessibility Home-button takeover,
 * readable directly inside [HalftoneHomeAccessibilityService] without async latency.
 */
object HomeTakeoverPreferences {

    private const val PREFS_NAME = "halftone_home_takeover"
    private const val KEY_OVERRIDE_ENABLED = "override_enabled"
    private const val KEY_PAUSED_UNTIL_MS = "paused_until_ms"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isOverrideEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERRIDE_ENABLED, true)

    fun setOverrideEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_OVERRIDE_ENABLED, enabled)
            .apply()
    }

    fun pausedUntilMs(context: Context): Long =
        prefs(context).getLong(KEY_PAUSED_UNTIL_MS, 0L)

    fun pauseForStockLauncher(
        context: Context,
        durationMs: Long = HomeTakeoverPolicy.DEFAULT_STOCK_PAUSE_MS,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        prefs(context).edit()
            .putLong(KEY_PAUSED_UNTIL_MS, nowMs + durationMs)
            .apply()
    }

    fun clearPause(context: Context) {
        prefs(context).edit()
            .remove(KEY_PAUSED_UNTIL_MS)
            .apply()
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull()
        val component = ComponentName(context, HalftoneHomeAccessibilityService::class.java)
        return HomeTakeoverPolicy.isServiceListedInEnabledSetting(
            enabledServices = enabledServices,
            packageName = component.packageName,
            serviceClassName = component.className,
        )
    }

    @Suppress("DEPRECATION")
    fun findStockLauncherIntent(context: Context): Intent? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val candidates = runCatching {
            context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
            .mapNotNull { it.activityInfo }
            .filter { it.packageName != context.packageName }

        val chosen = candidates.firstOrNull { it.packageName in HomeTakeoverPolicy.STOCK_TV_LAUNCHERS }
            ?: candidates.firstOrNull()
            ?: return null

        return Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setComponent(ComponentName(chosen.packageName, chosen.name))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
