package io.github.ranjandas.halftone.data

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class LanSessionInfo(
    val url: String,
    val host: String,
    val port: Int,
    val token: String,
)

/**
 * Ephemeral local-network HTTP/1.1 companion server for backing up and restoring Halftone settings
 * from a phone or computer on the same Wi-Fi/Ethernet network.
 *
 * Only listens while the QR companion overlay is open and authorises requests with a fresh
 * per-session random URL token.
 */
class LanBackupServer {
    private val lock = Any()
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null

    fun start(
        exportProvider: () -> String,
        onImportJson: (String) -> Result<Int>,
        hostOverride: String? = null,
    ): Result<LanSessionInfo> {
        stop()

        val host = hostOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: findLanIpv4Address()
            ?: return Result.failure(IllegalStateException("Connect this TV to Wi-Fi or Ethernet first"))

        val token = generateToken()
        val bindAddress = if (hostOverride != null) {
            runCatching { InetAddress.getByName(host) }.getOrNull()
        } else {
            null
        }

        val server = runCatching {
            ServerSocket(0, 50, bindAddress).apply {
                soTimeout = 0
            }
        }.getOrElse { err ->
            return Result.failure(err)
        }

        val port = server.localPort
        val pool = Executors.newCachedThreadPool { r ->
            Thread(r, "HalftoneLanBackupWorker").apply { isDaemon = true }
        }

        synchronized(lock) {
            serverSocket = server
            workerPool = pool
            running.set(true)
        }

        val thread = Thread(
            {
                while (running.get() && !server.isClosed) {
                    val client = try {
                        server.accept()
                    } catch (_: Throwable) {
                        if (!running.get() || server.isClosed) break
                        continue
                    }
                    pool.execute {
                        handleSocket(client, token, exportProvider, onImportJson)
                    }
                }
            },
            "HalftoneLanBackupAccept",
        ).apply {
            isDaemon = true
            start()
        }

        synchronized(lock) {
            acceptThread = thread
        }

        return Result.success(
            LanSessionInfo(
                url = "http://$host:$port/b/$token",
                host = host,
                port = port,
                token = token,
            ),
        )
    }

    fun stop() {
        val toClose: ServerSocket?
        val poolToStop: ExecutorService?
        val threadToJoin: Thread?
        synchronized(lock) {
            running.set(false)
            toClose = serverSocket
            serverSocket = null
            poolToStop = workerPool
            workerPool = null
            threadToJoin = acceptThread
            acceptThread = null
        }
        runCatching { toClose?.close() }
        runCatching { poolToStop?.shutdown() }
        if (threadToJoin != null && threadToJoin !== Thread.currentThread()) {
            runCatching { threadToJoin.join(250L) }
        }
    }

