package io.github.pandyasmit.yorhal.karvo.server

import io.github.pandyasmit.yorhal.karvo.domain.KarvoTransport
import io.github.pandyasmit.yorhal.karvo.domain.SafePath
import io.github.pandyasmit.yorhal.karvo.domain.SessionManager
import io.github.pandyasmit.yorhal.karvo.domain.StaticAssetProvider
import io.github.pandyasmit.yorhal.karvo.domain.StorageBridge
import io.github.pandyasmit.yorhal.karvo.model.ActiveTransfer
import io.github.pandyasmit.yorhal.karvo.model.DeviceSession
import io.github.pandyasmit.yorhal.karvo.model.SessionStatus
import io.github.pandyasmit.yorhal.karvo.model.TransferDirection
import io.github.pandyasmit.yorhal.karvo.model.TransferRecord
import io.github.pandyasmit.yorhal.karvo.model.TransferStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Multi-threaded embedded HTTP/1.1 streaming file server for local Wi-Fi and Hotspot transfers.
 *
 * - Never buffers entire files in RAM: uses 256 KB stream buffers and 512 KB TCP buffers with `tcpNoDelay`.
 * - Supports `Expect: 100-continue` for large browser uploads and HTTP `206 Partial Content` downloads.
 * - Requires fragment-exchanged `HttpOnly; SameSite=Strict` session cookies approved explicitly on Android.
 */
