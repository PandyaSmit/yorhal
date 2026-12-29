package io.github.pandyasmit.yorhal.siqor

import io.github.pandyasmit.yorhal.siqor.domain.NetDiagnostics
import io.github.pandyasmit.yorhal.siqor.model.DnsRecordType
import io.github.pandyasmit.yorhal.siqor.model.PingSample
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetDiagnosticsTest {

    @Test
    fun wolMagicPacketAndMacValidation() {
        assertEquals("AA:BB:CC:DD:EE:FF", NetDiagnostics.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertNull(NetDiagnostics.normalizeMac("ZZ:BB:CC"))

        val pkt = NetDiagnostics.buildWolMagicPacket("aa:bb:cc:dd:ee:ff")
        assertEquals(102, pkt.size)
        for (i in 0 until 6) assertEquals(0xFF.toByte(), pkt[i])
        val expectedMac = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte())
        for (rep in 0 until 16) {
            val slice = pkt.copyOfRange(6 + rep * 6, 12 + rep * 6)
            assertArrayEquals(expectedMac, slice)
        }
    }

    @Test
    fun subnetBroadcastAndPrefixHelpers() {
        assertEquals("192.168.1.255", NetDiagnostics.computeBroadcastIpv4("192.168.1.42", 24))
        assertEquals("192.168.1.127", NetDiagnostics.computeBroadcastIpv4("192.168.1.12", 25))
        assertEquals("10.0.255.255", NetDiagnostics.computeBroadcastIpv4("10.0.4.5", 16))
        assertEquals("192.168.43", NetDiagnostics.scanPrefixBase("192.168.43.1"))
    }

    @Test
    fun pingStatsJitterAndLossCalculation() {
        val samples = listOf(
            PingSample(1, 10.0),
            PingSample(2, 20.0),
            PingSample(3, null), // lost
            PingSample(4, 15.0),
        )
        val stats = NetDiagnostics.computePingStats(samples)
        assertEquals(4, stats.sent)
        assertEquals(3, stats.received)
        assertEquals(25.0, stats.lossPct, 0.01)
        assertEquals(10.0, stats.minMs, 0.01)
        assertEquals(20.0, stats.maxMs, 0.01)
        assertEquals(15.0, stats.avgMs, 0.01)
        // diffs between ok samples: |20-10|=10, |15-20|=5 -> avg 7.5
        assertEquals(7.5, stats.jitterMs, 0.01)

        val allLost = NetDiagnostics.computePingStats(listOf(PingSample(1, null)))
        assertEquals(100.0, allLost.lossPct, 0.01)
        assertEquals(0, allLost.received)
    }

    @Test
    fun mbpsCalculationMatchesExpected() {
        // 1,250,000 bytes in 1000ms = 10 Mbps
        assertEquals(10.0, NetDiagnostics.computeMbps(1_250_000L, 1_000L), 0.01)
        assertEquals(0.0, NetDiagnostics.computeMbps(0L, 1_000L), 0.01)
    }

    @Test
    fun dnsQueryEncodeAndResponseDecodeWithCompressionPointer() {
        val q = NetDiagnostics.encodeDnsQuery("example.com", DnsRecordType.A, txId = 0x1234)
        assertEquals(0x12, q[0].toInt() and 0xFF)
        assertEquals(0x34, q[1].toInt() and 0xFF)
        assertEquals(0x01, q[2].toInt() and 0xFF) // RD=1
        assertEquals(7, q[12].toInt() and 0xFF) // "example"

        // Build synthetic DNS response echoing question + 1 A record + 1 TXT record
        val resp = mutableListOf<Byte>()
        fun addU16(v: Int) { resp.add(((v ushr 8) and 0xFF).toByte()); resp.add((v and 0xFF).toByte()) }
        fun addU32(v: Int) { addU16(v ushr 16); addU16(v) }
        addU16(0x1234) // ID
        addU16(0x8180) // standard response, NOERROR
        addU16(1) // QDCOUNT
        addU16(2) // ANCOUNT
        addU16(0) // NSCOUNT
        addU16(0) // ARCOUNT
        // Question: example.com A IN (starts at offset 12)
        resp.addAll(q.copyOfRange(12, q.size).toList())
        // Answer 1: ptr 0xC00C -> A 93.184.216.34 TTL 300
        addU16(0xC00C)
        addU16(1)
        addU16(1)
        addU32(300)
        addU16(4)
        resp.addAll(listOf(93, 184.toByte(), 216.toByte(), 34))
        // Answer 2: ptr 0xC00C -> TXT "v=spf1" TTL 120
        val txt = "v=spf1".toByteArray(Charsets.UTF_8)
        addU16(0xC00C)
        addU16(16)
        addU16(1)
        addU32(120)
        addU16(txt.size + 1)
        resp.add(txt.size.toByte())
        resp.addAll(txt.toList())

        val (rcode, records) = NetDiagnostics.decodeDnsResponse(resp.toByteArray())
        assertEquals(0, rcode)
        assertEquals(2, records.size)
        assertEquals("A", records[0].type)
        assertEquals("example.com", records[0].name)
        assertEquals("93.184.216.34", records[0].value)
        assertEquals(300L, records[0].ttlSeconds)
        assertEquals("TXT", records[1].type)
        assertEquals("v=spf1", records[1].value)
        assertTrue(NetDiagnostics.dnsRcodeLabel(rcode) == "NOERROR")
    }
}