    private fun handleSocket(
        socket: Socket,
        expectedToken: String,
        exportProvider: () -> String,
        onImportJson: (String) -> Result<Int>,
    ) {
        socket.use { client ->
            runCatching {
                client.soTimeout = SOCKET_TIMEOUT_MS
                val input = BufferedInputStream(client.getInputStream())
                val output = client.getOutputStream()

                val requestLine = readHttpLine(input, MAX_HEADER_BYTES) ?: return
                val headerBytesCountStart = requestLine.length + 2
                var totalHeaderBytes = headerBytesCountStart

                val parts = requestLine.split(' ')
                if (parts.size < 2) {
                    writeTextResponse(output, 400, "Bad Request", "Bad request")
                    return
                }
                val method = parts[0].uppercase()
                val rawTarget = parts[1]
                val path = rawTarget.substringBefore('?')

                val headers = HashMap<String, String>()
                while (true) {
                    val line = readHttpLine(input, MAX_HEADER_BYTES - totalHeaderBytes) ?: run {
                        writeTextResponse(output, 400, "Bad Request", "Incomplete headers")
                        return
                    }
                    totalHeaderBytes += line.length + 2
                    if (totalHeaderBytes > MAX_HEADER_BYTES) {
                        writeTextResponse(output, 431, "Request Header Fields Too Large", "Headers too large")
                        return
                    }
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val name = line.substring(0, colon).trim().lowercase()
                        val value = line.substring(colon + 1).trim()
                        headers[name] = value
                    }
                }

                val prefix = "/b/$expectedToken"
                when {
                    method == "GET" && (path == prefix || path == "$prefix/") -> {
                        writeResponse(
                            out = output,
                            statusCode = 200,
                            statusText = "OK",
                            contentType = "text/html; charset=utf-8",
                            body = buildCompanionHtml(prefix).toByteArray(StandardCharsets.UTF_8),
                        )
                    }

                    method == "GET" && path == "$prefix/export" -> {
                        val json = exportProvider()
                        writeResponse(
                            out = output,
                            statusCode = 200,
                            statusText = "OK",
                            contentType = "application/json; charset=utf-8",
                            body = json.toByteArray(StandardCharsets.UTF_8),
                            extraHeaders = mapOf(
                                "Content-Disposition" to "attachment; filename=\"halftone-settings.json\"",
                            ),
                        )
                    }

                    method == "POST" && path == "$prefix/import" -> {
                        val contentLengthRaw = headers["content-length"]
                        val contentLength = contentLengthRaw?.toIntOrNull()
                        if (contentLength == null || contentLength < 0) {
                            writeTextResponse(output, 400, "Bad Request", "Missing Content-Length")
                            return
                        }
                        if (contentLength > MAX_BODY_BYTES) {
                            writeTextResponse(output, 413, "Payload Too Large", "Backup file is too large (max 512 KB).")
                            return
                        }
                        val bodyBytes = ByteArray(contentLength)
                        var offset = 0
                        while (offset < contentLength) {
                            val read = input.read(bodyBytes, offset, contentLength - offset)
                            if (read < 0) break
                            offset += read
                        }
                        if (offset < contentLength) {
                            writeTextResponse(output, 400, "Bad Request", "Incomplete upload body.")
                            return
                        }
                        val bodyText = String(bodyBytes, StandardCharsets.UTF_8)
                        val result = onImportJson(bodyText)
                        result.fold(
                            onSuccess = { profileCount ->
                                val msg = "Settings loaded: $profileCount profile${if (profileCount == 1) "" else "s"}"
                                writeTextResponse(output, 200, "OK", msg)
                            },
                            onFailure = { err ->
                                writeTextResponse(
                                    output,
                                    400,
                                    "Bad Request",
                                    err.message ?: "That file isn't a Halftone backup.",
                                )
                            },
                        )
                    }

                    else -> {
                        writeTextResponse(output, 404, "Not Found", "Not found")
                    }
                }
            }
        }
    }

    private fun readHttpLine(input: BufferedInputStream, maxLen: Int): String? {
        if (maxLen <= 0) return null
        val buf = ByteArrayOutputStream()
        while (buf.size() <= maxLen) {
            val b = input.read()
            if (b < 0) {
                return if (buf.size() == 0) null else String(buf.toByteArray(), StandardCharsets.US_ASCII)
            }
            if (b == '\n'.code) {
                val raw = buf.toByteArray()
                val len = if (raw.isNotEmpty() && raw[raw.size - 1] == '\r'.code.toByte()) raw.size - 1 else raw.size
                return String(raw, 0, len, StandardCharsets.US_ASCII)
            }
            buf.write(b)
        }
        return null
    }

    private fun writeTextResponse(
        out: OutputStream,
        statusCode: Int,
        statusText: String,
        message: String,
    ) {
        writeResponse(
            out = out,
            statusCode = statusCode,
            statusText = statusText,
            contentType = "text/plain; charset=utf-8",
            body = message.toByteArray(StandardCharsets.UTF_8),
        )
    }

    private fun writeResponse(
        out: OutputStream,
        statusCode: Int,
        statusText: String,
        contentType: String,
        body: ByteArray,
        extraHeaders: Map<String, String> = emptyMap(),
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
        sb.append("Content-Type: ").append(contentType).append("\r\n")
        sb.append("Content-Length: ").append(body.size).append("\r\n")
        sb.append("Cache-Control: no-store\r\n")
        sb.append("Connection: close\r\n")
        extraHeaders.forEach { (k, v) ->
            sb.append(k).append(": ").append(v).append("\r\n")
        }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(StandardCharsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun generateToken(): String {
        val bytes = ByteArray(8)
        SecureRandom().nextBytes(bytes)
        val chars = CharArray(16)
        val hex = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    companion object {
        private const val SOCKET_TIMEOUT_MS = 10_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 512 * 1024

        fun findLanIpv4Address(): String? {
            val ifaces = runCatching {
                Collections.list(NetworkInterface.getNetworkInterfaces())
            }.getOrDefault(emptyList())

            val candidates = mutableListOf<Inet4Address>()
            for (iface in ifaces) {
                val usable = runCatching { iface.isUp && !iface.isLoopback && !iface.isVirtual }.getOrDefault(false)
                if (!usable) continue
                for (addr in Collections.list(iface.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        candidates.add(addr)
                    }
                }
            }
            val preferred = candidates.firstOrNull { addr ->
                val raw = addr.hostAddress.orEmpty()
                addr.isSiteLocalAddress ||
                    raw.startsWith("192.168.") ||
                    raw.startsWith("10.")
            } ?: candidates.firstOrNull()
            return preferred?.hostAddress
        }

        private fun buildCompanionHtml(prefix: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Halftone · Back up &amp; restore</title>
<style>
  :root{--paper:#efe9dc;--ink:#1f1d1a;--soft:#5c574f;--rule:#d3cbbb;--card:#f6f2e9;--accent:#b04f3e}
  *{box-sizing:border-box}
  body{margin:0;background:var(--paper);color:var(--ink);font:17px/1.55 system-ui,-apple-system,sans-serif;padding:28px 18px}
  main{max-width:560px;margin:0 auto;display:flex;flex-direction:column;gap:20px}
  h1{font-family:Georgia,serif;font-weight:400;font-size:34px;margin:0}
  h2{font-family:Georgia,serif;font-weight:400;font-size:22px;margin:0 0 8px}
  p{margin:0 0 14px;color:var(--soft)}
  .card{background:var(--card);border:2px solid var(--rule);border-radius:18px;padding:20px}
  .btn{display:inline-flex;align-items:center;justify-content:center;min-height:46px;padding:10px 22px;border-radius:99px;border:2px solid var(--ink);background:var(--card);color:var(--ink);font:600 16px inherit;text-decoration:none;cursor:pointer}
  .btn.primary{background:var(--ink);color:var(--paper)}
  .btn.danger{border-color:var(--accent);background:var(--accent);color:#fff}
  .btn:disabled{opacity:.45;cursor:not-allowed}
  input[type=file]{display:block;width:100%;margin-bottom:14px;font:inherit;color:var(--ink)}
  #status{margin-top:12px;font-weight:600;color:var(--ink);min-height:24px}
  #status.err{color:var(--accent)}
</style>
</head>
<body>
<main>
  <div>
    <h1>Halftone</h1>
    <p>Back up every profile and setting from your TV, or restore a saved <code>halftone-settings.json</code> file.</p>
  </div>
  <section class="card">
    <h2>1. Download backup from TV</h2>
    <p>Saves a Tizen &amp; Android TV compatible <code>halftone-settings.json</code> copy to this device.</p>
    <a class="btn primary" href="$prefix/export">Download backup</a>
  </section>
  <section class="card">
    <h2>2. Restore a backup to TV</h2>
    <p>Choose a saved <code>halftone-settings.json</code> file. Loading it replaces every profile and setting on your TV.</p>
    <input id="file" type="file" accept=".json,application/json">
    <button id="go" class="btn" type="button" disabled>Replace all settings on TV</button>
    <div id="status" role="status" aria-live="polite"></div>
  </section>
</main>
<script>
(() => {
  const fileEl = document.getElementById('file');
  const goEl = document.getElementById('go');
  const statusEl = document.getElementById('status');
  let armed = false;
  let armTimer = null;

  fileEl.addEventListener('change', () => {
    armed = false;
    clearTimeout(armTimer);
    goEl.classList.remove('danger');
    goEl.textContent = 'Replace all settings on TV';
    goEl.disabled = !(fileEl.files && fileEl.files.length);
    statusEl.textContent = '';
    statusEl.classList.remove('err');
  });

  goEl.addEventListener('click', async () => {
    const file = fileEl.files && fileEl.files[0];
    if (!file) return;
    if (!armed) {
      armed = true;
      goEl.classList.add('danger');
      goEl.textContent = 'Tap again to confirm replace';
      clearTimeout(armTimer);
      armTimer = setTimeout(() => {
        armed = false;
        goEl.classList.remove('danger');
        goEl.textContent = 'Replace all settings on TV';
      }, 4500);
      return;
    }
    armed = false;
    clearTimeout(armTimer);
    goEl.classList.remove('danger');
    goEl.textContent = 'Uploading…';
    goEl.disabled = true;
    statusEl.classList.remove('err');
    statusEl.textContent = '';
    try {
      const text = await file.text();
      const resp = await fetch('$prefix/import', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: text,
      });
      const msg = await resp.text();
      statusEl.textContent = msg;
      if (!resp.ok) statusEl.classList.add('err');
    } catch (e) {
      statusEl.textContent = 'Could not reach the TV. Make sure it is still on the QR screen.';
      statusEl.classList.add('err');
    } finally {
      goEl.textContent = 'Replace all settings on TV';
      goEl.disabled = !(fileEl.files && fileEl.files.length);
    }
  });
})();
</script>
</body>
</html>
        """.trimIndent()
    }
}
