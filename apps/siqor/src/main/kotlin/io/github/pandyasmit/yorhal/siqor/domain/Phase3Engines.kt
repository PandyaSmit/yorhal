package io.github.pandyasmit.yorhal.siqor.domain

import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ChannelOverlapStats
import io.github.pandyasmit.yorhal.siqor.model.ChannelSnapshot
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.HealthReport
import io.github.pandyasmit.yorhal.siqor.model.HotspotSnapshot
import io.github.pandyasmit.yorhal.siqor.model.RoamingEvent
import io.github.pandyasmit.yorhal.siqor.model.SecurityFinding
import io.github.pandyasmit.yorhal.siqor.model.SpeedTestResult
import io.github.pandyasmit.yorhal.siqor.model.TracerouteHop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.regex.Pattern

/**
 * Pure-Kotlin Phase 3 engines:
 * - BSSID roaming transition detector
 * - Channel crowding snapshot builder
 * - `/system/bin/ping` TTL-hop traceroute parser
 * - Offline plain-text diagnostics report formatter
 */
object Phase3Engines {

    private val HOP_FROM_IP_REGEX = Pattern.compile("From\\s+([0-9a-fA-F.:]+)")
    private val HOP_BYTES_FROM_REGEX = Pattern.compile("bytes from\\s+(?:.*\\()?([0-9a-fA-F.:]+)\\)?", Pattern.CASE_INSENSITIVE)
    private val HOP_TIME_REGEX = Pattern.compile("time[=<]\\s*([0-9]+(?:\\.[0-9]+)?)\\s*ms")

    /** Returns a [RoamingEvent] when the device switches BSSID on a real Wi-Fi link. */
    fun detectRoamingEvent(
        previous: ConnectedLink?,
        current: ConnectedLink,
        nowMs: Long = System.currentTimeMillis(),
    ): RoamingEvent? {
        if (previous == null || !previous.isConnected || !current.isConnected) return null
        val prevBssid = previous.bssid.uppercase()
        val curBssid = current.bssid.uppercase()
        if (prevBssid.isBlank() || curBssid.isBlank()) return null
        if (prevBssid == "02:00:00:00:00:00" || curBssid == "02:00:00:00:00:00") return null
        if (prevBssid == curBssid) return null

        val note = when {
            previous.ssid != current.ssid -> "Switched network"
            previous.band == Band.GHZ_2_4 && (current.band == Band.GHZ_5 || current.band == Band.GHZ_6) ->
                "Upgraded to ${current.band.label}"
            (previous.band == Band.GHZ_5 || previous.band == Band.GHZ_6) && current.band == Band.GHZ_2_4 ->
                "Dropped to 2.4 GHz"
            current.rssiDbm - previous.rssiDbm >= 6 -> "Better signal (+${current.rssiDbm - previous.rssiDbm} dB)"
            else -> "AP handoff"
        }

        return RoamingEvent(
            id = UUID.randomUUID().toString().take(8),
            timestampMs = nowMs,
            ssid = current.ssid,
            fromBssid = prevBssid,
            toBssid = curBssid,
            fromBand = previous.band.label,
            toBand = current.band.label,
            fromChannel = previous.channel,
            toChannel = current.channel,
            fromRssiDbm = previous.rssiDbm,
            toRssiDbm = current.rssiDbm,
            note = note,
        )
    }

    fun buildChannelSnapshot(
        band: Band,
        apCount: Int,
        stats: ChannelOverlapStats?,
        nowMs: Long = System.currentTimeMillis(),
    ): ChannelSnapshot {
        val best = stats?.bestChannel
        return ChannelSnapshot(
            id = UUID.randomUUID().toString().take(8),
            timestampMs = nowMs,
            band = band,
            apCount = apCount,
            bestChannel = best?.channel ?: 0,
            bestScore = best?.score ?: 0,
            coChannelAtCurrent = stats?.coChannelCount ?: 0,
            currentChannel = stats?.connectedChannel,
        )
    }

    /** Parses one hop output from `/system/bin/ping -c 1 -t <ttl> -W 1 <host>`. */
    fun parseTracerouteHop(ttl: Int, stdout: String, elapsedMs: Double?): TracerouteHop {
        val exceeded = stdout.contains("Time to live exceeded", ignoreCase = true) ||
            stdout.contains("TTL expired", ignoreCase = true)
        val fromMatcher = HOP_FROM_IP_REGEX.matcher(stdout)
        val bytesMatcher = HOP_BYTES_FROM_REGEX.matcher(stdout)
        val timeMatcher = HOP_TIME_REGEX.matcher(stdout)
        val rtt = if (timeMatcher.find()) timeMatcher.group(1)?.toDoubleOrNull() else elapsedMs

        return when {
            exceeded && fromMatcher.find() -> TracerouteHop(
                ttl = ttl,
                responderIp = fromMatcher.group(1)?.trimEnd(':') ?: "*",
                rttMs = rtt,
                reachedTarget = false,
            )
            bytesMatcher.find() -> TracerouteHop(
                ttl = ttl,
                responderIp = bytesMatcher.group(1)?.trimEnd(':') ?: "target",
                rttMs = rtt,
                reachedTarget = true,
            )
            else -> TracerouteHop(
                ttl = ttl,
                responderIp = "*",
                rttMs = null,
                reachedTarget = false,
            )
        }
    }

