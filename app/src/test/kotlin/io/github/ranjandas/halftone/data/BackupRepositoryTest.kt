package io.github.ranjandas.halftone.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.Place
import io.github.ranjandas.halftone.core.ProfileSettingsPatch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BackupRepositoryTest {

    @Test
    fun `saves and loads fallback file and SAF file URI accurately`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val repo = BackupRepository(context = context, nowIsoProvider = { "2026-12-08T00:00:00Z" })
        val store = HalftoneStore(
            cur = "kids",
            ask = true,
            pin = "4321",
            place = Place("Hobart", -42.88, 147.33),
            data = mapOf("kids" to ProfileSettingsPatch(theme = "moss")),
        )

        val missing = repo.loadFromFallbackFile()
        assertTrue(missing.isFailure)
        assertTrue(missing.exceptionOrNull()?.message.orEmpty().contains("halftone-settings.json"))

        val savedFile = repo.saveToFallbackFile(store).getOrThrow()
        assertTrue(savedFile.exists())
        val loadedFallback = repo.loadFromFallbackFile().getOrThrow()
        assertEquals(store, loadedFallback)

        val uriFile = File(context.cacheDir, "saf_test_backup.json")
        val uri = Uri.fromFile(uriFile)
        repo.writeToUri(uri, store).getOrThrow()
        val loadedUri = repo.readFromUri(uri).getOrThrow()
        assertEquals(store, loadedUri)
    }

    @Test
    fun `fetchFromLink handles valid backups, invalid URLs, network failures, and bad JSON`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val sampleStore = HalftoneStore(cur = "guest", ask = true)
        var nextBody = BackupRepository(context, nowIsoProvider = { "2026-12-08T00:00:00Z" }).exportJson(sampleStore)
        var shouldFail = false
        var requestedUrl: String? = null

        val fakeHttp = object : WeatherHttpClient {
            override suspend fun getText(url: String, headers: Map<String, String>): String {
                requestedUrl = url
                if (shouldFail) throw IOException("timeout")
                return nextBody
            }
        }
        val repo = BackupRepository(context = context, httpClient = fakeHttp)

        val invalidUrl = repo.fetchFromLink("not a link")
        assertTrue(invalidUrl.isFailure)
        assertEquals("That doesn't look like a web link.", invalidUrl.exceptionOrNull()?.message)

        val ok = repo.fetchFromLink("  https://example.com/halftone-settings.json  ")
        assertTrue(ok.isSuccess)
        assertEquals("https://example.com/halftone-settings.json", requestedUrl)
        assertEquals(sampleStore, ok.getOrThrow())

        nextBody = "{\"kind\":\"other\"}"
        val badJson = repo.fetchFromLink("https://example.com/bad.json")
        assertTrue(badJson.isFailure)
        assertEquals("That file isn't a Halftone backup.", badJson.exceptionOrNull()?.message)

        shouldFail = true
        val netErr = repo.fetchFromLink("https://example.com/down.json")
        assertTrue(netErr.isFailure)
        assertEquals("Couldn't download that link.", netErr.exceptionOrNull()?.message)
    }
}
