package io.github.pandyasmit.yorhal.siqor.model

import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme

enum class SiqorTab(val label: String) {
    HOME("HOME"),
    SCAN("SCAN"),
    NET("NET"),
    HOTSPOT("HOTSPOT"),
    SETTINGS("SET"),
}

enum class Band(val key: String, val label: String) {
    GHZ_2_4("2.4", "2.4 GHz"),
    GHZ_5("5", "5 GHz"),
    GHZ_6("6", "6 GHz"),
    UNKNOWN("?", "Unknown"),
}

enum class ScanFilter(val label: String) {
    ALL("ALL"),
    BAND_2_4("2.4"),
    BAND_5("5"),
    BAND_6("6"),
    OPEN("OPEN"),
    HIDDEN("HIDDEN"),
}

enum class Severity { OK, INFO, WARN, ERR }

enum class SecurityType(val label: String, val qrType: String) {
    WPA3("WPA3", "SAE"),
    WPA2_WPA3("WPA2/3", "WPA"),
    WPA2("WPA2", "WPA"),
    WPA("WPA", "WPA"),
    WEP("WEP", "WEP"),
    OWE("OWE", "nopass"),
    OPEN("OPEN", "nopass"),
}

data class RawIe(
    val id: Int,
    val bytes: ByteArray,
    val idExt: Int = 0,
)

data class IeSummary(
    val security: SecurityType = SecurityType.OPEN,
    val hasTkip: Boolean = false,
    val hasCcmp: Boolean = false,
    val hasGcmp: Boolean = false,
    val pmfCapable: Boolean = false,
    val pmfRequired: Boolean = false,
    val supports11r: Boolean = false,
    val supports11k: Boolean = false,
    val supports11v: Boolean = false,
    val wpsEnabled: Boolean = false,
    val wpsConfigured: Boolean = false,
    val bssStationCount: Int? = null,
    val bssChannelUtilizationPct: Int? = null,
    val wifiStandardLabel: String = "Wi-Fi",
    val cipherSummary: String = "",
)

data class WifiNetwork(
    val bssid: String,
    val ssid: String,
    val isHidden: Boolean,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val centerFreq0Mhz: Int,
    val channel: Int,
    val band: Band,
    val channelWidthMhz: Int,
    val capabilities: String,
    val ie: IeSummary,
    val vendor: String,
    val isRandomizedMac: Boolean,
    val isDfs: Boolean,
    val isPsc6Ghz: Boolean,
    val wifiStandard: String,
    val lastSeenMs: Long,
)

data class ConnectedLink(
    val isConnected: Boolean = false,
    val ssid: String = "",
    val bssid: String = "",
    val rssiDbm: Int = -127,
    val linkSpeedMbps: Int = -1,
    val txLinkSpeedMbps: Int = -1,
    val rxLinkSpeedMbps: Int = -1,
    val frequencyMhz: Int = 0,
    val channel: Int = 0,
    val band: Band = Band.UNKNOWN,
    val channelWidthMhz: Int = 20,
    val wifiStandard: String = "—",
    val ipv4: String = "—",
    val gateway: String = "—",
    val dnsServers: List<String> = emptyList(),
    val subnetPrefix: Int = 0,
    val isMetered: Boolean = false,
    val security: SecurityType = SecurityType.OPEN,
    val vendor: String = "Unknown",
    val interfaceName: String = "",
    val hasInternet: Boolean = false,
)

data class ChannelRecommendation(
    val band: Band,
    val channel: Int,
    val centerFreqMhz: Int,
    val score: Int,
    val overlappingAps: Int,
    val coChannelAps: Int,
    val isDfs: Boolean = false,
    val isPsc: Boolean = false,
    val note: String = "",
)

data class ChannelOverlapStats(
    val band: Band,
    val connectedChannel: Int?,
    val coChannelCount: Int,
    val adjacentCount: Int,
    val recommendations: List<ChannelRecommendation>,
    val bestChannel: ChannelRecommendation?,
)

data class SecurityFinding(
    val id: String,
    val severity: Severity,
    val title: String,
    val detail: String,
    val bssid: String = "",
)

data class HealthReport(
    val score: Int,
    val grade: String,
    val summary: String,
    val tips: List<String>,
)

data class ScanThrottleState(
    val usedInWindow: Int = 0,
    val maxPerWindow: Int = 4,
    val nextSlotInSeconds: Int = 0,
    val lastScanMs: Long = 0L,
    val lastScanSucceeded: Boolean = true,
)

data class HotspotClient(
    val ip: String,
    val hostName: String,
    val vendor: String,
    val serviceHint: String = "",
    val isReachable: Boolean = true,
    val latencyMs: Int? = null,
)

data class HotspotSnapshot(
    val isActive: Boolean = false,
    val interfaceName: String = "",
    val localIp: String = "",
    val subnetCidr: String = "",
    val txBytesSession: Long = 0L,
    val rxBytesSession: Long = 0L,
    val txRateBps: Long = 0L,
    val rxRateBps: Long = 0L,
    val uptimeSeconds: Long = 0L,
    val batteryPct: Int = -1,
    val isCharging: Boolean = false,
    val tempCelsius: Float = 0f,
    val startedAtMs: Long = 0L,
    val sourceLabel: String = "System Hotspot",
    val alertActive: String = "",
    val sessionTag: String = "General",
    val peakTempCelsius: Float = 0f,
    val minBatteryPct: Int = -1,
)

data class LocalOnlyHotspotState(
    val isStarting: Boolean = false,
    val isRunning: Boolean = false,
    val ssid: String = "",
    val passphrase: String = "",
    val bandLabel: String = "",
    val error: String = "",
)

data class HotspotSession(
    val id: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val txBytes: Long,
    val rxBytes: Long,
    val peakRateBps: Long,
    val interfaceName: String,
    val mode: String,
    val endReason: String,
    val tag: String = "General",
    val peakTempCelsius: Float = 0f,
    val minBatteryPct: Int = -1,
)

data class SavedHotspotProfile(
    val ssid: String = "",
    val security: SecurityType = SecurityType.WPA2,
    val hasPassword: Boolean = false,
    val updatedAtMs: Long = 0L,
)

data class SavedWifiCredential(
    val ssid: String,
    val password: String,
    val security: SecurityType,
    val updatedAtMs: Long,
)

data class SiqorPrefs(
    val tacticalTheme: TacticalTheme = TacticalTheme.MONO,
    val cornerStyle: CornerStyle = CornerStyle.CHAMFER,
    val semanticSignals: Boolean = true,
    val scanlines: Boolean = false,
    val hideWeakOnGraph: Boolean = true,
    val dataCapMb: Int = 2048,
    val lowBatteryAlertPct: Int = 20,
    val highTempAlertC: Int = 42,
    val idleAlertMinutes: Int = 15,
    val alertsEnabled: Boolean = true,
    val watchdogAutoPromptDismissed: Boolean = false,
    val autoPollSeconds: Int = 5,
    val showTechnicalDetails: Boolean = false,
)
