package io.github.pandyasmit.yorhal.siqor.domain

import io.github.pandyasmit.yorhal.siqor.model.DnsRecord
import io.github.pandyasmit.yorhal.siqor.model.DnsRecordType
import io.github.pandyasmit.yorhal.siqor.model.PingSample
import io.github.pandyasmit.yorhal.siqor.model.PingStats
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.nio.charset.StandardCharsets
import kotlin.math.abs

/**
 * Pure-Kotlin network diagnostic helpers:
 * - RFC 1035 DNS wire query builder & response decoder (A, AAAA, CNAME, MX, TXT + name compression)
 * - IEEE Wake-on-LAN magic packet builder & strict MAC validation
 * - Ping & RFC-style consecutive jitter math
 * - IPv4 subnet / broadcast calculation & TCP service labels
 */
object NetDiagnostics {

    val COMMON_SERVICE_PORTS: List<Pair<Int, String>> = listOf(
        22 to "SSH",
        53 to "DNS",
        80 to "HTTP",
        443 to "HTTPS",
        445 to "SMB",
        554 to "RTSP",
        631 to "IPP",
        3389 to "RDP",
        8080 to "ALT-HTTP",
        62078 to "APPLE",
    )

    fun serviceLabelForPort(port: Int): String =
        COMMON_SERVICE_PORTS.firstOrNull { it.first == port }?.second ?: "TCP:$port"

