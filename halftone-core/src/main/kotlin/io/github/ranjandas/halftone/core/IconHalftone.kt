package io.github.ranjandas.halftone.core

import java.text.Normalizer
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class StarterAppSpec(
    val name: String,
    val iconKey: String,
    val knownPackages: List<String>,
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isLeanback: Boolean = true,
)

data class InitialAppsResult(
    val order: List<String>,
    val added: List<AddedApp>,
)

object IconHalftone {
    val STARTER_APPS: List<StarterAppSpec> = listOf(
        StarterAppSpec(
            name = "Live TV",
            iconKey = "tv",
            knownPackages = listOf(
                "com.google.android.tv",
                "com.android.tv",
                "com.mediatek.wwtv.tvcenter",
                "com.sony.dtv.tvx",
                "com.tcl.tv",
            ),
        ),
        StarterAppSpec(
            name = "YouTube",
            iconKey = "play",
            knownPackages = listOf(
                "com.google.android.youtube.tv",
                "com.google.android.youtube.tvmusic",
            ),
        ),
        StarterAppSpec(
            name = "Netflix",
            iconKey = "film",
            knownPackages = listOf("com.netflix.ninja"),
        ),
        StarterAppSpec(
            name = "Prime Video",
            iconKey = "film",
            knownPackages = listOf("com.amazon.amazonvideo.livingroom"),
        ),
        StarterAppSpec(
            name = "Disney+",
            iconKey = "star",
            knownPackages = listOf("com.disney.disneyplus"),
        ),
        StarterAppSpec(
            name = "Plex",
            iconKey = "grid",
            knownPackages = listOf("com.plexapp.android"),
        ),
        StarterAppSpec(
            name = "Spotify",
            iconKey = "music",
            knownPackages = listOf("com.spotify.tv.android", "com.spotify.music"),
        ),
        StarterAppSpec(
            name = "Browser",
            iconKey = "globe",
            knownPackages = listOf(
                "com.tcl.browser",
                "com.opera.browser.tv",
                "com.seraphic.openinet.pre",
                "com.android.chrome",
                "org.mozilla.tv.firefox",
            ),
        ),
    )

    val STARTER_NAMES: List<String> = STARTER_APPS.map { it.name }
    private val STARTER_ICON_BY_NAME: Map<String, String> = STARTER_APPS.associate { it.name to it.iconKey }

    fun starterIconKey(name: String): String? = STARTER_ICON_BY_NAME[name]

    fun normaliseName(name: String?): String =
        (name ?: "")
            .lowercase()
            .replace("+", "plus")
            .replace(Regex("[^a-z0-9]"), "")

    private val NAME_SPLIT_REGEX = Regex("""\s+[-–:|]\s+""")

    fun shortAppName(name: String?): String {
        val nfkc = Normalizer.normalize(name ?: "", Normalizer.Form.NFKC)
        return nfkc.split(NAME_SPLIT_REGEX, limit = 2)[0].trim().take(24)
    }

    fun appInitials(name: String?): String {
        val nfkc = Normalizer.normalize(name ?: "", Normalizer.Form.NFKC)
        val words = nfkc.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return "?"
        return if (words.size == 1) {
            words[0][0].uppercaseChar().toString()
        } else {
            "${words[0][0].uppercaseChar()}${words[1][0].lowercaseChar()}"
        }
    }

    /**
     * Find the installed Android package name for a starter tile name.
     * Matches known Android TV package IDs first, then exact normalized label, then shortest substring match.
     */
    fun findInstalledApp(tileName: String, apps: List<InstalledAppInfo>?): String? {
        val want = normaliseName(tileName)
        if (want.isEmpty() || apps.isNullOrEmpty()) return null
        val byPkg = apps.associateBy { it.packageName }
        val starter = STARTER_APPS.firstOrNull { normaliseName(it.name) == want }
        if (starter != null) {
            val known = starter.knownPackages.firstOrNull { it in byPkg }
            if (known != null) return known
        }
        val exact = apps.firstOrNull { normaliseName(it.label) == want }
        if (exact != null) return exact.packageName
        return apps
            .filter { normaliseName(it.label).contains(want) }
            .minByOrNull { normaliseName(it.label).length }
            ?.packageName
    }

