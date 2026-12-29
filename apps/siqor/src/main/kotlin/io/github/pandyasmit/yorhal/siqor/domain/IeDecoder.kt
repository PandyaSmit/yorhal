package io.github.pandyasmit.yorhal.siqor.domain

import io.github.pandyasmit.yorhal.siqor.model.IeSummary
import io.github.pandyasmit.yorhal.siqor.model.RawIe
import io.github.pandyasmit.yorhal.siqor.model.SecurityType

/**
 * Pure-Kotlin 802.11 Information Element (IE) decoder.
 * Extracts RSN ciphers/AKMs/PMF, BSS Load (IE 11), Mobility Domain 11r (IE 54),
 * RM Enabled Capabilities 11k (IE 70), Extended Capabilities 11v BSS Transition (IE 127),
 * and WPS Vendor Specific IE (221, OUI 00:50:F2:04).
 */
object IeDecoder {

    private const val IE_BSS_LOAD = 11
    private const val IE_RSN = 48
    private const val IE_MOBILITY_DOMAIN_11R = 54
    private const val IE_RM_CAPABILITIES_11K = 70
    private const val IE_EXTENDED_CAP_11V = 127
    private const val IE_VENDOR_SPECIFIC = 221

    fun decode(capabilities: String, ies: List<RawIe>, standardLabel: String = "Wi-Fi"): IeSummary {
        var hasTkip = capabilities.contains("TKIP", ignoreCase = true)
        var hasCcmp = capabilities.contains("CCMP", ignoreCase = true)
        var hasGcmp = capabilities.contains("GCMP", ignoreCase = true)
        var pmfCapable = false
        var pmfRequired = false
        var hasSae = capabilities.contains("SAE", ignoreCase = true) ||
            capabilities.contains("WPA3", ignoreCase = true)
        var hasPsk = capabilities.contains("PSK", ignoreCase = true) ||
            capabilities.contains("WPA2", ignoreCase = true) ||
            capabilities.contains("WPA-", ignoreCase = true)
        var hasOwe = capabilities.contains("OWE", ignoreCase = true)
        var hasWep = capabilities.contains("WEP", ignoreCase = true)
        var hasWps = capabilities.contains("WPS", ignoreCase = true)
        var wpsConfigured = false
        var supports11r = false
        var supports11k = false
        var supports11v = false
        var stationCount: Int? = null
        var channelUtilPct: Int? = null

        val ciphers = linkedSetOf<String>()

        for (ie in ies) {
            val b = ie.bytes
            when (ie.id) {
                IE_BSS_LOAD -> {
                    if (b.size >= 3) {
                        stationCount = u16le(b, 0)
                        val utilRaw = u8(b, 2)
                        channelUtilPct = ((utilRaw * 100f) / 255f).toInt().coerceIn(0, 100)
                    }
                }
                IE_MOBILITY_DOMAIN_11R -> {
                    if (b.size >= 3) supports11r = true
                }
                IE_RM_CAPABILITIES_11K -> {
                    if (b.isNotEmpty() && (u8(b, 0) and 0x7E) != 0) supports11k = true
                }
                IE_EXTENDED_CAP_11V -> {
                    // Octet 2 (index 2), bit 3 (0x08) = BSS Transition Management (802.11v)
                    if (b.size >= 3 && (u8(b, 2) and 0x08) != 0) supports11v = true
                }
                IE_RSN -> {
                    parseRsn(b)?.let { rsn ->
                        hasTkip = hasTkip || rsn.hasTkip
                        hasCcmp = hasCcmp || rsn.hasCcmp
                        hasGcmp = hasGcmp || rsn.hasGcmp
                        pmfCapable = pmfCapable || rsn.pmfCapable
                        pmfRequired = pmfRequired || rsn.pmfRequired
                        hasSae = hasSae || rsn.hasSae
                        hasPsk = hasPsk || rsn.hasPsk
                        hasOwe = hasOwe || rsn.hasOwe
                        supports11r = supports11r || rsn.hasFtAkm
                        ciphers.addAll(rsn.ciphers)
                    }
                }
                IE_VENDOR_SPECIFIC -> {
                    // WPS: OUI 00:50:F2 type 0x04
                    if (b.size >= 4 && u8(b, 0) == 0x00 && u8(b, 1) == 0x50 && u8(b, 2) == 0xF2 && u8(b, 3) == 0x04) {
                        hasWps = true
                        wpsConfigured = parseWpsConfigured(b, 4)
                    }
                }
            }
        }

        val security = when {
            hasOwe && !hasPsk && !hasSae -> SecurityType.OWE
            hasSae && hasPsk -> SecurityType.WPA2_WPA3
            hasSae -> SecurityType.WPA3
            capabilities.contains("WPA2", ignoreCase = true) || (hasPsk && hasCcmp) -> SecurityType.WPA2
            capabilities.contains("WPA", ignoreCase = true) || hasPsk -> SecurityType.WPA
            hasWep -> SecurityType.WEP
            else -> SecurityType.OPEN
        }

        if (ciphers.isEmpty()) {
            if (hasGcmp) ciphers.add("GCMP")
            if (hasCcmp) ciphers.add("CCMP")
            if (hasTkip) ciphers.add("TKIP")
        }

        return IeSummary(
            security = security,
            hasTkip = hasTkip,
            hasCcmp = hasCcmp,
            hasGcmp = hasGcmp,
            pmfCapable = pmfCapable,
            pmfRequired = pmfRequired,
            supports11r = supports11r,
            supports11k = supports11k,
            supports11v = supports11v,
            wpsEnabled = hasWps,
            wpsConfigured = wpsConfigured,
            bssStationCount = stationCount,
            bssChannelUtilizationPct = channelUtilPct,
            wifiStandardLabel = standardLabel,
            cipherSummary = ciphers.joinToString("/"),
        )
    }

