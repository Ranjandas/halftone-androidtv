package io.github.ranjandas.halftone.dream

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HalftoneDreamServiceTest {

    @Suppress("DEPRECATION")
    @Test
    fun `manifest registers HalftoneDreamService with BIND_DREAM_SERVICE permission and dream metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val component = ComponentName(context, HalftoneDreamService::class.java)
        val serviceInfo = context.packageManager.getServiceInfo(component, PackageManager.GET_META_DATA)

        assertTrue(serviceInfo.exported)
        assertEquals(android.Manifest.permission.BIND_DREAM_SERVICE, serviceInfo.permission)
        assertNotNull(serviceInfo.metaData)
        assertTrue(serviceInfo.metaData.containsKey("android.service.dream"))
    }

    @Test
    fun `service lifecycle starts and stops cleanly`() {
        val controller = Robolectric.buildService(HalftoneDreamService::class.java)
        val service = controller.create().get()
        service.onDreamingStarted()
        service.onDreamingStopped()
        controller.destroy()
    }
}
