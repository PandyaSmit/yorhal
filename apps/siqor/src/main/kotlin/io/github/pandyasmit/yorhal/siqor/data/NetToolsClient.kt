package io.github.pandyasmit.yorhal.siqor.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import io.github.pandyasmit.yorhal.siqor.domain.NetDiagnostics
import io.github.pandyasmit.yorhal.siqor.model.DnsQueryResult
import io.github.pandyasmit.yorhal.siqor.model.DnsRecordType
import io.github.pandyasmit.yorhal.siqor.model.LanHost
import io.github.pandyasmit.yorhal.siqor.model.PingSample
import io.github.pandyasmit.yorhal.siqor.model.PortResult
import io.github.pandyasmit.yorhal.siqor.model.SpeedTestResult
import io.github.pandyasmit.yorhal.siqor.model.WolDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import javax.net.ssl.HttpsURLConnection
import kotlin.random.Random

/**
 * Pure-SDK backend for Phase 2 NET tools:
 * - LAN subnet discovery (ICMP/TCP + mDNS)
 * - TCP service port probe
 * - ICMP ping w/ TCP RTT fallback
 * - HTTPS speed test (user-initiated only; respects cleartextTrafficPermitted="false")
 * - Raw UDP DNS lookup
 * - Wake-on-LAN UDP magic packet
 */
class NetToolsClient(context: Context) {

    private val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager

    companion object {
        private val PING_TIME_REGEX = Pattern.compile("time[=<]\\s*([0-9]+(?:\\.[0-9]+)?)\\s*ms")
        private const val DOWNLOAD_URL = "https://speed.cloudflare.com/__down?bytes=10000000"
        private const val UPLOAD_URL = "https://speed.cloudflare.com/__up"
        private const val LATENCY_URL = "https://speed.cloudflare.com/__down?bytes=0"
    }

