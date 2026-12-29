package io.github.pandyasmit.yorhal.siqor.domain

import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ChannelOverlapStats
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.HealthReport
import io.github.pandyasmit.yorhal.siqor.model.SecurityFinding
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.Severity
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork

/**
 * Computes a plain-English Wi-Fi Health Score (0-100) and security/roaming audit findings.
 */
object SecurityAndHealth {

    fun computeHealth(
        link: ConnectedLink,
        overlap: ChannelOverlapStats?,
        nearbyNetworks: List<WifiNetwork>,
    ): HealthReport {
        if (!link.isConnected) {
            return HealthReport(
                score = 0,
                grade = "OFFLINE",
                summary = "Not connected to Wi-Fi. Open Scan to inspect nearby channels or use Hotspot.",
                tips = listOf("Connect to a Wi-Fi network to score signal strength, speed, and crowding."),
            )
        }

        var score = 100
        val tips = mutableListOf<String>()

        // 1. Signal strength (up to -40)
        when {
            link.rssiDbm >= -55 -> Unit
            link.rssiDbm >= -65 -> score -= 8
            link.rssiDbm >= -72 -> {
                score -= 18
                tips.add("Signal is fair (${link.rssiDbm} dBm). Moving closer or opening Signal Finder may help.")
            }
            link.rssiDbm >= -80 -> {
                score -= 28
                tips.add("Weak signal (${link.rssiDbm} dBm). Expect slower speeds or brief drops.")
            }
            else -> {
                score -= 40
                tips.add("Very weak signal (${link.rssiDbm} dBm). Try switching rooms or moving the router.")
            }
        }

        // 2. Band selection (up to -14)
        val hasStrong5Or6 = nearbyNetworks.any {
            it.ssid == link.ssid &&
                (it.band == Band.GHZ_5 || it.band == Band.GHZ_6) &&
                it.rssiDbm >= -72
        }
        if (link.band == Band.GHZ_2_4 && hasStrong5Or6) {
            score -= 14
            tips.add("You are on 2.4 GHz even though a strong 5/6 GHz signal exists for ${link.ssid}.")
        } else if (link.band == Band.GHZ_2_4) {
            score -= 5
        }

        // 3. Channel crowding (up to -22)
        if (overlap != null) {
            val co = overlap.coChannelCount
            val adj = overlap.adjacentCount
            val crowdingPenalty = (co * 4 + adj * 3).coerceAtMost(22)
            score -= crowdingPenalty
            val best = overlap.bestChannel
            if (crowdingPenalty >= 10 && best != null && best.channel != link.channel) {
                tips.add("Channel ${link.channel} is crowded ($co same-channel). Channel ${best.channel} looks cleaner.")
            }
        }

        // 4. Security (up to -25)
        when (link.security) {
            SecurityType.OPEN -> {
                score -= 25
                tips.add("Open network: traffic is unencrypted. Avoid sensitive logins or use a VPN.")
            }
            SecurityType.WEP -> {
                score -= 25
                tips.add("WEP is outdated and easily cracked. Upgrade your router to WPA2 or WPA3.")
            }
            SecurityType.WPA -> {
                score -= 15
                tips.add("Legacy WPA security detected. Switch the router to WPA2/WPA3 AES.")
            }
            else -> Unit
        }

        // 5. Link speed sanity (up to -12)
        if (link.linkSpeedMbps in 1..40) {
            score -= 12
            tips.add("Low link speed (${link.linkSpeedMbps} Mbps). Signal interference or distance may be limiting throughput.")
        } else if (link.linkSpeedMbps in 41..90 && link.band == Band.GHZ_5) {
            score -= 6
        }

        if (!link.hasInternet) {
            score -= 15
            tips.add("Connected to the router, but Android reports no internet access.")
        }

        val finalScore = score.coerceIn(0, 100)
        val grade = when {
            finalScore >= 85 -> "SOLID"
            finalScore >= 70 -> "GOOD"
            finalScore >= 50 -> "FAIR"
            else -> "POOR"
        }
        val summary = when {
            !link.hasInternet -> "Local Wi-Fi link is active without internet."
            finalScore >= 85 -> "Clean, strong connection with low congestion."
            finalScore >= 70 -> "Dependable connection; minor tuning possible."
            finalScore >= 50 -> "Usable connection with noticeable crowding or weak signal."
            else -> "Degraded link — check tips below."
        }
        if (tips.isEmpty()) tips.add("No issues spotted on your current connection.")

        return HealthReport(finalScore, grade, summary, tips)
    }