class KarvoHttpServer(
    private val sessions: SessionManager,
    private val storage: StorageBridge,
    private val assets: StaticAssetProvider,
    private val deviceNameProvider: () -> String,
    private val networkModeProvider: () -> String,
    private val autoApproveProvider: () -> Boolean = { false },
    private val onStateChanged: () -> Unit = {},
    private val onTransferFinished: (TransferRecord) -> Unit = {},
) : KarvoTransport {

    private val running = AtomicBoolean(false)
    private val rng = SecureRandom()
    private val activeTransfers = ConcurrentHashMap<String, ActiveTransfer>()
    private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptThread: Thread? = null

    @Volatile
    private var executor: ExecutorService? = null

    override val isRunning: Boolean
        get() = running.get()

    @Volatile
    override var listeningPort: Int = 8443
        private set

    override fun start(port: Int) {
        if (running.get()) return
        val ss = ServerSocket()
        ss.reuseAddress = true
        ss.receiveBufferSize = TCP_BUF_SIZE
        ss.bind(InetSocketAddress("0.0.0.0", port), 64)
        listeningPort = ss.localPort
        serverSocket = ss
        running.set(true)
        val pool = Executors.newCachedThreadPool { r ->
            Thread(r, "karvo-http-worker").apply { isDaemon = true }
        }
        executor = pool
        val t = Thread({
            while (running.get()) {
                val client = try {
                    ss.accept()
                } catch (_: IOException) {
                    break
                }
                try {
                    client.tcpNoDelay = true
                    client.sendBufferSize = TCP_BUF_SIZE
                    client.receiveBufferSize = TCP_BUF_SIZE
                    client.soTimeout = SOCKET_READ_TIMEOUT_MS
                } catch (_: Exception) {
                }
                pool.execute { handleClient(client) }
            }
        }, "karvo-http-accept").apply { isDaemon = true }
        acceptThread = t
        t.start()
        onStateChanged()
    }

    override fun stop() {
        if (!running.getAndSet(false)) return
        cancelFlags.values.forEach { it.set(true) }
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
        executor?.shutdownNow()
        executor = null
        acceptThread = null
        activeTransfers.clear()
        cancelFlags.clear()
        sessions.clearAll()
        onStateChanged()
    }

    fun getActiveTransfers(): List<ActiveTransfer> =
        activeTransfers.values.sortedByDescending { it.startedAtMs }

    fun abortTransfer(transferId: String): Boolean {
        val flag = cancelFlags[transferId] ?: return false
        flag.set(true)
        return true
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            val input = BufferedInputStream(sock.getInputStream(), HEADER_BUF_SIZE)
            val output = BufferedOutputStream(sock.getOutputStream(), STREAM_BUF_SIZE)
            try {
                val requestLine = readAsciiLine(input, MAX_LINE_LEN) ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) {
                    sendJson(output, 400, "Bad Request", errJson("Malformed request line"))
                    return
                }
                val method = parts[0].uppercase(Locale.ROOT)
                val rawTarget = parts[1]
                val rawPath = rawTarget.substringBefore('?')
                if (SafePath.isTraversalAttempt(rawPath)) {
                    sendJson(output, 400, "Bad Request", errJson("Invalid path"))
                    return
                }

                val headers = LinkedHashMap<String, String>()
                var headerCount = 0
                while (headerCount < MAX_HEADERS) {
                    val line = readAsciiLine(input, MAX_HEADER_LEN) ?: return
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val k = line.substring(0, colon).trim().lowercase(Locale.ROOT)
                        val v = line.substring(colon + 1).trim()
                        headers[k] = v
                    }
                    headerCount++
                }

                val remoteIp = (sock.remoteSocketAddress as? InetSocketAddress)?.address?.hostAddress.orEmpty()
                val cookieToken = sessions.parseSessionCookie(headers["cookie"])
                val session = sessions.findByToken(cookieToken)

                route(
                    method = method,
                    path = rawPath,
                    headers = headers,
                    remoteIp = remoteIp,
                    cookieToken = cookieToken,
                    session = session,
                    input = input,
                    output = output,
                )
            } catch (_: IOException) {
                // Client disconnected or timed out — clean exit.
            } catch (_: Exception) {
                try {
                    sendJson(output, 500, "Internal Server Error", errJson("Server error"))
                } catch (_: IOException) {
                }
            }
        }
    }

    private fun route(
        method: String,
        path: String,
        headers: Map<String, String>,
        remoteIp: String,
        cookieToken: String?,
        session: DeviceSession?,
        input: InputStream,
        output: OutputStream,
    ) {
        // Static web UI routes
        if (method == "GET" || method == "HEAD") {
            when (path) {
                "/", "/index.html" -> {
                    serveAsset(output, "web/index.html", "text/html; charset=utf-8", "no-store", method == "HEAD")
                    return
                }
                "/app.css" -> {
                    serveAsset(output, "web/app.css", "text/css; charset=utf-8", "no-cache", method == "HEAD")
                    return
                }
                "/app.js" -> {
                    serveAsset(output, "web/app.js", "application/javascript; charset=utf-8", "no-cache", method == "HEAD")
                    return
                }
            }
        }

        // Pairing & session endpoints
        when {
            method == "POST" && path == "/api/pair" -> {
                handlePair(headers, remoteIp, input, output)
                return
            }
            method == "GET" && path == "/api/session" -> {
                handleSessionStatus(session, output)
                return
            }
            method == "POST" && path == "/api/logout" -> {
                sessions.logout(cookieToken)
                onStateChanged()
                sendJson(
                    output = output,
                    status = 200,
                    reason = "OK",
                    body = JSONObject().put("ok", true).toString(),
                    extraHeaders = listOf("Set-Cookie: ${sessions.buildExpiredCookie()}"),
                )
                return
            }
        }

        // All remaining API routes require an APPROVED session.
        if (session == null) {
            sendJson(output, 401, "Unauthorized", errJson("Pairing required"))
            return
        }
        if (session.status != SessionStatus.APPROVED) {
            sendJson(output, 403, "Forbidden", errJson("Waiting for approval on Android"))
            return
        }

        when {
            method == "GET" && path == "/api/status" -> handleStatus(session, output)
            method == "GET" && path == "/api/files" -> handleListFiles(output)
            (method == "GET" || method == "HEAD") && path.startsWith("/api/download/") -> {
                val rawId = path.removePrefix("/api/download/")
                val id = try {
                    URLDecoder.decode(rawId, StandardCharsets.UTF_8.name())
                } catch (_: Exception) {
                    rawId
                }
                handleDownload(id, headers, session, output, headOnly = method == "HEAD")
            }
            method == "POST" && path == "/api/upload" -> handleUpload(headers, session, input, output)
            method == "POST" && path.startsWith("/api/transfers/") && path.endsWith("/abort") -> {
                val txId = path.removePrefix("/api/transfers/").removeSuffix("/abort")
                val ok = abortTransfer(txId)
                sendJson(output, if (ok) 200 else 404, if (ok) "OK" else "Not Found", JSONObject().put("ok", ok).toString())
            }
            else -> sendJson(output, 404, "Not Found", errJson("Not found"))
        }
    }

    private fun handlePair(
        headers: Map<String, String>,
        remoteIp: String,
        input: InputStream,
        output: OutputStream,
    ) {
        val len = headers["content-length"]?.toLongOrNull() ?: 0L
        if (len < 0L || len > 16_384L) {
            sendJson(output, 413, "Payload Too Large", errJson("Invalid pairing body"))
            return
        }
        val bodyBytes = readExact(input, len.toInt())
        val json = try {
            JSONObject(String(bodyBytes, StandardCharsets.UTF_8).ifBlank { "{}" })
        } catch (_: Exception) {
            sendJson(output, 400, "Bad Request", errJson("Invalid JSON"))
            return
        }
        val secret = json.optString("secret", "")
        if (!sessions.isValidPairingSecret(secret)) {
            sendJson(output, 403, "Forbidden", errJson("Invalid or expired pairing code. Re-scan the QR code on Android."))
            return
        }
        val ua = headers["user-agent"].orEmpty()
        val deviceLabel = json.optString("deviceName", "")
        val (token, created) = sessions.createPendingSession(
            deviceName = deviceLabel,
            userAgent = ua,
            remoteIp = remoteIp,
            autoApprove = autoApproveProvider(),
        )
        onStateChanged()
        val resp = JSONObject()
            .put("status", created.status.name.lowercase(Locale.ROOT))
            .put("verifyCode", created.verifyCode)
            .put("deviceName", created.deviceName)
            .put("hostName", deviceNameProvider())
        sendJson(
            output = output,
            status = 200,
            reason = "OK",
            body = resp.toString(),
            extraHeaders = listOf("Set-Cookie: ${sessions.buildSessionCookie(token)}"),
        )
    }

    private fun handleSessionStatus(session: DeviceSession?, output: OutputStream) {
        if (session == null) {
            sendJson(
                output,
                200,
                "OK",
                JSONObject()
                    .put("status", "unpaired")
                    .put("hostName", deviceNameProvider())
                    .toString(),
            )
            return
        }
        sendJson(
            output,
            200,
            "OK",
            JSONObject()
                .put("status", session.status.name.lowercase(Locale.ROOT))
                .put("verifyCode", session.verifyCode)
                .put("deviceName", session.deviceName)
                .put("hostName", deviceNameProvider())
                .toString(),
        )
    }

    private fun handleStatus(session: DeviceSession, output: OutputStream) {
        val txArr = JSONArray()
        for (tx in getActiveTransfers()) {
            txArr.put(
                JSONObject()
                    .put("id", tx.id)
                    .put("fileName", tx.fileName)
                    .put("direction", tx.direction.name.lowercase(Locale.ROOT))
                    .put("deviceName", tx.deviceName)
                    .put("totalBytes", tx.totalBytes)
                    .put("transferredBytes", tx.transferredBytes)
                    .put("bytesPerSec", tx.bytesPerSec)
                    .put("status", tx.status.name.lowercase(Locale.ROOT)),
            )
        }
        val body = JSONObject()
            .put("hostName", deviceNameProvider())
            .put("deviceName", session.deviceName)
            .put("networkMode", networkModeProvider())
            .put("freeBytes", storage.availableBytes())
            .put("transfers", txArr)
        sendJson(output, 200, "OK", body.toString())
    }

    private fun handleListFiles(output: OutputStream) {
        val arr = JSONArray()
        for (f in storage.listSharedFiles()) {
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("size", f.sizeBytes)
                    .put("mime", f.mimeType)
                    .put("fromFolder", f.fromFolder),
            )
        }
        sendJson(output, 200, "OK", JSONObject().put("files", arr).toString())
    }

    private fun handleDownload(
        fileId: String,
        headers: Map<String, String>,
        session: DeviceSession,
        output: OutputStream,
        headOnly: Boolean,
    ) {
        val item = storage.findSharedFile(fileId)
        if (item == null) {
            sendJson(output, 404, "Not Found", errJson("File no longer shared"))
            return
        }
        val total = item.sizeBytes
        val rangeHeader = headers["range"]
        val range = if (total > 0L) SafePath.parseRangeHeader(rangeHeader, total) else null
        if (!rangeHeader.isNullOrBlank() && total > 0L && range == null) {
            val hdr = buildString {
                append("HTTP/1.1 416 Range Not Satisfiable\r\n")
                append("Content-Range: bytes */").append(total).append("\r\n")
                append("Content-Length: 0\r\n")
                append("Connection: close\r\n\r\n")
            }
            output.write(hdr.toByteArray(StandardCharsets.US_ASCII))
            output.flush()
            return
        }

        val start = range?.start ?: 0L
        val length = range?.length ?: total
        val statusCode = if (range != null) 206 else 200
        val reason = if (range != null) "Partial Content" else "OK"
        val encodedName = SafePath.encodeRfc5987(item.name)
        val asciiFallback = item.name.replace(Regex("[^\\x20-\\x7E]|[\"\\\\]"), "_")

        val respHeaders = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(reason).append("\r\n")
            append("Content-Type: ").append(item.mimeType.ifBlank { "application/octet-stream" }).append("\r\n")
            if (length >= 0L) append("Content-Length: ").append(length).append("\r\n")
            if (total >= 0L) append("Accept-Ranges: bytes\r\n")
            if (range != null) {
                append("Content-Range: bytes ").append(range.start).append('-').append(range.endInclusive).append('/').append(total).append("\r\n")
            }
            append("Content-Disposition: attachment; filename=\"").append(asciiFallback).append("\"; filename*=UTF-8''").append(encodedName).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(respHeaders.toByteArray(StandardCharsets.US_ASCII))
        output.flush()
        if (headOnly) return

        val txId = randomId()
        val cancelFlag = AtomicBoolean(false)
        val startedAt = System.currentTimeMillis()
        cancelFlags[txId] = cancelFlag
        activeTransfers[txId] = ActiveTransfer(
            id = txId,
            fileName = item.name,
            direction = TransferDirection.SEND,
            deviceName = session.deviceName,
            totalBytes = if (length > 0L) length else 0L,
            transferredBytes = 0L,
            bytesPerSec = 0L,
            status = TransferStatus.ACTIVE,
            startedAtMs = startedAt,
        )
        onStateChanged()

        var copied = 0L
        var finalStatus = TransferStatus.COMPLETED
        var errMsg = ""
        try {
            val stream = storage.openDownloadStream(item)
                ?: throw IOException("Unable to open file stream")
            stream.use { rawIn ->
                val bufferedIn = BufferedInputStream(rawIn, STREAM_BUF_SIZE)
                if (start > 0L) skipFully(bufferedIn, start)
                val buf = ByteArray(STREAM_BUF_SIZE)
                var remaining = if (length >= 0L) length else Long.MAX_VALUE
                var lastEmitMs = startedAt
                while (remaining > 0L) {
                    if (cancelFlag.get()) {
                        finalStatus = TransferStatus.ABORTED
                        break
                    }
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val n = bufferedIn.read(buf, 0, toRead)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    copied += n
                    remaining -= n
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs >= PROGRESS_EMIT_MS) {
                        val elapsedMs = (now - startedAt).coerceAtLeast(1L)
                        val speed = (copied * 1000L) / elapsedMs
                        activeTransfers[txId] = activeTransfers[txId]!!.copy(
                            transferredBytes = copied,
                            bytesPerSec = speed,
                        )
                        lastEmitMs = now
                        onStateChanged()
                    }
                }
                output.flush()
            }
        } catch (e: IOException) {
            if (cancelFlag.get()) {
                finalStatus = TransferStatus.ABORTED
            } else {
                finalStatus = TransferStatus.FAILED
                errMsg = e.message.orEmpty().take(120)
            }
        } finally {
            cancelFlags.remove(txId)
            activeTransfers.remove(txId)
            // Avoid cluttering history with 0-byte Range probe requests from Safari.
            val isTinyProbe = range != null && range.endInclusive - range.start <= 1L
            if (!isTinyProbe) {
                onTransferFinished(
                    TransferRecord(
                        id = txId,
                        fileName = item.name,
                        sizeBytes = copied,
                        direction = TransferDirection.SEND,
                        deviceName = session.deviceName,
                        timestampMs = System.currentTimeMillis(),
                        status = finalStatus,
                        error = errMsg,
                    ),
                )
            }
            onStateChanged()
        }
    }

    private fun handleUpload(
        headers: Map<String, String>,
        session: DeviceSession,
        input: InputStream,
        output: OutputStream,
    ) {
        val rawName = headers["x-filename"] ?: "upload.bin"
        val fileName = SafePath.sanitizeFileName(rawName)
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        if (contentLength < 0L) {
            sendJson(output, 411, "Length Required", errJson("Content-Length header required"))
            return
        }
        val freeBytes = storage.availableBytes()
        if (freeBytes >= 0L && contentLength > freeBytes) {
            sendJson(output, 507, "Insufficient Storage", errJson("Not enough free space on Android (${SafePath.formatBytes(freeBytes)} free)"))
            return
        }

        // Support Expect: 100-continue so browsers stream large files promptly.
        if (headers["expect"].equals("100-continue", ignoreCase = true)) {
            output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.flush()
        }

        val txId = randomId()
        val cancelFlag = AtomicBoolean(false)
        val startedAt = System.currentTimeMillis()
        val sink = try {
            storage.createUploadSink(fileName, contentLength)
        } catch (e: Exception) {
            sendJson(output, 500, "Internal Server Error", errJson("Cannot create file: ${e.message.orEmpty()}"))
            return
        }

        cancelFlags[txId] = cancelFlag
        activeTransfers[txId] = ActiveTransfer(
            id = txId,
            fileName = sink.finalFileName,
            direction = TransferDirection.RECEIVE,
            deviceName = session.deviceName,
            totalBytes = contentLength,
            transferredBytes = 0L,
            bytesPerSec = 0L,
            status = TransferStatus.ACTIVE,
            startedAtMs = startedAt,
        )
        onStateChanged()

        var received = 0L
        var finalStatus = TransferStatus.COMPLETED
        var errMsg = ""
        try {
            val out = BufferedOutputStream(sink.outputStream, STREAM_BUF_SIZE)
            val buf = ByteArray(STREAM_BUF_SIZE)
            var remaining = contentLength
            var lastEmitMs = startedAt
            while (remaining > 0L) {
                if (cancelFlag.get()) {
                    finalStatus = TransferStatus.ABORTED
                    break
                }
                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                val n = input.read(buf, 0, toRead)
                if (n < 0) {
                    finalStatus = TransferStatus.FAILED
                    errMsg = "Upload interrupted before completion"
                    break
                }
                out.write(buf, 0, n)
                received += n
                remaining -= n
                val now = System.currentTimeMillis()
                if (now - lastEmitMs >= PROGRESS_EMIT_MS) {
                    val elapsedMs = (now - startedAt).coerceAtLeast(1L)
                    val speed = (received * 1000L) / elapsedMs
                    activeTransfers[txId] = activeTransfers[txId]!!.copy(
                        transferredBytes = received,
                        bytesPerSec = speed,
                    )
                    lastEmitMs = now
                    onStateChanged()
                }
            }
            out.flush()
            out.close()

            if (finalStatus == TransferStatus.COMPLETED && received == contentLength) {
                val committed = sink.commit()
                if (committed != null) {
                    sendJson(
                        output,
                        200,
                        "OK",
                        JSONObject()
                            .put("ok", true)
                            .put("id", txId)
                            .put("fileName", committed.name)
                            .put("size", committed.sizeBytes)
                            .toString(),
                    )
                } else {
                    finalStatus = TransferStatus.FAILED
                    errMsg = "Failed to finalize saved file"
                    sink.abort()
                    sendJson(output, 500, "Internal Server Error", errJson(errMsg))
                }
            } else {
                sink.abort()
                if (finalStatus == TransferStatus.ABORTED) {
                    sendJson(output, 499, "Client Closed Request", errJson("Transfer aborted"))
                } else {
                    sendJson(output, 400, "Bad Request", errJson(errMsg.ifBlank { "Incomplete upload" }))
                }
            }
        } catch (e: IOException) {
            sink.abort()
            if (cancelFlag.get()) {
                finalStatus = TransferStatus.ABORTED
            } else {
                finalStatus = TransferStatus.FAILED
                errMsg = e.message.orEmpty().take(120)
            }
        } finally {
            try {
                sink.close()
            } catch (_: Exception) {
            }
            cancelFlags.remove(txId)
            activeTransfers.remove(txId)
            onTransferFinished(
                TransferRecord(
                    id = txId,
                    fileName = sink.finalFileName,
                    sizeBytes = received,
                    direction = TransferDirection.RECEIVE,
                    deviceName = session.deviceName,
                    timestampMs = System.currentTimeMillis(),
                    status = finalStatus,
                    error = errMsg,
                ),
            )
            onStateChanged()
        }
    }

    private fun serveAsset(
        output: OutputStream,
        assetPath: String,
        contentType: String,
        cacheControl: String,
        headOnly: Boolean,
    ) {
        val data = assets.openAsset(assetPath)
        if (data == null) {
            sendJson(output, 404, "Not Found", errJson("Asset missing"))
            return
        }
        val hdr = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(data.size).append("\r\n")
            append("Cache-Control: ").append(cacheControl).append("\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Referrer-Policy: no-referrer\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(hdr.toByteArray(StandardCharsets.US_ASCII))
        if (!headOnly) output.write(data)
        output.flush()
    }

    private fun sendJson(
        output: OutputStream,
        status: Int,
        reason: String,
        body: String,
        extraHeaders: List<String> = emptyList(),
    ) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val hdr = buildString {
            append("HTTP/1.1 ").append(status).append(' ').append(reason).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(bytes.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Referrer-Policy: no-referrer\r\n")
            for (h in extraHeaders) append(h).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(hdr.toByteArray(StandardCharsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }

    private fun errJson(msg: String): String =
        JSONObject().put("ok", false).put("error", msg).toString()

    private fun readAsciiLine(input: InputStream, maxLen: Int): String? {
        val baos = ByteArrayOutputStream(128)
        var prev = -1
        while (baos.size() < maxLen) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString(StandardCharsets.ISO_8859_1.name())
            }
            if (b == '\n'.code) {
                val arr = baos.toByteArray()
                val end = if (prev == '\r'.code && arr.isNotEmpty()) arr.size - 1 else arr.size
                return String(arr, 0, end, StandardCharsets.ISO_8859_1)
            }
            baos.write(b)
            prev = b
        }
        throw IOException("HTTP header line too long")
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val n = input.read(out, offset, count - offset)
            if (n < 0) break
            offset += n
        }
        return if (offset == count) out else out.copyOf(offset)
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() < 0) break
                remaining--
            }
        }
    }

    private fun randomId(): String {
        val b = ByteArray(6)
        rng.nextBytes(b)
        return b.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val STREAM_BUF_SIZE = 256 * 1024
        const val TCP_BUF_SIZE = 512 * 1024
        private const val HEADER_BUF_SIZE = 16 * 1024
        private const val SOCKET_READ_TIMEOUT_MS = 60_000
        private const val MAX_LINE_LEN = 4096
        private const val MAX_HEADER_LEN = 4096
        private const val MAX_HEADERS = 64
        private const val PROGRESS_EMIT_MS = 180L
    }
}
