package io.github.ranjandas.halftone.data

import android.content.Context
import android.net.Uri
import io.github.ranjandas.halftone.core.BACKUP_FILE
import io.github.ranjandas.halftone.core.CalendarLogic
import io.github.ranjandas.halftone.core.HalftoneStore
import io.github.ranjandas.halftone.core.SettingsLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.time.Instant

/**
 * Handles exporting and importing Tizen-compatible `halftone-settings.json` backups across
 * SAF document URIs, app-folder fallback files, and web links.
 */
class BackupRepository(
    private val context: Context,
    private val httpClient: WeatherHttpClient = HttpUrlConnectionClient(),
    private val nowIsoProvider: () -> String = { Instant.now().toString() },
) {
    fun exportJson(store: HalftoneStore): String =
        SettingsLogic.exportSettings(store, nowIsoProvider())

    fun parseBackup(rawJson: String): Result<HalftoneStore> = runCatching {
        SettingsLogic.importSettings(rawJson)
    }

    fun normalizeBackupUrl(raw: String): String = CalendarLogic.calendarUrl(raw)

    fun writeToUri(uri: Uri, store: HalftoneStore): Result<Unit> = runCatching {
        val json = exportJson(store)
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Couldn't open destination file")
        out.use { stream ->
            stream.write(json.toByteArray(StandardCharsets.UTF_8))
            stream.flush()
        }
    }

    fun readFromUri(uri: Uri): Result<HalftoneStore> = runCatching {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Couldn't read selected file")
        val rawText = input.use { stream ->
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                total += read
                if (total > MAX_FILE_BYTES) {
                    throw IllegalArgumentException("Backup file is too large (max 1 MB).")
                }
                buf.write(chunk, 0, read)
            }
            String(buf.toByteArray(), StandardCharsets.UTF_8)
        }
        SettingsLogic.importSettings(rawText)
    }

    fun fallbackBackupFile(): File {
        val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
        return File(baseDir, BACKUP_FILE)
    }

    fun saveToFallbackFile(store: HalftoneStore): Result<File> = runCatching {
        val file = fallbackBackupFile()
        file.parentFile?.mkdirs()
        file.writeText(exportJson(store), StandardCharsets.UTF_8)
        file
    }

    fun loadFromFallbackFile(): Result<HalftoneStore> = runCatching {
        val file = fallbackBackupFile()
        if (!file.exists()) {
            throw IOException("No $BACKUP_FILE found in app folder")
        }
        if (file.length() > MAX_FILE_BYTES) {
            throw IllegalArgumentException("Backup file is too large (max 1 MB).")
        }
        SettingsLogic.importSettings(file.readText(StandardCharsets.UTF_8))
    }

    suspend fun fetchFromLink(rawUrl: String): Result<HalftoneStore> {
        val url = normalizeBackupUrl(rawUrl)
        if (url.isEmpty()) {
            return Result.failure(IllegalArgumentException("That doesn't look like a web link."))
        }
        val text = try {
            withContext(Dispatchers.IO) {
                httpClient.getText(url)
            }
        } catch (_: Throwable) {
            return Result.failure(IOException("Couldn't download that link."))
        }
        return parseBackup(text)
    }

    companion object {
        private const val MAX_FILE_BYTES = 1024 * 1024
    }
}