    fun normalizeMac(raw: String): String? {
        val hex = raw.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }
        if (hex.length != 12) return null
        return (0 until 12 step 2).joinToString(":") { hex.substring(it, it + 2) }
    }

    fun parseMacBytes(raw: String): ByteArray {
        val norm = normalizeMac(raw) ?: throw IllegalArgumentException("Enter a valid 6-byte MAC address (e.g., AA:BB:CC:DD:EE:FF).")
        return norm.split(":").map { it.toInt(16).toByte() }.toByteArray()
    }

    /** Builds a standard 102-byte Wake-on-LAN magic packet (6x 0xFF + 16x target MAC). */
    fun buildWolMagicPacket(mac: String): ByteArray {
        val macBytes = parseMacBytes(mac)
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (rep in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + rep * 6, 6)
        }
        return packet
    }

    /** Returns broadcast IPv4 string for a given host IPv4 and CIDR prefix (defaults to /24). */
    fun computeBroadcastIpv4(ipv4: String, prefixLength: Int): String {
        val parts = ipv4.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return "255.255.255.255"
        val prefix = prefixLength.coerceIn(0, 32)
        val ipInt = (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
        val mask = if (prefix == 0) 0 else (-1 shl (32 - prefix))
        val bcast = ipInt or mask.inv()
        return "${(bcast ushr 24) and 0xFF}.${(bcast ushr 16) and 0xFF}.${(bcast ushr 8) and 0xFF}.${bcast and 0xFF}"
    }

    /** Returns CIDR label rounded nicely to /24 for mobile subnet scanning. */
    fun scanPrefixBase(ipv4: String): String? {
        val parts = ipv4.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return null
        return "${parts[0]}.${parts[1]}.${parts[2]}"
    }

    fun computePingStats(samples: List<PingSample>): PingStats {
        if (samples.isEmpty()) return PingStats()
        val ok = samples.mapNotNull { it.rttMs }
        val sent = samples.size
        val recv = ok.size
        val loss = ((sent - recv) * 100.0) / sent
        if (ok.isEmpty()) return PingStats(sent = sent, received = 0, lossPct = 100.0)
        val min = ok.minOrNull() ?: 0.0
        val max = ok.maxOrNull() ?: 0.0
        val avg = ok.average()
        val jitter = if (ok.size >= 2) {
            var sumDiff = 0.0
            for (i in 1 until ok.size) {
                sumDiff += abs(ok[i] - ok[i - 1])
            }
            sumDiff / (ok.size - 1)
        } else {
            0.0
        }
        return PingStats(
            sent = sent,
            received = recv,
            lossPct = loss,
            minMs = min,
            avgMs = avg,
            maxMs = max,
            jitterMs = jitter,
        )
    }

    fun computeMbps(bytes: Long, elapsedMs: Long): Double {
        if (bytes <= 0L || elapsedMs <= 0L) return 0.0
        return (bytes * 8.0) / (elapsedMs / 1000.0) / 1_000_000.0
    }

    /** Encodes a standard recursive RFC 1035 DNS query packet. */
    fun encodeDnsQuery(domain: String, type: DnsRecordType, txId: Int = 0x1A2B): ByteArray {
        val clean = domain.trim().trimEnd('.')
        require(clean.isNotBlank() && clean.length <= 253) { "Enter a valid domain name." }
        val out = ByteArrayOutputStream(64)
        // Header (12 bytes): ID, Flags (RD=1 -> 0x0100), QDCOUNT=1, AN/NS/AR=0
        writeU16(out, txId and 0xFFFF)
        writeU16(out, 0x0100)
        writeU16(out, 1)
        writeU16(out, 0)
        writeU16(out, 0)
        writeU16(out, 0)
        // QNAME labels
        for (label in clean.split('.')) {
            val bytes = label.toByteArray(StandardCharsets.US_ASCII)
            require(bytes.isNotEmpty() && bytes.size <= 63) { "Invalid domain label: $label" }
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        // QTYPE, QCLASS=IN (1)
        writeU16(out, type.code)
        writeU16(out, 1)
        return out.toByteArray()
    }

    /** Decodes RCODE and Answer records from a raw RFC 1035 DNS response packet. */
    fun decodeDnsResponse(packet: ByteArray): Pair<Int, List<DnsRecord>> {
        if (packet.size < 12) return -1 to emptyList()
        val flags = u16be(packet, 2)
        val rcode = flags and 0x0F
        val qdCount = u16be(packet, 4)
        val anCount = u16be(packet, 6)
        var offset = 12

        // Skip questions
        repeat(qdCount) {
            val (_, next) = readDnsName(packet, offset) ?: return rcode to emptyList()
            offset = next + 4 // QTYPE + QCLASS
            if (offset > packet.size) return rcode to emptyList()
        }

        val records = mutableListOf<DnsRecord>()
        repeat(anCount) {
            val (name, afterName) = readDnsName(packet, offset) ?: return rcode to records
            if (afterName + 10 > packet.size) return rcode to records
            val rType = u16be(packet, afterName)
            val rClass = u16be(packet, afterName + 2)
            val ttl = u32be(packet, afterName + 4)
            val rdLen = u16be(packet, afterName + 8)
            val rdStart = afterName + 10
            val rdEnd = rdStart + rdLen
            if (rdEnd > packet.size) return rcode to records

            if (rClass == 1) {
                val (typeLabel, value) = when (rType) {
                    1 -> "A" to if (rdLen == 4) {
                        "${u8(packet, rdStart)}.${u8(packet, rdStart + 1)}.${u8(packet, rdStart + 2)}.${u8(packet, rdStart + 3)}"
                    } else "?"
                    28 -> "AAAA" to if (rdLen == 16) {
                        runCatching {
                            InetAddress.getByAddress(packet.copyOfRange(rdStart, rdEnd)).hostAddress ?: "?"
                        }.getOrDefault("?")
                    } else "?"
                    5 -> "CNAME" to (readDnsName(packet, rdStart)?.first ?: "?")
                    15 -> {
                        if (rdLen >= 3) {
                            val pref = u16be(packet, rdStart)
                            val exch = readDnsName(packet, rdStart + 2)?.first ?: "?"
                            "MX" to "$pref $exch"
                        } else "MX" to "?"
                    }
                    16 -> "TXT" to decodeTxtRdata(packet, rdStart, rdEnd)
                    else -> "TYPE$rType" to "$rdLen bytes"
                }
                records.add(DnsRecord(name = name, type = typeLabel, ttlSeconds = ttl, value = value))
            }
            offset = rdEnd
        }
        return rcode to records
    }

    fun dnsRcodeLabel(rcode: Int): String = when (rcode) {
        0 -> "NOERROR"
        1 -> "FORMERR"
        2 -> "SERVFAIL"
        3 -> "NXDOMAIN"
        4 -> "NOTIMP"
        5 -> "REFUSED"
        else -> "ERR($rcode)"
    }

    private fun readDnsName(packet: ByteArray, start: Int): Pair<String, Int>? {
        val labels = mutableListOf<String>()
        var idx = start
        var endPos = -1
        var jumped = false
        var guard = 0
        while (idx < packet.size && guard < 64) {
            guard++
            val len = u8(packet, idx)
            if (len == 0) {
                if (!jumped) endPos = idx + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (idx + 1 >= packet.size) return null
                val ptr = ((len and 0x3F) shl 8) or u8(packet, idx + 1)
                if (!jumped) endPos = idx + 2
                idx = ptr
                jumped = true
                continue
            }
            idx++
            if (idx + len > packet.size) return null
            labels.add(String(packet, idx, len, StandardCharsets.US_ASCII))
            idx += len
        }
        val finalOffset = if (endPos >= 0) endPos else idx
        return labels.joinToString(".") to finalOffset
    }

    private fun decodeTxtRdata(packet: ByteArray, start: Int, end: Int): String {
        val parts = mutableListOf<String>()
        var idx = start
        while (idx < end) {
            val len = u8(packet, idx)
            idx++
            if (idx + len > end) break
            parts.add(String(packet, idx, len, StandardCharsets.UTF_8))
            idx += len
        }
        return parts.joinToString("")
    }

    private fun writeU16(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun u8(b: ByteArray, o: Int): Int = b[o].toInt() and 0xFF
    private fun u16be(b: ByteArray, o: Int): Int = (u8(b, o) shl 8) or u8(b, o + 1)
    private fun u32be(b: ByteArray, o: Int): Long =
        (u8(b, o).toLong() shl 24) or
            (u8(b, o + 1).toLong() shl 16) or
            (u8(b, o + 2).toLong() shl 8) or
            u8(b, o + 3).toLong()
}
