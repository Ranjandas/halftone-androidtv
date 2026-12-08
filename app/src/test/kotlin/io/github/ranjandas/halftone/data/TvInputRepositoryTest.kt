package io.github.ranjandas.halftone.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.ranjandas.halftone.core.RawTvInput
import io.github.ranjandas.halftone.core.TvInputItem
import io.github.ranjandas.halftone.core.TvInputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TvInputRepositoryTest {

    @Test
    fun `returns empty list cleanly when TvInputManager has no passthrough inputs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = TvInputRepository(context)
        repo.startWatching()
        assertTrue(repo.inputs.value.isEmpty())
        assertFalse(repo.switchToInput(TvInputItem("nonexistent", "HDMI:1", "HDMI 1", "")))
        repo.stopWatching()
    }

    @Test
    fun `maps injected raw inputs, refreshes dynamically, and delegates switchToInput`() {
        var raw = listOf(
            RawTvInput("id/hdmi1", TvInputType.HDMI, isPassthrough = true, label = "HDMI 1", hdmiPortId = 1, isConnected = true),
        )
        var launched: TvInputItem? = null
        val repo = TvInputRepository(
            context = null,
            rawProvider = { raw },
            launchHandler = { item ->
                launched = item
                true
            },
        )

        assertEquals(1, repo.inputs.value.size)
        assertEquals("HDMI 1", repo.inputs.value.first().label)
        assertTrue(repo.switchToInput(repo.inputs.value.first()))
        assertEquals("id/hdmi1", launched?.id)

        raw = emptyList()
        repo.refresh()
        assertTrue(repo.inputs.value.isEmpty())
    }
}
