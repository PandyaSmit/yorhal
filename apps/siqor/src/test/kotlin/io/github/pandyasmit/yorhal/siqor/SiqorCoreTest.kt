package io.github.pandyasmit.yorhal.siqor

import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.domain.IeDecoder
import io.github.pandyasmit.yorhal.siqor.domain.OuiLookup
import io.github.pandyasmit.yorhal.siqor.domain.QrCodeEncoder
import io.github.pandyasmit.yorhal.siqor.domain.SecurityAndHealth
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.IeSummary
import io.github.pandyasmit.yorhal.siqor.model.RawIe
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.Severity
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiqorCoreTest {

    @Test
    fun ouiLookupAndRandomizedMacDetection() {
        assertTrue("Expected 150+ bundled OUI entries, got ${OuiLookup.entryCount}", OuiLookup.entryCount >= 150)
        assertEquals("TP-Link", OuiLookup.lookupVendor("50:C7:BF:11:22:33"))
        assertEquals("Ubiquiti", OuiLookup.lookupVendor("78:8a:20:aa:bb:cc"))
        assertEquals("Raspberry Pi", OuiLookup.lookupVendor("DC:A6:32:01:02:03"))
        assertEquals("Private / Redacted", OuiLookup.lookupVendor("02:00:00:00:00:00"))
        assertTrue(OuiLookup.isRandomizedMac("DA:A1:19:00:11:22")) // 0xDA has bit 1 set, bit 0 clear
        assertFalse(OuiLookup.isRandomizedMac("50:C7:BF:11:22:33")) // 0x50 is global unicast
        assertFalse(OuiLookup.isRandomizedMac("33:33:00:00:00:01")) // multicast bit set
        assertEquals("Randomized MAC", OuiLookup.lookupVendor("DA:A1:19:99:88:77"))
    }

    @Test
    fun bandChannelFrequencyMathAndFlags() {
        assertEquals(Band.GHZ_2_4, ChannelAnalyzer.bandFromFrequency(2412))
        assertEquals(1, ChannelAnalyzer.channelFromFrequency(2412))
        assertEquals(6, ChannelAnalyzer.channelFromFrequency(2437))
        assertEquals(11, ChannelAnalyzer.channelFromFrequency(2462))
        assertEquals(14, ChannelAnalyzer.channelFromFrequency(2484))

        assertEquals(Band.GHZ_5, ChannelAnalyzer.bandFromFrequency(5180))
        assertEquals(36, ChannelAnalyzer.channelFromFrequency(5180))
        assertFalse(ChannelAnalyzer.isDfsChannel(Band.GHZ_5, 36))
        assertTrue(ChannelAnalyzer.isDfsChannel(Band.GHZ_5, 100))

        assertEquals(Band.GHZ_6, ChannelAnalyzer.bandFromFrequency(5975))
        assertEquals(5, ChannelAnalyzer.channelFromFrequency(5975))
        assertTrue(ChannelAnalyzer.isPsc6Ghz(Band.GHZ_6, 5))
        assertTrue(ChannelAnalyzer.isPsc6Ghz(Band.GHZ_6, 37))
        assertFalse(ChannelAnalyzer.isPsc6Ghz(Band.GHZ_6, 1))
    }

    @Test
    fun bestChannelRecommenderPrefersClearChannel() {
        val aps = listOf(
            fakeAp("00:11:22:33:44:01", "NetA", 2412, -45, 20), // ch 1 strong
            fakeAp("00:11:22:33:44:02", "NetB", 2412, -52, 20), // ch 1 strong
            fakeAp("00:11:22:33:44:03", "NetC", 2437, -50, 20), // ch 6 strong
            fakeAp("00:11:22:33:44:04", "NetD", 2442, -58, 40), // overlaps ch 6 heavily
        )
        val stats = ChannelAnalyzer.analyzeBand(
            band = Band.GHZ_2_4,
            networks = aps,
            connectedChannel = 1,
            connectedBssid = "00:11:22:33:44:01",
        )
        assertNotNull(stats.bestChannel)
        assertEquals(11, stats.bestChannel!!.channel)
        assertEquals(1, stats.coChannelCount)
    }

    @Test
    fun ieDecoderParsesRsnPmfRoamingWpsAndBssLoad() {
        // RSN IE: v1, group CCMP (00:0F:AC:04), 1 pairwise CCMP, 2 AKMs (PSK=2, SAE=8), caps PMF cap+req (0x00C0)
        val rsn = byteArrayOf(
            0x01, 0x00,
            0x00, 0x0F, 0xAC.toByte(), 0x04,
            0x01, 0x00,
            0x00, 0x0F, 0xAC.toByte(), 0x04,
            0x02, 0x00,
            0x00, 0x0F, 0xAC.toByte(), 0x02,
            0x00, 0x0F, 0xAC.toByte(), 0x08,
            0xC0.toByte(), 0x00,
        )
        val bssLoad = byteArrayOf(0x0C, 0x00, 0x80.toByte(), 0x00, 0x00) // 12 clients, ~50% util
        val md11r = byteArrayOf(0x12, 0x34, 0x01)
        val rrm11k = byteArrayOf(0x02, 0x00, 0x00, 0x00, 0x00)
        val ext11v = byteArrayOf(0x00, 0x00, 0x08)
        val wps = byteArrayOf(
            0x00, 0x50, 0xF2.toByte(), 0x04,
            0x10, 0x44, 0x00, 0x01, 0x02, // configured
        )
        val summary = IeDecoder.decode(
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            ies = listOf(
                RawIe(48, rsn),
                RawIe(11, bssLoad),
                RawIe(54, md11r),
                RawIe(70, rrm11k),
                RawIe(127, ext11v),
                RawIe(221, wps),
            ),
            standardLabel = "Wi-Fi 6 (ax)",
        )
        assertEquals(SecurityType.WPA2_WPA3, summary.security)
        assertTrue(summary.hasCcmp)
        assertTrue(summary.pmfCapable)
        assertTrue(summary.pmfRequired)
        assertTrue(summary.supports11r)
        assertTrue(summary.supports11k)
        assertTrue(summary.supports11v)
        assertTrue(summary.wpsEnabled)
        assertTrue(summary.wpsConfigured)
        assertEquals(12, summary.bssStationCount)
        assertEquals(50, summary.bssChannelUtilizationPct)
    }

    @Test
    fun securityAuditAndHealthScoreDetectRisksAndStickyClient() {
        val aps = listOf(
            fakeAp("AA:BB:CC:00:00:01", "Cafe", 2437, -68, 20, SecurityType.WPA2),
            fakeAp("AA:BB:CC:00:00:02", "Cafe", 2412, -55, 20, SecurityType.OPEN),
            fakeAp("AA:BB:CC:00:00:03", "Cafe", 5180, -58, 80, SecurityType.WPA2),
        )
        val link = ConnectedLink(
            isConnected = true,
            ssid = "Cafe",
            bssid = "AA:BB:CC:00:00:01",
            rssiDbm = -68,
            linkSpeedMbps = 72,
            frequencyMhz = 2437,
            channel = 6,
            band = Band.GHZ_2_4,
            security = SecurityType.WPA2,
            hasInternet = true,
        )
        val findings = SecurityAndHealth.auditNetworks(aps, link)
        assertTrue(findings.any { it.severity == Severity.ERR && it.title.contains("Mixed security") })
        assertTrue(findings.any { it.id.startsWith("sticky-") })

        val health = SecurityAndHealth.computeHealth(link, null, aps)
        assertTrue("Expected degraded score < 85, got ${health.score}", health.score < 85)
        assertTrue(health.tips.any { it.contains("5/6 GHz") })

        val offline = SecurityAndHealth.computeHealth(ConnectedLink(isConnected = false), null, emptyList())
        assertEquals(0, offline.score)
        assertEquals("OFFLINE", offline.grade)
    }

    @Test
    fun qrCodeEncoderEscapesAndProducesValidMatrix() {
        val payload = QrCodeEncoder.buildWifiPayload("Home;Net:1", "p@ss\\word,2\"!", SecurityType.WPA2)
        assertEquals("WIFI:T:WPA;S:Home\\;Net\\:1;P:p@ss\\\\word\\,2\\\"!;;", payload)

        val openPayload = QrCodeEncoder.buildWifiPayload("Guest", "ignored", SecurityType.OPEN)
        assertEquals("WIFI:T:nopass;S:Guest;;", openPayload)

        val mat = QrCodeEncoder.encode(payload)
        val n = mat.size
        assertTrue("Matrix size should satisfy ISO 18004 (17 + 4*v)", n >= 21 && (n - 17) % 4 == 0)
        // Top-left finder center (3,3) and corners (0,0), (6,6) must be dark; ring (1,1) light
        assertTrue(mat[0][0] && mat[3][3] && mat[6][6])
        assertFalse(mat[1][1])
        // Bottom-left finder dark center
        assertTrue(mat[n - 4][3])
        // Top-right finder dark center
        assertTrue(mat[3][n - 4])
        // Mandatory dark module at (x=8, y=n-8)
        assertTrue(mat[n - 8][8])
    }

    private fun fakeAp(
        bssid: String,
        ssid: String,
        freq: Int,
        rssi: Int,
        width: Int,
        sec: SecurityType = SecurityType.WPA2,
    ): WifiNetwork {
        val band = ChannelAnalyzer.bandFromFrequency(freq)
        val ch = ChannelAnalyzer.channelFromFrequency(freq)
        return WifiNetwork(
            bssid = bssid,
            ssid = ssid,
            isHidden = false,
            rssiDbm = rssi,
            frequencyMhz = freq,
            centerFreq0Mhz = freq,
            channel = ch,
            band = band,
            channelWidthMhz = width,
            capabilities = if (sec == SecurityType.OPEN) "[ESS]" else "[WPA2-PSK-CCMP][ESS]",
            ie = IeSummary(security = sec),
            vendor = OuiLookup.lookupVendor(bssid),
            isRandomizedMac = OuiLookup.isRandomizedMac(bssid),
            isDfs = ChannelAnalyzer.isDfsChannel(band, ch),
            isPsc6Ghz = ChannelAnalyzer.isPsc6Ghz(band, ch),
            wifiStandard = "Wi-Fi 5 (ac)",
            lastSeenMs = 0L,
        )
    }
}
