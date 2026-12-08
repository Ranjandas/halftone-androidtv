package io.github.ranjandas.halftone.data

import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.SettingsLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class LanBackupServerTest {

    @Test
    fun `serves companion page, exports JSON, validates imports, rejects wrong tokens, and stops cleanly`() {
        val sampleStore = HalftoneStore(cur = "guest", ask = true, pin = "1234")
        val exportedJson = SettingsLogic.exportSettings(sampleStore, "2026-12-08T00:00:00Z")
        var importedBody: String? = null

        val server = LanBackupServer()
        val session = server.start(
            exportProvider = { exportedJson },
            onImportJson = { raw ->
                runCatching {
                    val decoded = SettingsLogic.importSettings(raw)
                    importedBody = raw
                    decoded.profiles.size
                }
            },
            hostOverride = "127.0.0.1",
        ).getOrThrow()

        try {
            // 1. Companion HTML page
            val pageConn = (URL(session.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            assertEquals(200, pageConn.responseCode)
            assertTrue(pageConn.contentType.orEmpty().contains("text/html"))
            val html = pageConn.inputStream.bufferedReader().use { it.readText() }
            assertTrue(html.contains("Download backup"))
            assertTrue(html.contains("Replace all settings on TV"))
            pageConn.disconnect()

            // 2. Export JSON endpoint
            val exportConn = (URL("${session.url}/export").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            assertEquals(200, exportConn.responseCode)
            assertTrue(exportConn.getHeaderField("Content-Disposition").orEmpty().contains("halftone-settings.json"))
            val downloaded = exportConn.inputStream.bufferedReader().use { it.readText() }
            assertEquals(sampleStore, SettingsLogic.importSettings(downloaded))
            exportConn.disconnect()

            // 3. Import valid JSON
            val importConn = (URL("${session.url}/import").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val payloadBytes = exportedJson.toByteArray(StandardCharsets.UTF_8)
            importConn.outputStream.use { it.write(payloadBytes) }
            assertEquals(200, importConn.responseCode)
            val importResp = importConn.inputStream.bufferedReader().use { it.readText() }
            assertEquals("Settings loaded: 3 profiles", importResp)
            assertEquals(exportedJson, importedBody)
            importConn.disconnect()

            // 4. Import invalid JSON -> 400
            val badConn = (URL("${session.url}/import").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            badConn.outputStream.use { it.write("{\"kind\":\"bad\"}".toByteArray(StandardCharsets.UTF_8)) }
            assertEquals(400, badConn.responseCode)
            val errResp = badConn.errorStream.bufferedReader().use { it.readText() }
            assertEquals("That file isn't a Halftone backup.", errResp)
            badConn.disconnect()

            // 5. Wrong token -> 404
            val wrongConn = (URL("http://${session.host}:${session.port}/b/wrongtoken").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            assertEquals(404, wrongConn.responseCode)
            wrongConn.disconnect()
        } finally {
            server.stop()
        }

        // 6. After stop(), connection refuses cleanly
        var failedAfterStop = false
        try {
            val closedConn = (URL(session.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2_000
                readTimeout = 2_000
            }
            closedConn.responseCode
            closedConn.disconnect()
        } catch (_: IOException) {
            failedAfterStop = true
        }
        assertTrue(failedAfterStop)
    }
}