    /**
     * Build the initial Apps row order on Android TV:
     * picks whichever of Halftone's 8 starter apps are installed, and backfills up to [targetMax]
     * from other installed TV apps if fewer than [minStartersBeforeBackfill] starter apps are found.
     */
    fun buildInitialAppOrder(
        installedApps: List<InstalledAppInfo>,
        minStartersBeforeBackfill: Int = 4,
        targetMax: Int = 8,
    ): InitialAppsResult {
        val matchedOrder = mutableListOf<String>()
        val matchedPackages = mutableSetOf<String>()

        for (spec in STARTER_APPS) {
            val pkg = findInstalledApp(spec.name, installedApps)
            if (pkg != null && pkg !in matchedPackages) {
                matchedOrder += spec.name
                matchedPackages += pkg
            }
        }

        val added = mutableListOf<AddedApp>()
        if (matchedOrder.size < minStartersBeforeBackfill) {
            val candidates = installedApps
                .filter { it.packageName !in matchedPackages }
                .sortedWith(compareByDescending<InstalledAppInfo> { it.isLeanback }.thenBy { it.label.lowercase() })
            val seenNames = matchedOrder.map(::normaliseName).toMutableSet()
            for (app in candidates) {
                if (matchedOrder.size >= targetMax) break
                val shortName = shortAppName(app.label).ifEmpty { app.packageName }
                val norm = normaliseName(shortName)
                if (norm.isEmpty() || norm in seenNames) continue
                seenNames += norm
                matchedPackages += app.packageName
                matchedOrder += shortName
                if (shortName !in STARTER_NAMES) {
                    added += AddedApp(id = app.packageName, name = shortName)
                }
            }
        }

        return InitialAppsResult(order = matchedOrder, added = added)
    }

    /**
     * Apps in [catalog] not yet on [onRow] (whether visible or hidden).
     */
    fun addableApps(
        catalog: List<InstalledAppInfo>,
        onRow: List<String>,
        resolvePackageForName: (String) -> String?,
    ): List<InstalledAppInfo> {
        val takenIds = onRow.mapNotNull(resolvePackageForName).toSet()
        val takenNames = onRow.map(::normaliseName).toSet()
        return catalog.filter { it.packageName !in takenIds && normaliseName(it.label) !in takenNames }
    }

    /**
     * How much ink each cell of a logo needs, 0f..1f, from RGBA byte pixels (`size x size`).
     * Edge pixels define the logo's plate so only the mark is printed in dots.
     */
    fun iconDarkness(rgbaPixels: ByteArray, size: Int, cell: Int): FloatArray {
        val n = floor(size.toDouble() / cell).toInt()
        if (n <= 0 || rgbaPixels.size < size * size * 4) return FloatArray(max(0, n * n))

        var r = 0.0
        var g = 0.0
        var b = 0.0
        var a = 0.0
        var edges = 0
        for (k in 0 until size) {
            val coords = arrayOf(k to 0, k to (size - 1), 0 to k, (size - 1) to k)
            for ((x, y) in coords) {
                val i = (y * size + x) * 4
                val al = (rgbaPixels[i + 3].toInt() and 0xFF) / 255.0
                r += (rgbaPixels[i].toInt() and 0xFF) * al
                g += (rgbaPixels[i + 1].toInt() and 0xFF) * al
                b += (rgbaPixels[i + 2].toInt() and 0xFF) * al
                a += al
                edges++
            }
        }
        val plate = if (edges > 0 && a / edges > 0.5) {
            doubleArrayOf(r / a, g / a, b / a)
        } else {
            null
        }

        fun inkAt(i: Int): Double {
            val al = (rgbaPixels[i + 3].toInt() and 0xFF) / 255.0
            if (plate == null) return al
            val pr = (rgbaPixels[i].toInt() and 0xFF) - plate[0]
            val pg = (rgbaPixels[i + 1].toInt() and 0xFF) - plate[1]
            val pb = (rgbaPixels[i + 2].toInt() and 0xFF) - plate[2]
            val d = hypot(hypot(pr, pg), pb) / 255.0
            return min(1.0, d * 1.6) * al
        }

        return computeDarknessGrid(size, cell, n, ::inkAt)
    }

    /**
     * Convenience overload for Android ARGB `IntArray` bitmaps (`0xAARRGGBB`).
     */
    fun iconDarknessFromArgb(argbPixels: IntArray, size: Int, cell: Int): FloatArray {
        val rgba = ByteArray(size * size * 4)
        for (i in 0 until min(argbPixels.size, size * size)) {
            val px = argbPixels[i]
            val base = i * 4
            rgba[base] = ((px ushr 16) and 0xFF).toByte()
            rgba[base + 1] = ((px ushr 8) and 0xFF).toByte()
            rgba[base + 2] = (px and 0xFF).toByte()
            rgba[base + 3] = ((px ushr 24) and 0xFF).toByte()
        }
        return iconDarkness(rgba, size, cell)
    }

    private fun computeDarknessGrid(size: Int, cell: Int, n: Int, inkAt: (Int) -> Double): FloatArray {
        val out = FloatArray(n * n)
        var peak = 0f
        for (cy in 0 until n) {
            for (cx in 0 until n) {
                var sum = 0.0
                for (y in 0 until cell) {
                    for (x in 0 until cell) {
                        val idx = ((cy * cell + y) * size + cx * cell + x) * 4
                        sum += inkAt(idx)
                    }
                }
                val v = max(0.0, min(1.0, sum / (cell * cell))).toFloat()
                out[cy * n + cx] = v
                if (v > peak) peak = v
            }
        }
        if (peak > 0f) {
            for (i in out.indices) {
                out[i] = (out[i] / peak).toDouble().pow(0.6).toFloat()
            }
        }
        return out
    }
}
