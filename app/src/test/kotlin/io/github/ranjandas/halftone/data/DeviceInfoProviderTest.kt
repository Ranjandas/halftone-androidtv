package io.github.ranjandas.halftone.data

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import androidx.test.core.app.ApplicationProvider
import io.github.ranjandas.halftone.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DeviceInfoProviderTest {

    @Test
    fun `collect returns populated build, device, and launcher metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = DeviceInfoProvider.collect(context)
        assertEquals(BuildConfig.VERSION_NAME, info.versionName)
        assertEquals(BuildConfig.VERSION_CODE, info.versionCode)
        assertEquals(BuildConfig.BUILD_DATE, info.buildDate)
        assertEquals(BuildConfig.GIT_SHA, info.gitSha)
        // In the isolated test environment, Halftone's manifest is the only CATEGORY_HOME handler.
        assertTrue(info.isDefaultHomeLauncher)
        assertEquals(33, info.apiLevel)
        assertTrue(info.displayResolution.isNotBlank())
        assertTrue(info.refreshRateHz > 0)
        assertTrue(info.guideUrl.contains("halftone-androidtv"))
    }

    @Test
    fun `isDefaultHomeLauncher returns false when another home launcher is resolved`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowPm = shadowOf(context.packageManager)
        val otherLauncher = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.google.android.tvlauncher"
                name = "com.google.android.tvlauncher.MainActivity"
            }
        }
        shadowPm.setResolveInfosForIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            listOf(otherLauncher),
        )

        assertFalse(DeviceInfoProvider.isDefaultHomeLauncher(context))
    }
}
