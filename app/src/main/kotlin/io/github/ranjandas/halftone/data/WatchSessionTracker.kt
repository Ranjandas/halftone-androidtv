package io.github.ranjandas.halftone.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock

/**
 * Tracks the current continuous TV watching session across app launches and Activity recreations.
 *
 * Unlike an in-memory tick timer, this persists monotonic [SystemClock.elapsedRealtime] timestamps
 * in [SharedPreferences] so watching videos in YouTube/Netflix for hours never resets "Watching for"
 * when returning to Halftone.
 *
 * A session resets only when:
 * - The TV screen turns off (`ACTION_SCREEN_OFF` -> `ACTION_SCREEN_ON`) for more than [resetGapMs],
 * - The device enters deep sleep for more than [resetGapMs] (detected via `elapsedRealtime - uptimeMillis`),
 * - The device reboots (`elapsedRealtime < savedStartElapsed`), or
 * - [reset] is explicitly called (e.g., waking from Ambient mode).
 */
class WatchSessionTracker(
    context: Context,
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() },
    private val uptimeProvider: () -> Long = { SystemClock.uptimeMillis() },
    private val resetGapMs: Long = DEFAULT_RESET_GAP_MS,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Synchronizes persisted session state with current monotonic clocks and returns the current
     * session start timestamp in [SystemClock.elapsedRealtime] milliseconds.
     */
    fun syncAndGetStartElapsedMs(): Long {
        val nowElapsed = elapsedRealtimeProvider()
        val nowUptime = uptimeProvider()

        val savedStart = prefs.getLong(KEY_START_ELAPSED, UNSET)
        val savedLastElapsed = prefs.getLong(KEY_LAST_ELAPSED, UNSET)
        val savedLastUptime = prefs.getLong(KEY_LAST_UPTIME, UNSET)
        val savedScreenOff = prefs.getLong(KEY_SCREEN_OFF_ELAPSED, UNSET)

        val rebooted = savedStart == UNSET || nowElapsed < savedStart ||
            (savedLastElapsed != UNSET && nowElapsed < savedLastElapsed) ||
            (savedLastUptime != UNSET && nowUptime < savedLastUptime)

        val screenOffGapMs = if (savedScreenOff != UNSET && nowElapsed >= savedScreenOff) {
            nowElapsed - savedScreenOff
        } else {
            0L
        }

        val deepSleepGapMs = if (!rebooted && savedLastElapsed != UNSET && savedLastUptime != UNSET) {
            ((nowElapsed - savedLastElapsed) - (nowUptime - savedLastUptime)).coerceAtLeast(0L)
        } else {
            0L
        }

        val shouldReset = rebooted || screenOffGapMs > resetGapMs || deepSleepGapMs > resetGapMs
        val effectiveStart = if (shouldReset) nowElapsed else savedStart

        prefs.edit()
            .putLong(KEY_START_ELAPSED, effectiveStart)
            .putLong(KEY_LAST_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_UPTIME, nowUptime)
            .remove(KEY_SCREEN_OFF_ELAPSED)
            .apply()

        return effectiveStart
    }

    /**
     * Records that the TV screen turned off. If the screen stays off longer than [resetGapMs],
     * the next [onScreenOn] or [syncAndGetStartElapsedMs] call will start a fresh session.
     */
    fun onScreenOff() {
        val nowElapsed = elapsedRealtimeProvider()
        val nowUptime = uptimeProvider()
        prefs.edit()
            .putLong(KEY_SCREEN_OFF_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_UPTIME, nowUptime)
            .apply()
    }

    /**
     * Called when the TV screen turns back on; returns the updated session start elapsed timestamp.
     */
    fun onScreenOn(): Long = syncAndGetStartElapsedMs()

    /**
     * Explicitly starts a fresh session right now (e.g., when waking from Ambient mode).
     */
    fun reset(): Long {
        val nowElapsed = elapsedRealtimeProvider()
        val nowUptime = uptimeProvider()
        prefs.edit()
            .putLong(KEY_START_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_UPTIME, nowUptime)
            .remove(KEY_SCREEN_OFF_ELAPSED)
            .apply()
        return nowElapsed
    }

    /**
     * Computes elapsed watching seconds from [startElapsedMs] using monotonic [elapsedRealtimeProvider].
     */
    fun elapsedSeconds(startElapsedMs: Long): Long =
        ((elapsedRealtimeProvider() - startElapsedMs) / 1000L).coerceAtLeast(0L)

    /**
     * Registers a receiver for [Intent.ACTION_SCREEN_OFF] and [Intent.ACTION_SCREEN_ON]
     * and returns an unregister callback.
     */
    fun registerScreenReceiver(onSessionStartChanged: (Long) -> Unit): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> onScreenOff()
                    Intent.ACTION_SCREEN_ON -> onSessionStartChanged(onScreenOn())
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(receiver, filter)
        }
        return {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    companion object {
        const val DEFAULT_RESET_GAP_MS = 10L * 60L * 1000L
        internal const val PREFS_NAME = "halftone_watch_session"
        private const val KEY_START_ELAPSED = "start_elapsed_ms"
        private const val KEY_LAST_ELAPSED = "last_elapsed_ms"
        private const val KEY_LAST_UPTIME = "last_uptime_ms"
        private const val KEY_SCREEN_OFF_ELAPSED = "screen_off_elapsed_ms"
        private const val UNSET = -1L
    }
}
