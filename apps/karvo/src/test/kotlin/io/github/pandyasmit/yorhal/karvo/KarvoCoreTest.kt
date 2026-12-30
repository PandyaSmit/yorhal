package io.github.pandyasmit.yorhal.karvo

import io.github.pandyasmit.yorhal.karvo.data.NetworkHelper
import io.github.pandyasmit.yorhal.karvo.domain.ByteRange
import io.github.pandyasmit.yorhal.karvo.domain.QrCodeEncoder
import io.github.pandyasmit.yorhal.karvo.domain.SafePath
import io.github.pandyasmit.yorhal.karvo.domain.SessionManager
import io.github.pandyasmit.yorhal.karvo.domain.StaticAssetProvider
import io.github.pandyasmit.yorhal.karvo.domain.StorageBridge
import io.github.pandyasmit.yorhal.karvo.domain.UploadSink
import io.github.pandyasmit.yorhal.karvo.model.InterfaceAddr
import io.github.pandyasmit.yorhal.karvo.model.SessionStatus
import io.github.pandyasmit.yorhal.karvo.model.SharedFileItem
import io.github.pandyasmit.yorhal.karvo.model.TransferRecord
import io.github.pandyasmit.yorhal.karvo.server.KarvoHttpServer
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList

class KarvoCoreTest {

    @Test
    fun safePathSanitizesTraversalAndDeduplicatesNames() {
        assertEquals("secret.txt", SafePath.sanitizeFileName("../../etc/secret.txt"))
        assertEquals("secret.txt", SafePath.sanitizeFileName("..%2F..%2Fsecret.txt"))
        assertEquals("my_file_.bin", SafePath.sanitizeFileName("my:file*.bin"))
        assertEquals("file.bin", SafePath.sanitizeFileName("..."))
        assertTrue(SafePath.isTraversalAttempt("/api/../etc/passwd"))
        assertTrue(SafePath.isTraversalAttempt("/api/%2e%2e/secret"))
        assertFalse(SafePath.isTraversalAttempt("/api/download/abc123"))

        val existing = setOf("Report.pdf", "report (1).pdf")
        assertEquals("report (2).pdf", SafePath.uniqueFileName("report.pdf", existing))
        assertEquals("notes.txt", SafePath.uniqueFileName("notes.txt", existing))
    }

    @Test
    fun rangeHeaderParsingHandlesStandardOpenSuffixAndRejectsInvalid() {
        assertEquals(ByteRange(0, 9), SafePath.parseRangeHeader("bytes=0-9", 100))
        assertEquals(ByteRange(90, 99), SafePath.parseRangeHeader("bytes=90-", 100))
        assertEquals(ByteRange(85, 99), SafePath.parseRangeHeader("bytes=-15", 100))
        assertEquals(ByteRange(50, 99), SafePath.parseRangeHeader("bytes=50-999", 100))
        assertNull(SafePath.parseRangeHeader("bytes=100-120", 100))
        assertNull(SafePath.parseRangeHeader("bytes=10-5", 100))
        assertNull(SafePath.parseRangeHeader("bytes=0-1, 2-3", 100))
        assertNull(SafePath.parseRangeHeader(null, 100))
    }

    @Test
    fun sessionManagerLifecycleExpiryAndCookies() {
        var now = 1_000L
        val mgr = SessionManager(clock = { now }, idleTimeoutMs = 10_000L)
        assertTrue(mgr.isValidPairingSecret(mgr.pairingSecret))
        assertFalse(mgr.isValidPairingSecret("wrong"))

        val (token, pending) = mgr.createPendingSession("", "Mozilla/5.0 (Windows NT 10.0) Chrome/120.0", "192.168.1.50")
        assertEquals(SessionStatus.PENDING, pending.status)
        assertEquals(4, pending.verifyCode.length)
        assertTrue(pending.deviceName.contains("Windows"))

        val cookie = mgr.buildSessionCookie(token)
        assertTrue(cookie.contains("HttpOnly"))
        assertTrue(cookie.contains("SameSite=Strict"))
        assertEquals(token, mgr.parseSessionCookie("foo=bar; $cookie"))

        assertEquals(SessionStatus.APPROVED, mgr.approve(pending.id)?.status)
        assertNotNull(mgr.findByToken(token))

        // Idle timeout expires session
        now += 11_000L
        assertNull(mgr.findByToken(token))
    }

    @Test
    fun qrCodeEncoderProducesValidSquareMatrixForPairingUrl() {
        val matrix = QrCodeEncoder.encode("http://192.168.43.1:8443/#pair=AbCdEfGhIjKlMnOpQrStUvWx")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
        // Top-left finder corner must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
    }