    suspend fun scanSubnet(
        localIp: String,
        gatewayIp: String,
        onProgress: (Float) -> Unit = {},
    ): List<LanHost> = withContext(Dispatchers.IO) {
        val prefix = NetDiagnostics.scanPrefixBase(localIp) ?: return@withContext emptyList()
        val mdnsHints = ConcurrentHashMap<String, String>()
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        val serviceTypes = listOf("_http._tcp.", "_ipp._tcp.", "_googlecast._tcp.", "_airplay._tcp.", "_ssh._tcp.")

        for (type in serviceTypes) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit
                override fun onServiceFound(service: NsdServiceInfo) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        nsdManager.resolveService(
                            service,
                            object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, code: Int) = Unit
                                override fun onServiceResolved(info: NsdServiceInfo) {
                                    @Suppress("DEPRECATION")
                                    val ip = info.host?.hostAddress ?: return
                                    mdnsHints[ip] = info.serviceName.take(28)
                                }
                            },
                        )
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            }
            if (runCatching { nsdManager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess) {
                listeners.add(listener)
            }
        }

        val found = Collections.synchronizedList(mutableListOf<LanHost>())
        val quickPorts = intArrayOf(80, 443, 22, 53, 445, 8080, 62078)
        val targets = (1..254).toList()
        var done = 0

        try {
            for (chunk in targets.chunked(32)) {
                coroutineScope {
                    chunk.map { last ->
                        async {
                            val ip = "$prefix.$last"
                            if (ip == localIp) {
                                found.add(
                                    LanHost(
                                        ip = ip,
                                        hostName = "This Phone",
                                        serviceHint = "local",
                                        latencyMs = 0,
                                        isSelf = true,
                                    ),
                                )
                                return@async
                            }
                            val start = System.currentTimeMillis()
                            val icmpOk = runCatching { InetAddress.getByName(ip).isReachable(160) }.getOrDefault(false)
                            val openPorts = mutableListOf<Int>()
                            if (icmpOk || ip == gatewayIp) {
                                for (p in quickPorts) {
                                    if (tcpCheck(ip, p, 90)) openPorts.add(p)
                                }
                            } else {
                                for (p in intArrayOf(80, 443, 22, 8080)) {
                                    if (tcpCheck(ip, p, 95)) openPorts.add(p)
                                }
                            }
                            if (icmpOk || openPorts.isNotEmpty() || ip == gatewayIp) {
                                val rtt = (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
                                val canonical = runCatching {
                                    val name = InetAddress.getByName(ip).canonicalHostName
                                    if (name == ip) "" else name
                                }.getOrDefault("")
                                val hint = mdnsHints[ip] ?: ""
                                val displayName = when {
                                    ip == gatewayIp -> "Gateway / Router"
                                    hint.isNotBlank() -> hint
                                    canonical.isNotBlank() -> canonical
                                    else -> "LAN Host"
                                }
                                found.add(
                                    LanHost(
                                        ip = ip,
                                        hostName = displayName,
                                        serviceHint = hint,
                                        openPorts = openPorts.sorted(),
                                        latencyMs = if (icmpOk || openPorts.isNotEmpty()) rtt else null,
                                        isGateway = ip == gatewayIp,
                                    ),
                                )
                            }
                        }
                    }.awaitAll()
                }
                done += chunk.size
                onProgress((done.toFloat() / targets.size).coerceIn(0f, 1f))
            }
        } finally {
            for (l in listeners) runCatching { nsdManager.stopServiceDiscovery(l) }
        }

        val known = found.map { it.ip }.toSet()
        for ((ip, name) in mdnsHints) {
            if (ip !in known && ip.startsWith("$prefix.")) {
                found.add(LanHost(ip = ip, hostName = name, serviceHint = name))
            }
        }
        found.sortedWith(
            compareByDescending<LanHost> { it.isGateway }
                .thenByDescending { it.isSelf }
                .thenBy { it.ip.substringAfterLast('.').toIntOrNull() ?: 999 },
        )
    }

    suspend fun probePorts(ip: String): List<PortResult> = withContext(Dispatchers.IO) {
        coroutineScope {
            NetDiagnostics.COMMON_SERVICE_PORTS.map { (port, label) ->
                async {
                    val start = System.currentTimeMillis()
                    val open = tcpCheck(ip, port, 300)
                    val rtt = if (open) (System.currentTimeMillis() - start).toInt().coerceAtLeast(1) else null
                    PortResult(port = port, service = label, isOpen = open, latencyMs = rtt)
                }
            }.awaitAll()
        }
    }

    suspend fun pingOnce(host: String, seq: Int): PingSample = withContext(Dispatchers.IO) {
        val clean = host.trim()
        // 1. Try system ICMP ping for accurate RTT
        val icmpRtt = runSystemPing(clean)
        if (icmpRtt != null) {
            return@withContext PingSample(seq = seq, rttMs = icmpRtt, method = "ICMP")
        }
        // 2. Fallback to TCP handshake RTT (443 -> 80 -> 53)
        for (port in intArrayOf(443, 80, 53)) {
            val startNs = System.nanoTime()
            if (tcpCheck(clean, port, 1200)) {
                val ms = (System.nanoTime() - startNs) / 1_000_000.0
                return@withContext PingSample(seq = seq, rttMs = ms, method = "TCP:$port")
            }
        }
        PingSample(seq = seq, rttMs = null, method = "TIMEOUT")
    }

    private fun runSystemPing(host: String): Double? = runCatching {
        val safeHost = host.filter { it.isLetterOrDigit() || it in ".-:" }
        if (safeHost.isBlank()) return null
        val proc = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "1", safeHost)
            .redirectErrorStream(true)
            .start()
        val out = proc.inputStream.bufferedReader().readText()
        val exit = proc.waitFor()
        if (exit != 0) return null
        val m = PING_TIME_REGEX.matcher(out)
        if (m.find()) m.group(1)?.toDoubleOrNull() else null
    }.getOrNull()

    suspend fun tracerouteHop(host: String, ttl: Int): io.github.pandyasmit.yorhal.siqor.model.TracerouteHop =
        withContext(Dispatchers.IO) {
            val safeHost = host.trim().filter { it.isLetterOrDigit() || it in ".-:" }
            if (safeHost.isBlank()) {
                return@withContext io.github.pandyasmit.yorhal.siqor.model.TracerouteHop(ttl, "*", null, false)
            }
            runCatching {
                val startNs = System.nanoTime()
                val proc = ProcessBuilder("/system/bin/ping", "-c", "1", "-t", ttl.toString(), "-W", "1", safeHost)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                io.github.pandyasmit.yorhal.siqor.domain.Phase3Engines.parseTracerouteHop(ttl, out, elapsedMs)
            }.getOrElse {
                io.github.pandyasmit.yorhal.siqor.model.TracerouteHop(ttl, "*", null, false)
            }
        }

    suspend fun queryDns(domain: String, type: DnsRecordType, serverIp: String): DnsQueryResult =
        withContext(Dispatchers.IO) {
            val cleanDomain = domain.trim()
            val txId = Random.nextInt(1, 0xFFFF)
            val query = runCatching { NetDiagnostics.encodeDnsQuery(cleanDomain, type, txId) }
                .getOrElse {
                    return@withContext DnsQueryResult(
                        domain = cleanDomain,
                        server = serverIp,
                        recordType = type,
                        rttMs = 0,
                        rcode = -1,
                        records = emptyList(),
                        error = it.message ?: "Invalid domain name.",
                    )
                }

            runCatching {
                DatagramSocket().use { socket ->
                    socket.soTimeout = 3000
                    val addr = InetAddress.getByName(serverIp)
                    val start = System.currentTimeMillis()
                    socket.send(DatagramPacket(query, query.size, addr, 53))
                    val buf = ByteArray(1500)
                    val resp = DatagramPacket(buf, buf.size)
                    socket.receive(resp)
                    val rtt = (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
                    val data = buf.copyOfRange(0, resp.length)
                    val (rcode, records) = NetDiagnostics.decodeDnsResponse(data)
                    DnsQueryResult(
                        domain = cleanDomain,
                        server = serverIp,
                        recordType = type,
                        rttMs = rtt,
                        rcode = rcode,
                        records = records,
                    )
                }
            }.getOrElse { err ->
                DnsQueryResult(
                    domain = cleanDomain,
                    server = serverIp,
                    recordType = type,
                    rttMs = 0,
                    rcode = -1,
                    records = emptyList(),
                    error = err.message ?: "DNS query timed out.",
                )
            }
        }

    suspend fun sendWol(device: WolDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val packetBytes = NetDiagnostics.buildWolMagicPacket(device.mac)
            val port = device.port.coerceIn(1, 65535)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val primary = InetAddress.getByName(device.broadcastIp.ifBlank { "255.255.255.255" })
                socket.send(DatagramPacket(packetBytes, packetBytes.size, primary, port))
                if (device.broadcastIp != "255.255.255.255") {
                    val global = InetAddress.getByName("255.255.255.255")
                    socket.send(DatagramPacket(packetBytes, packetBytes.size, global, port))
                }
            }
        }
    }

    suspend fun runSpeedTest(
        networkLabel: String,
        onStage: (stage: String, progress: Float, liveMbps: Double) -> Unit,
    ): Result<SpeedTestResult> = withContext(Dispatchers.IO) {
        runCatching {
            // 1. Latency (best of 3 HTTPS tiny fetches)
            onStage("LATENCY", 0.05f, 0.0)
            val latencies = mutableListOf<Int>()
            repeat(3) {
                val start = System.currentTimeMillis()
                val conn = (URL(LATENCY_URL).openConnection() as HttpsURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    requestMethod = "GET"
                    setRequestProperty("Cache-Control", "no-cache")
                }
                try {
                    conn.inputStream.use { it.readBytes() }
                    latencies.add((System.currentTimeMillis() - start).toInt().coerceAtLeast(1))
                } finally {
                    conn.disconnect()
                }
            }
            val latencyMs = latencies.minOrNull() ?: 0

            // 2. Download (10 MB)
            onStage("DOWNLOAD", 0.15f, 0.0)
            val dlConn = (URL(DOWNLOAD_URL).openConnection() as HttpsURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 15000
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }
            var dlBytes = 0L
            val dlStart = System.currentTimeMillis()
            try {
                dlConn.inputStream.use { input: InputStream ->
                    val buf = ByteArray(16 * 1024)
                    var lastReport = dlStart
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        dlBytes += n
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 120L) {
                            val mbps = NetDiagnostics.computeMbps(dlBytes, now - dlStart)
                            val frac = (dlBytes.toFloat() / 10_000_000f).coerceIn(0f, 1f)
                            onStage("DOWNLOAD", 0.15f + frac * 0.45f, mbps)
                            lastReport = now
                        }
                    }
                }
            } finally {
                dlConn.disconnect()
            }
            val dlMbps = NetDiagnostics.computeMbps(dlBytes, System.currentTimeMillis() - dlStart)

            // 3. Upload (2 MB)
            onStage("UPLOAD", 0.65f, 0.0)
            val payloadSize = 2_000_000
            val chunk = ByteArray(16 * 1024) { 0x5A }
            val ulConn = (URL(UPLOAD_URL).openConnection() as HttpsURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 15000
                requestMethod = "POST"
                doOutput = true
                setFixedLengthStreamingMode(payloadSize)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            var ulBytes = 0L
            val ulStart = System.currentTimeMillis()
            try {
                ulConn.outputStream.use { out ->
                    var lastReport = ulStart
                    while (ulBytes < payloadSize) {
                        val toWrite = minOf(chunk.size.toLong(), payloadSize - ulBytes).toInt()
                        out.write(chunk, 0, toWrite)
                        ulBytes += toWrite
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 120L) {
                            val mbps = NetDiagnostics.computeMbps(ulBytes, now - ulStart)
                            val frac = (ulBytes.toFloat() / payloadSize.toFloat()).coerceIn(0f, 1f)
                            onStage("UPLOAD", 0.65f + frac * 0.30f, mbps)
                            lastReport = now
                        }
                    }
                    out.flush()
                }
                ulConn.inputStream.use { it.readBytes() }
            } finally {
                ulConn.disconnect()
            }
            val ulMbps = NetDiagnostics.computeMbps(ulBytes, System.currentTimeMillis() - ulStart)
            onStage("DONE", 1f, dlMbps)

            SpeedTestResult(
                id = UUID.randomUUID().toString().take(8),
                timestampMs = System.currentTimeMillis(),
                downloadMbps = dlMbps,
                uploadMbps = ulMbps,
                latencyMs = latencyMs,
                networkLabel = networkLabel.ifBlank { "Active Network" },
            )
        }
    }

    private fun tcpCheck(ip: String, port: Int, timeoutMs: Int): Boolean = runCatching {
        Socket().use { s ->
            s.connect(InetSocketAddress(ip, port), timeoutMs)
            true
        }
    }.getOrDefault(false)
}
