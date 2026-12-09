package io.github.ranjandas.halftone.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.github.ranjandas.halftone.MainActivity

/**
 * Optional Accessibility Service that lets Google TV and Android TV users make Halftone
 * their Home launcher without ADB.
 *
 * Privacy: `canRetrieveWindowContent` is `false` — this service never reads text,
 * notifications, or screen contents. It only watches for the remote's Home key and
 * top-level transitions to the stock TV launcher so it can bring Halftone to the front.
 */
class HalftoneHomeAccessibilityService : AccessibilityService() {

    private var lastLaunchElapsedMs: Long = 0L

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val nowWallMs = System.currentTimeMillis()
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val decision = HomeTakeoverPolicy.evaluateKeyEvent(
            keyCode = event.keyCode,
            action = event.action,
            overrideEnabled = HomeTakeoverPreferences.isOverrideEnabled(this),
            pausedUntilMs = HomeTakeoverPreferences.pausedUntilMs(this),
            nowMs = nowWallMs,
            lastLaunchMs = if (lastLaunchElapsedMs == 0L) 0L else nowWallMs - (nowElapsedMs - lastLaunchElapsedMs),
        )
        return when (decision) {
            HomeTakeoverPolicy.KeyAction.PASS_THROUGH -> false
            HomeTakeoverPolicy.KeyAction.CONSUME_ONLY -> true
            HomeTakeoverPolicy.KeyAction.LAUNCH_HALFTONE -> {
                launchHalftoneHome(nowElapsedMs)
                true
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()
        val nowWallMs = System.currentTimeMillis()
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val lastLaunchWallMs =
            if (lastLaunchElapsedMs == 0L) 0L else nowWallMs - (nowElapsedMs - lastLaunchElapsedMs)

        if (
            HomeTakeoverPolicy.shouldTakeOverWindow(
                packageName = pkg,
                ownPackageName = packageName,
                overrideEnabled = HomeTakeoverPreferences.isOverrideEnabled(this),
                pausedUntilMs = HomeTakeoverPreferences.pausedUntilMs(this),
                nowMs = nowWallMs,
                lastLaunchMs = lastLaunchWallMs,
            )
        ) {
            launchHalftoneHome(nowElapsedMs)
        }
    }

    override fun onInterrupt() {
        // No ongoing speech or feedback to interrupt.
    }

    private fun launchHalftoneHome(nowElapsedMs: Long) {
        lastLaunchElapsedMs = nowElapsedMs
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
            )
        }
        runCatching { startActivity(intent) }
    }
}
