package io.github.pandyasmit.yorhal.siqor.model

enum class NetTool(val label: String) {
    LAN("LAN"),
    PING("PING"),
    SPEED("SPEED"),
    DNS("DNS"),
    WOL("WOL"),
}

data class PortResult(
    val port: Int,
    val service: String,
    val isOpen: Boolean,
    val latencyMs: Int? = null,
)

data class LanHost(
    val ip: String,
    val hostName: String,
    val serviceHint: String = "",
    val openPorts: List<Int> = emptyList(),
    val latencyMs: Int? = null,
    val isGateway: Boolean = false,
    val isSelf: Boolean = false,
)

data class PingSample(
    val seq: Int,
    val rttMs: Double?, // null = timeout / lost
    val method: String = "ICMP",
)

data class PingStats(
    val sent: Int = 0,
    val received: Int = 0,
    val lossPct: Double = 0.0,
    val minMs: Double = 0.0,
    val avgMs: Double = 0.0,
    val maxMs: Double = 0.0,
    val jitterMs: Double = 0.0,
)

enum class DnsRecordType(val code: Int, val label: String) {
    A(1, "A"),
    CNAME(5, "CNAME"),
    MX(15, "MX"),
    TXT(16, "TXT"),
    AAAA(28, "AAAA"),
}

data class DnsRecord(
    val name: String,
    val type: String,
    val ttlSeconds: Long,
    val value: String,
)

data class DnsQueryResult(
    val domain: String,
    val server: String,
    val recordType: DnsRecordType,
    val rttMs: Int,
    val rcode: Int,
    val records: List<DnsRecord>,
    val error: String = "",
)

data class SpeedTestResult(
    val id: String,
    val timestampMs: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val latencyMs: Int,
    val networkLabel: String,
)

data class WolDevice(
    val id: String,
    val name: String,
    val mac: String,
    val broadcastIp: String = "255.255.255.255",
    val port: Int = 9,
)

data class HotspotRateSample(
    val txBps: Long,
    val rxBps: Long,
)
