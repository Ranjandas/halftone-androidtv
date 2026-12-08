package io.github.ranjandas.halftone.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import io.github.ranjandas.halftone.core.AddedApp
import io.github.ranjandas.halftone.core.IconHalftone
import io.github.ranjandas.halftone.core.InitialAppsResult
import io.github.ranjandas.halftone.core.InstalledAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AndroidAppEntry(
    val packageName: String,
    val label: String,
    val isLeanback: Boolean,
    val iconDrawable: Drawable?,
) {
    fun toCoreInfo(): InstalledAppInfo = InstalledAppInfo(
        packageName = packageName,
        label = label,
        isLeanback = isLeanback,
    )
}

class AppRepository(private val context: Context) {
    private val packageManager: PackageManager = context.packageManager
    private val _installedApps = MutableStateFlow(queryInstalledApps())
    val installedApps: StateFlow<List<AndroidAppEntry>> = _installedApps.asStateFlow()

    private var receiverRegistered = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refresh()
        }
    }

    fun startWatching() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            packageReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        receiverRegistered = true
        refresh()
    }

    fun stopWatching() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(packageReceiver) }
        receiverRegistered = false
    }

    fun refresh() {
        _installedApps.value = queryInstalledApps()
    }

    fun computeInitialApps(apps: List<AndroidAppEntry> = _installedApps.value): InitialAppsResult =
        IconHalftone.buildInitialAppOrder(apps.map { it.toCoreInfo() })

    fun resolveAppEntry(
        tileName: String,
        addedApps: List<AddedApp>,
        apps: List<AndroidAppEntry> = _installedApps.value,
    ): AndroidAppEntry? {
        val addedPkg = addedApps.firstOrNull { it.name == tileName }?.id
        if (addedPkg != null) {
            apps.firstOrNull { it.packageName == addedPkg }?.let { return it }
        }
        val matchedPkg = IconHalftone.findInstalledApp(tileName, apps.map { it.toCoreInfo() })
        return matchedPkg?.let { pkg -> apps.firstOrNull { it.packageName == pkg } }
    }

    fun launchApp(packageName: String): Boolean {
        val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private fun queryInstalledApps(): List<AndroidAppEntry> {
        val selfPkg = context.packageName
        val leanbackActivities = queryActivities(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val standardActivities = queryActivities(Intent.CATEGORY_LAUNCHER)

        val entriesByPkg = linkedMapOf<String, AndroidAppEntry>()

        fun addEntries(list: List<ResolveInfo>, isLeanback: Boolean) {
            for (info in list) {
                val ai = info.activityInfo ?: continue
                val pkg = ai.packageName ?: continue
                if (pkg == selfPkg || pkg == "io.github.ranjandas.halftone" || pkg == "io.github.ranjandas.halftone.debug") {
                    continue
                }
                val existing = entriesByPkg[pkg]
                if (existing != null) {
                    if (isLeanback && !existing.isLeanback) {
                        entriesByPkg[pkg] = existing.copy(isLeanback = true)
                    }
                    continue
                }
                val rawLabel = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                val label = IconHalftone.shortAppName(rawLabel).ifEmpty { pkg }
                val icon = loadBestSquareIcon(info, pkg)
                entriesByPkg[pkg] = AndroidAppEntry(
                    packageName = pkg,
                    label = label,
                    isLeanback = isLeanback,
                    iconDrawable = icon,
                )
            }
        }

        addEntries(leanbackActivities, isLeanback = true)
        addEntries(standardActivities, isLeanback = false)

        return entriesByPkg.values.sortedWith(
            compareByDescending<AndroidAppEntry> { it.isLeanback }.thenBy { it.label.lowercase() },
        )
    }

    private fun loadBestSquareIcon(info: ResolveInfo, pkg: String): Drawable? {
        val appIcon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()
        val actIcon = runCatching { info.loadIcon(packageManager) }.getOrNull()
        if (appIcon == null) return actIcon
        if (actIcon == null) return appIcon
        val actW = actIcon.intrinsicWidth
        val actH = actIcon.intrinsicHeight
        val isWideBanner = actW > 0 && actH > 0 && actW > actH * 1.25f
        return if (isWideBanner || appIcon is AdaptiveIconDrawable) appIcon else actIcon
    }

    @Suppress("DEPRECATION")
    private fun queryActivities(category: String): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
        return runCatching {
            packageManager.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())
    }
}