    private data class RsnResult(
        val hasTkip: Boolean,
        val hasCcmp: Boolean,
        val hasGcmp: Boolean,
        val pmfCapable: Boolean,
        val pmfRequired: Boolean,
        val hasSae: Boolean,
        val hasPsk: Boolean,
        val hasOwe: Boolean,
        val hasFtAkm: Boolean,
        val ciphers: List<String>,
    )

    private fun parseRsn(b: ByteArray): RsnResult? {
        if (b.size < 8) return null
        var idx = 0
        // Version (2 bytes, should be 1)
        val version = u16le(b, idx)
        if (version != 1) return null
        idx += 2

        // Group data cipher suite (4 bytes)
        var hasTkip = false
        var hasCcmp = false
        var hasGcmp = false
        val ciphers = linkedSetOf<String>()

        fun recordCipher(type: Int) {
            when (type) {
                2 -> { hasTkip = true; ciphers.add("TKIP") }
                4 -> { hasCcmp = true; ciphers.add("CCMP") }
                8, 9 -> { hasGcmp = true; ciphers.add("GCMP") }
                10 -> { hasCcmp = true; ciphers.add("CCMP-256") }
            }
        }

        if (idx + 4 > b.size) return null
        if (isRsnOui(b, idx)) recordCipher(u8(b, idx + 3))
        idx += 4

        // Pairwise cipher suites
        if (idx + 2 > b.size) return null
        val pairwiseCount = u16le(b, idx)
        idx += 2
        if (pairwiseCount > 32 || idx + pairwiseCount * 4 > b.size) return null
        repeat(pairwiseCount) {
            if (isRsnOui(b, idx)) recordCipher(u8(b, idx + 3))
            idx += 4
        }

        // AKM suites
        var hasSae = false
        var hasPsk = false
        var hasOwe = false
        var hasFtAkm = false
        if (idx + 2 <= b.size) {
            val akmCount = u16le(b, idx)
            idx += 2
            if (akmCount <= 32 && idx + akmCount * 4 <= b.size) {
                repeat(akmCount) {
                    if (isRsnOui(b, idx)) {
                        when (u8(b, idx + 3)) {
                            2, 4, 6 -> hasPsk = true
                            3, 4, 9, 13 -> hasFtAkm = true
                            8, 9, 24 -> hasSae = true
                            18 -> hasOwe = true
                        }
                        if (u8(b, idx + 3) == 4) hasFtAkm = true
                    }
                    idx += 4
                }
            }
        }

        // RSN Capabilities (2 bytes)
        var pmfRequired = false
        var pmfCapable = false
        if (idx + 2 <= b.size) {
            val caps = u16le(b, idx)
            pmfRequired = (caps and (1 shl 6)) != 0
            pmfCapable = (caps and (1 shl 7)) != 0
        }

        return RsnResult(
            hasTkip = hasTkip,
            hasCcmp = hasCcmp,
            hasGcmp = hasGcmp,
            pmfCapable = pmfCapable,
            pmfRequired = pmfRequired,
            hasSae = hasSae,
            hasPsk = hasPsk,
            hasOwe = hasOwe,
            hasFtAkm = hasFtAkm,
            ciphers = ciphers.toList(),
        )
    }

    private fun parseWpsConfigured(b: ByteArray, start: Int): Boolean {
        var idx = start
        while (idx + 4 <= b.size) {
            val attrType = u16be(b, idx)
            val attrLen = u16be(b, idx + 2)
            idx += 4
            if (idx + attrLen > b.size) break
            // 0x1044 = Wi-Fi Protected Setup State (1 = unconfigured, 2 = configured)
            if (attrType == 0x1044 && attrLen >= 1) {
                return u8(b, idx) == 2
            }
            idx += attrLen
        }
        return false
    }

    private fun isRsnOui(b: ByteArray, offset: Int): Boolean =
        u8(b, offset) == 0x00 && u8(b, offset + 1) == 0x0F && u8(b, offset + 2) == 0xAC

    private fun u8(b: ByteArray, offset: Int): Int = b[offset].toInt() and 0xFF
    private fun u16le(b: ByteArray, offset: Int): Int = u8(b, offset) or (u8(b, offset + 1) shl 8)
    private fun u16be(b: ByteArray, offset: Int): Int = (u8(b, offset) shl 8) or u8(b, offset + 1)
}