    fun formatDiagnosticsReport(
        generatedAtMs: Long,
        link: ConnectedLink,
        health: HealthReport,
        findings: List<SecurityFinding>,
        overlap: ChannelOverlapStats?,
        latestSpeed: SpeedTestResult?,
        hotspot: HotspotSnapshot,
        roamingEvents: List<RoamingEvent>,
        snapshots: List<ChannelSnapshot>,
    ): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("Siqor v0.3.0 — Offline Diagnostics Report")
            appendLine("Generated: ${df.format(Date(generatedAtMs))}")
            appendLine("=========================================")
            appendLine()
            appendLine("[LINK HEALTH]")
            appendLine("Score: ${health.score}/100 (${health.grade})")
            appendLine("Summary: ${health.summary}")
            if (link.isConnected) {
                appendLine("SSID: ${link.ssid}")
                appendLine("BSSID: ${link.bssid} (${link.vendor})")
                appendLine("Signal: ${link.rssiDbm} dBm | ${link.band.label} CH ${link.channel} (${link.channelWidthMhz} MHz)")
                appendLine("Standard: ${link.wifiStandard} | Security: ${link.security.label}")
                appendLine("Link Speed: ${link.linkSpeedMbps} Mbps (Tx ${link.txLinkSpeedMbps} / Rx ${link.rxLinkSpeedMbps})")
                appendLine("IPv4: ${link.ipv4}/${link.subnetPrefix} | Gateway: ${link.gateway}")
                appendLine("DNS: ${link.dnsServers.joinToString(", ").ifBlank { "none" }}")
            } else {
                appendLine("Status: Not connected to Wi-Fi")
            }
            if (health.tips.isNotEmpty()) {
                appendLine("Tips:")
                health.tips.forEach { appendLine("  - $it") }
            }
            appendLine()
            overlap?.let { o ->
                appendLine("[CHANNEL ANALYSIS — ${o.band.label}]")
                o.bestChannel?.let { appendLine("Best Channel: CH ${it.channel} (score ${it.score}/100, ${it.note})") }
                o.connectedChannel?.let { appendLine("Current CH $it: ${o.coChannelCount} same-channel, ${o.adjacentCount} overlapping") }
                appendLine()
            }
            if (latestSpeed != null) {
                appendLine("[LATEST SPEED TEST]")
                appendLine("${df.format(Date(latestSpeed.timestampMs))} — ${latestSpeed.networkLabel}")
                appendLine("Download: ${"%.1f".format(latestSpeed.downloadMbps)} Mbps | Upload: ${"%.1f".format(latestSpeed.uploadMbps)} Mbps | Ping: ${latestSpeed.latencyMs} ms")
                appendLine()
            }
            appendLine("[HOTSPOT]")
            appendLine("State: ${hotspot.sourceLabel} | Tag: ${hotspot.sessionTag}")
            appendLine("Interface: ${hotspot.interfaceName.ifBlank { "none" }} | Battery: ${hotspot.batteryPct}% | Temp: ${"%.1f".format(hotspot.tempCelsius)} C")
            appendLine()
            appendLine("[SECURITY & ROAMING FINDINGS: ${findings.size}]")
            if (findings.isEmpty()) appendLine("  None.")
            else findings.forEach { appendLine("  [${it.severity.name}] ${it.title} — ${it.detail}") }
            appendLine()
            appendLine("[ROAMING LOG: ${roamingEvents.size}]")
            roamingEvents.take(10).forEach { ev ->
                appendLine("  ${df.format(Date(ev.timestampMs))} ${ev.fromBand}/CH${ev.fromChannel} (${ev.fromRssiDbm}) -> ${ev.toBand}/CH${ev.toChannel} (${ev.toRssiDbm}) · ${ev.note}")
            }
            appendLine()
            appendLine("[CHANNEL SNAPSHOTS: ${snapshots.size}]")
            snapshots.take(10).forEach { s ->
                appendLine("  ${df.format(Date(s.timestampMs))} ${s.band.label}: ${s.apCount} APs, best CH ${s.bestChannel} (${s.bestScore}/100)")
            }
        }
    }
}