    fun auditNetworks(
        networks: List<WifiNetwork>,
        connected: ConnectedLink,
    ): List<SecurityFinding> {
        val findings = mutableListOf<SecurityFinding>()

        // Mixed-security same-SSID (possible evil twin / rogue downgrade)
        val bySsid = networks
            .filter { !it.isHidden && it.ssid.isNotBlank() }
            .groupBy { it.ssid }
        for ((ssid, aps) in bySsid) {
            val secTypes = aps.map { it.ie.security }.toSet()
            val hasOpen = SecurityType.OPEN in secTypes || SecurityType.WEP in secTypes
            val hasSecure = secTypes.any { it == SecurityType.WPA2 || it == SecurityType.WPA3 || it == SecurityType.WPA2_WPA3 }
            if (hasOpen && hasSecure) {
                findings.add(
                    SecurityFinding(
                        id = "mixed-$ssid",
                        severity = Severity.ERR,
                        title = "Mixed security on \"$ssid\"",
                        detail = "Both open and encrypted APs share this name. Double-check before connecting.",
                    ),
                )
            }
        }

        // Per-network checks (focus on connected + strongest/worst offenders)
        val sorted = networks.sortedWith(
            compareByDescending<WifiNetwork> { it.bssid.equals(connected.bssid, ignoreCase = true) }
                .thenByDescending { it.rssiDbm },
        )

        var addedCount = 0
        for (ap in sorted) {
            if (addedCount >= 12) break
            val isCurrent = ap.bssid.equals(connected.bssid, ignoreCase = true)
            val prefix = if (isCurrent) "Connected: " else ""
            val name = if (ap.isHidden) "Hidden AP (${ap.bssid.takeLast(5)})" else ap.ssid

            if (ap.ie.security == SecurityType.OPEN || ap.ie.security == SecurityType.WEP) {
                findings.add(
                    SecurityFinding(
                        id = "sec-${ap.bssid}",
                        severity = if (isCurrent) Severity.ERR else Severity.WARN,
                        title = "$prefix${ap.ie.security.label} network — $name",
                        detail = "Traffic is not safely encrypted on ch ${ap.channel} (${ap.band.label}).",
                        bssid = ap.bssid,
                    ),
                )
                addedCount++
            } else if (ap.ie.hasTkip) {
                findings.add(
                    SecurityFinding(
                        id = "tkip-${ap.bssid}",
                        severity = Severity.WARN,
                        title = "${prefix}Legacy TKIP cipher — $name",
                        detail = "TKIP is deprecated and caps speeds at 54 Mbps on modern clients.",
                        bssid = ap.bssid,
                    ),
                )
                addedCount++
            }
            if (isCurrent && ap.ie.wpsEnabled) {
                findings.add(
                    SecurityFinding(
                        id = "wps-${ap.bssid}",
                        severity = Severity.WARN,
                        title = "WPS enabled on $name",
                        detail = "Consider disabling WPS in router settings to reduce PIN brute-force exposure.",
                        bssid = ap.bssid,
                    ),
                )
                addedCount++
            }
            if (isCurrent && ap.ie.security == SecurityType.WPA2 && !ap.ie.pmfCapable && !ap.ie.pmfRequired) {
                findings.add(
                    SecurityFinding(
                        id = "pmf-${ap.bssid}",
                        severity = Severity.INFO,
                        title = "Protected Management Frames (PMF) off",
                        detail = "Router does not advertise 802.11w PMF. WPA3 enables this by default.",
                        bssid = ap.bssid,
                    ),
                )
                addedCount++
            }
        }

        // Sticky-client check: connected to weak 2.4 GHz while stronger 5/6 GHz of same SSID exists
        if (connected.isConnected && connected.band == Band.GHZ_2_4) {
            val better = networks.firstOrNull {
                it.ssid == connected.ssid &&
                    (it.band == Band.GHZ_5 || it.band == Band.GHZ_6) &&
                    it.rssiDbm >= connected.rssiDbm + 6
            }
            if (better != null) {
                findings.add(
                    SecurityFinding(
                        id = "sticky-${connected.bssid}",
                        severity = Severity.INFO,
                        title = "Stronger ${better.band.label} AP available",
                        detail = "Your phone is on 2.4 GHz (${connected.rssiDbm} dBm), but ch ${better.channel} is ${better.rssiDbm} dBm.",
                        bssid = better.bssid,
                    ),
                )
            }
        }

        return findings.sortedByDescending { it.severity.ordinal }
    }
}
