package io.github.pandyasmit.yorhal.siqor.domain

import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ChannelOverlapStats
import io.github.pandyasmit.yorhal.siqor.model.ChannelRecommendation
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin 802.11 frequency/channel math, overlap calculation (CCI/ACI),
 * and DFS/PSC-aware best-channel recommendation engine across 2.4 / 5 / 6 GHz.
 */
object ChannelAnalyzer {

    val NON_OVERLAPPING_24 = listOf(1, 6, 11)

    val CHANNELS_5_NON_DFS = listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)
    val CHANNELS_5_DFS = listOf(52, 56, 60, 64, 100, 104, 108, 112, 116, 120, 124, 128, 132, 136, 140, 144)

    /** 6 GHz Preferred Scanning Channels (PSC): 5, 21, 37, ..., 229. */
    val PSC_CHANNELS_6GHZ = (5..229 step 16).toList()

    fun bandFromFrequency(freqMhz: Int): Band = when (freqMhz) {
        in 2400..2500 -> Band.GHZ_2_4
        in 4900..5925 -> Band.GHZ_5
        in 5926..7125 -> Band.GHZ_6
        else -> Band.UNKNOWN
    }

    fun channelFromFrequency(freqMhz: Int): Int = when (freqMhz) {
        2484 -> 14
        in 2412..2472 -> (freqMhz - 2407) / 5
        in 5000..5900 -> (freqMhz - 5000) / 5
        in 5955..7115 -> (freqMhz - 5950) / 5
        else -> 0
    }

    fun frequencyFromChannel(band: Band, channel: Int): Int = when (band) {
        Band.GHZ_2_4 -> if (channel == 14) 2484 else 2407 + channel * 5
        Band.GHZ_5 -> 5000 + channel * 5
        Band.GHZ_6 -> 5950 + channel * 5
        Band.UNKNOWN -> 0
    }

    fun isDfsChannel(band: Band, channel: Int): Boolean =
        band == Band.GHZ_5 && channel in CHANNELS_5_DFS

    fun isPsc6Ghz(band: Band, channel: Int): Boolean =
        band == Band.GHZ_6 && channel in PSC_CHANNELS_6GHZ

    fun halfWidthMhz(widthMhz: Int): Float = max(widthMhz, 20) / 2f

    /** Effective center frequency accounting for wide 40/80/160/320 MHz channels. */
    fun effectiveCenterFreqMhz(network: WifiNetwork): Int =
        if (network.centerFreq0Mhz > 0 && abs(network.centerFreq0Mhz - network.frequencyMhz) <= 160) {
            network.centerFreq0Mhz
        } else {
            network.frequencyMhz
        }

    fun doRangesOverlap(centerA: Float, widthA: Int, centerB: Float, widthB: Int): Boolean {
        val halfA = halfWidthMhz(widthA)
        val halfB = halfWidthMhz(widthB)
        return abs(centerA - centerB) < (halfA + halfB)
    }

    fun overlapAmountMhz(centerA: Float, widthA: Int, centerB: Float, widthB: Int): Float {
        val halfA = halfWidthMhz(widthA)
        val halfB = halfWidthMhz(widthB)
        return max(0f, (halfA + halfB) - abs(centerA - centerB))
    }

    /** Convert RSSI (-100..-30 dBm) into linear interference weight. */
    fun rssiWeight(rssiDbm: Int): Float {
        val clamped = rssiDbm.coerceIn(-100, -25)
        return ((clamped + 100f) / 70f).pow(1.4f)
    }

    fun analyzeBand(
        band: Band,
        networks: List<WifiNetwork>,
        connectedChannel: Int?,
        connectedBssid: String?,
        includeDfs: Boolean = true,
    ): ChannelOverlapStats {
        val bandAps = networks.filter { it.band == band }
        val otherAps = bandAps.filter { connectedBssid.isNullOrBlank() || !it.bssid.equals(connectedBssid, ignoreCase = true) }

        var coChannel = 0
        var adjacent = 0
        if (connectedChannel != null && connectedChannel > 0) {
            val connectedFreq = frequencyFromChannel(band, connectedChannel).toFloat()
            val connectedWidth = bandAps
                .firstOrNull { !connectedBssid.isNullOrBlank() && it.bssid.equals(connectedBssid, ignoreCase = true) }
                ?.channelWidthMhz ?: 20
            for (ap in otherAps) {
                val apCenter = effectiveCenterFreqMhz(ap).toFloat()
                if (ap.channel == connectedChannel) {
                    coChannel++
                } else if (doRangesOverlap(connectedFreq, connectedWidth, apCenter, ap.channelWidthMhz)) {
                    adjacent++
                }
            }
        }

        val candidates = when (band) {
            Band.GHZ_2_4 -> NON_OVERLAPPING_24
            Band.GHZ_5 -> if (includeDfs) CHANNELS_5_NON_DFS + CHANNELS_5_DFS else CHANNELS_5_NON_DFS
            Band.GHZ_6 -> PSC_CHANNELS_6GHZ
            Band.UNKNOWN -> emptyList()
        }

        val recs = candidates.map { ch ->
            val center = frequencyFromChannel(band, ch)
            var penalty = 0f
            var cci = 0
            var ov = 0
            for (ap in otherAps) {
                val apCenter = effectiveCenterFreqMhz(ap).toFloat()
                val overlap = overlapAmountMhz(center.toFloat(), 20, apCenter, ap.channelWidthMhz)
                if (ap.channel == ch) {
                    cci++
                    penalty += 18f * rssiWeight(ap.rssiDbm) + 4f
                } else if (overlap > 0f) {
                    ov++
                    val fraction = (overlap / 20f).coerceIn(0f, 1f)
                    penalty += 13f * fraction * rssiWeight(ap.rssiDbm)
                }
            }
            val dfs = isDfsChannel(band, ch)
            val psc = isPsc6Ghz(band, ch)
            if (dfs) penalty += 10f // Slight preference for non-DFS to avoid radar switch delays
            val score = (100f - penalty).roundToInt().coerceIn(0, 100)
            val note = buildString {
                if (cci == 0 && ov == 0) append("Clear")
                else {
                    if (cci > 0) append("$cci co-ch")
                    if (cci > 0 && ov > 0) append(", ")
                    if (ov > 0) append("$ov overlap")
                }
                if (dfs) append(" · DFS")
                if (psc) append(" · PSC")
            }
            ChannelRecommendation(
                band = band,
                channel = ch,
                centerFreqMhz = center,
                score = score,
                overlappingAps = ov,
                coChannelAps = cci,
                isDfs = dfs,
                isPsc = psc,
                note = note,
            )
        }.sortedWith(compareByDescending<ChannelRecommendation> { it.score }.thenBy { it.isDfs }.thenBy { it.channel })

        return ChannelOverlapStats(
            band = band,
            connectedChannel = connectedChannel,
            coChannelCount = coChannel,
            adjacentCount = adjacent,
            recommendations = recs,
            bestChannel = recs.firstOrNull(),
        )
    }

    /** Normalized bell curve y in [0..1] for drawing width-accurate channel spectrum shapes. */
    fun spectrumCurveY(freqMhz: Float, centerFreqMhz: Float, widthMhz: Int): Float {
        val half = halfWidthMhz(widthMhz)
        val dist = abs(freqMhz - centerFreqMhz)
        if (dist >= half) return 0f
        val norm = dist / half
        return (1f - norm.pow(2.2f)).coerceIn(0f, 1f)
    }

    fun bandRangeMhz(band: Band): ClosedFloatingPointRange<Float> = when (band) {
        Band.GHZ_2_4 -> 2400f..2484f
        Band.GHZ_5 -> 5170f..5835f
        Band.GHZ_6 -> 5945f..7125f
        Band.UNKNOWN -> 2400f..2484f
    }

    fun wifiStandardLabel(standardInt: Int): String = when (standardInt) {
        1 -> "Wi-Fi 1 (b/a)"
        2 -> "Wi-Fi 2 (b)"
        3 -> "Wi-Fi 3 (g)"
        4 -> "Wi-Fi 4 (n)"
        5 -> "Wi-Fi 5 (ac)"
        6 -> "Wi-Fi 6 (ax)"
        7 -> "Wi-Fi 6 (ax)" // legacy/alias safe
        8 -> "Wi-Fi 7 (be)"
        else -> "Wi-Fi"
    }

    fun channelWidthLabel(widthMhz: Int): String = "${widthMhz} MHz"

    fun signalQualityLabel(rssiDbm: Int): String = when {
        rssiDbm >= -50 -> "Excellent"
        rssiDbm >= -60 -> "Strong"
        rssiDbm >= -67 -> "Good"
        rssiDbm >= -75 -> "Fair"
        rssiDbm >= -85 -> "Weak"
        else -> "Very Weak"
    }

    fun signalBars(rssiDbm: Int): Int = when {
        rssiDbm >= -55 -> 4
        rssiDbm >= -67 -> 3
        rssiDbm >= -78 -> 2
        rssiDbm >= -88 -> 1
        else -> 0
    }
}