    @Test
    fun httpServerEndToEndPairApproveDownloadRangeAndUpload() {
        val sampleData = ByteArray(128 * 1024) { (it * 31).toByte() }
        val shared = SharedFileItem(
            id = "f1",
            name = "sample.bin",
            sizeBytes = sampleData.size.toLong(),
            mimeType = "application/octet-stream",
            fromFolder = false,
        )
        var uploadedBytes = ByteArray(0)
        var uploadedName = ""
        val finished = CopyOnWriteArrayList<TransferRecord>()
        val sessions = SessionManager()
        val storage = object : StorageBridge {
            override fun listSharedFiles(): List<SharedFileItem> = listOf(shared)
            override fun findSharedFile(fileId: String): SharedFileItem? = if (fileId == shared.id) shared else null
            override fun openDownloadStream(item: SharedFileItem): InputStream = ByteArrayInputStream(sampleData)
            override fun createUploadSink(requestedFileName: String, expectedBytes: Long): UploadSink {
                val baos = ByteArrayOutputStream()
                val name = SafePath.sanitizeFileName(requestedFileName)
                return object : UploadSink {
                    override val finalFileName: String = name
                    override val outputStream: OutputStream = baos
                    override fun commit(): SharedFileItem {
                        uploadedBytes = baos.toByteArray()
                        uploadedName = name
                        return SharedFileItem("u1", name, uploadedBytes.size.toLong(), "application/octet-stream", false)
                    }
                    override fun abort() {
                        uploadedBytes = ByteArray(0)
                    }
                    override fun close() {}
                }
            }
            override fun availableBytes(): Long = 100L * 1024L * 1024L
        }
        val assets = object : StaticAssetProvider {
            override fun openAsset(assetPath: String): ByteArray? =
                if (assetPath == "web/index.html") "<html>karvo</html>".toByteArray(StandardCharsets.UTF_8) else null
        }

        val server = KarvoHttpServer(
            sessions = sessions,
            storage = storage,
            assets = assets,
            deviceNameProvider = { "TestPhone" },
            networkModeProvider = { "WI-FI" },
            onTransferFinished = { finished.add(it) },
        )
        server.start(0)
        try {
            val base = "http://127.0.0.1:${server.listeningPort}"

            // Unauthenticated /api/files must fail with 401
            val unauth = open("$base/api/files", "GET")
            assertEquals(401, unauth.responseCode)
            unauth.disconnect()

            // Pair with fragment secret
            val pairConn = open("$base/api/pair", "POST")
            pairConn.doOutput = true
            pairConn.setRequestProperty("Content-Type", "application/json")
            pairConn.outputStream.use {
                it.write(JSONObject().put("secret", sessions.pairingSecret).put("deviceName", "WinLaptop").toString().toByteArray(StandardCharsets.UTF_8))
            }
            assertEquals(200, pairConn.responseCode)
            val setCookie = pairConn.getHeaderField("Set-Cookie")
            assertNotNull(setCookie)
            val cookiePair = setCookie.substringBefore(';')
            val pairBody = JSONObject(pairConn.inputStream.bufferedReader().readText())
            assertEquals("pending", pairBody.getString("status"))
            pairConn.disconnect()

            // Still pending -> /api/files returns 403
            val pendingConn = open("$base/api/files", "GET", cookiePair)
            assertEquals(403, pendingConn.responseCode)
            pendingConn.disconnect()

            // Approve session on Android side
            val pendingSession = sessions.listSessions().first()
            sessions.approve(pendingSession.id)

            // Download HTTP 206 partial content
            val rangeConn = open("$base/api/download/f1", "GET", cookiePair)
            rangeConn.setRequestProperty("Range", "bytes=100-199")
            assertEquals(206, rangeConn.responseCode)
            val slice = rangeConn.inputStream.readBytes()
            assertArrayEquals(sampleData.copyOfRange(100, 200), slice)
            rangeConn.disconnect()

            // Full upload stream
            val payload = "hello karvo streaming upload!".repeat(500).toByteArray(StandardCharsets.UTF_8)
            val upConn = open("$base/api/upload", "POST", cookiePair)
            upConn.doOutput = true
            upConn.setFixedLengthStreamingMode(payload.size)
            upConn.setRequestProperty("X-Filename", "note%20file.txt")
            upConn.outputStream.use { it.write(payload) }
            assertEquals(200, upConn.responseCode)
            val upResp = JSONObject(upConn.inputStream.bufferedReader().readText())
            assertEquals("note file.txt", upResp.getString("fileName"))
            assertEquals("note file.txt", uploadedName)
            assertArrayEquals(payload, uploadedBytes)
            upConn.disconnect()

            // History recorded both send and receive
            assertTrue(finished.any { it.fileName == "note file.txt" })
        } finally {
            server.stop()
        }
    }

    @Test
    fun networkHelperFiltersCellularAndPrefersNewHotspotIp() {
        assertTrue(NetworkHelper.isExcludedInterfaceName("v4-rmnet_data0"))
        assertTrue(NetworkHelper.isExcludedInterfaceName("seth_lte0"))
        assertTrue(NetworkHelper.isExcludedInterfaceName("ccmni1"))
        assertTrue(NetworkHelper.isExcludedInterfaceName("tun0"))
        assertFalse(NetworkHelper.isExcludedInterfaceName("ap_br_wlan2"))
        assertFalse(NetworkHelper.isExcludedInterfaceName("wlan0"))

        assertTrue(NetworkHelper.isCarrierGradeNat("100.64.12.3"))
        assertTrue(NetworkHelper.isCarrierGradeNat("100.127.255.1"))
        assertFalse(NetworkHelper.isCarrierGradeNat("192.168.43.1"))

        assertTrue(NetworkHelper.isLikelyHotspot("ap_br_wlan2", "192.168.149.1"))
        assertTrue(NetworkHelper.isLikelyHotspot("swlan0", "192.168.210.1"))
        assertFalse(NetworkHelper.isLikelyHotspot("wlan0", "192.168.1.42"))

        val sorted = NetworkHelper.sortInterfaces(
            list = listOf(
                InterfaceAddr("wlan0", "192.168.1.42", isHotspotLikely = false),
                InterfaceAddr("oem_ap0", "192.168.147.82", isHotspotLikely = false),
            ),
            preferHotspot = true,
            preHotspotIps = setOf("192.168.1.42"),
        )
        assertEquals("192.168.147.82", sorted.first().ip)
    }

    private fun open(url: String, method: String, cookie: String? = null): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5000
            readTimeout = 5000
            if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
        }
    }
}
