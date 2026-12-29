package io.github.pandyasmit.yorhal.siqor

import io.github.pandyasmit.yorhal.siqor.domain.Phase3Engines
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ChannelOverlapStats
import io.github.pandyasmit.yorhal.siqor.model.ChannelRecommendation
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.HealthReport
import io.github.pandyasmit.yorhal.siqor.model.HotspotSnapshot
import io.github.pandyasmit.yorhal.siqor.model.SpeedTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3EnginesTest {

    @Test
    fun roamingDetectorFlagsBandUpgradeAndIgnoresSameOrRedactedBssid() {
        val a = ConnectedLink(
            isConnected = true,
            ssid = "Home",
            bssid = "AA:BB:CC:00:00:01",
            rssiDbm = -72,
            band = Band.GHZ_2_4,
            channel = 6,
        )
        val same = a.copy(rssiDbm = -68)
        assertNull(Phase3Engines.detectRoamingEvent(a, same))

        val redacted = a.copy(bssid = "02:00:00:00:00:00")
        assertNull(Phase3Engines.detectRoamingEvent(a, redacted))

        val b = a.copy(bssid = "AA:BB:CC:00:00:02", rssiDbm = -58, band = Band.GHZ_5, channel = 36)
        val ev = Phase3Engines.detectRoamingEvent(a, b, nowMs = 123456L)
        assertNotNull(ev)
        assertEquals("Upgraded to 5 GHz", ev!!.note)
        assertEquals(6, ev.fromChannel)
        assertEquals(36, ev.toChannel)
    }

    @Test
    fun tracerouteParserHandlesIntermediateTargetAndTimeout() {
        val hop1 = Phase3Engines.parseTracerouteHop(
            ttl = 1,
            stdout = "From 192.168.1.1 icmp_seq=1 Time to live exceeded",
            elapsedMs = 4.2,
        )
        assertEquals("192.168.1.1", hop1.responderIp)
        assertFalse(hop1.reachedTarget)
        assertEquals(4.2, hop1.rttMs!!, 0.01)

        val hopFinal = Phase3Engines.parseTracerouteHop(
            ttl = 3,
            stdout = "64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=11.8 ms",
            elapsedMs = 15.0,
        )
        assertEquals("1.1.1.1", hopFinal.responderIp)
        assertTrue(hopFinal.reachedTarget)
        assertEquals(11.8, hopFinal.rttMs!!, 0.01)

        val timeout = Phase3Engines.parseTracerouteHop(ttl = 2, stdout = "100% packet loss", elapsedMs = 1002.0)
        assertEquals("*", timeout.responderIp)
        assertNull(timeout.rttMs)
    }

    @Test
    fun diagnosticsReportContainsAllSections() {
        val link = ConnectedLink(
            isConnected = true,
            ssid = "LabNet",
            bssid = "50:C7:BF:11:22:33",
            rssiDbm = -54,
            band = Band.GHZ_5,
            channel = 36,
            channelWidthMhz = 80,
            ipv4 = "192.168.1.25",
            gateway = "192.168.1.1",
            subnetPrefix = 24,
        )
        val overlap = ChannelOverlapStats(
            band = Band.GHZ_5,
            connectedChannel = 36,
            coChannelCount = 1,
            adjacentCount = 0,
            recommendations = emptyList(),
            bestChannel = ChannelRecommendation(Band.GHZ_5, 149, 5745, 96, 0, 0, note = "Clear"),
        )
        val snap = Phase3Engines.buildChannelSnapshot(Band.GHZ_5, 5, overlap, nowMs = 1000L)
        val report = Phase3Engines.formatDiagnosticsReport(
            generatedAtMs = 1000L,
            link = link,
            health = HealthReport(92, "SOLID", "Clean connection", listOf("No issues spotted.")),
            findings = emptyList(),
            overlap = overlap,
            latestSpeed = SpeedTestResult("s1", 1000L, 120.5, 45.2, 12, "LabNet"),
            hotspot = HotspotSnapshot(sessionTag = "Office", batteryPct = 88, tempCelsius = 34.5f),
            roamingEvents = emptyList(),
            snapshots = listOf(snap),
        )
        assertTrue(report.contains("Siqor v0.3.0"))
        assertTrue(report.contains("LabNet"))
        assertTrue(report.contains("120.5 Mbps"))
        assertTrue(report.contains("CH 149"))
        assertTrue(report.contains("Office"))
    }
}
