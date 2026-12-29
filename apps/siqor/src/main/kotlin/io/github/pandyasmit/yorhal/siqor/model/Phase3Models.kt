package io.github.pandyasmit.yorhal.siqor.model

data class RoamingEvent(
    val id: String,
    val timestampMs: Long,
    val ssid: String,
    val fromBssid: String,
    val toBssid: String,
    val fromBand: String,
    val toBand: String,
    val fromChannel: Int,
    val toChannel: Int,
    val fromRssiDbm: Int,
    val toRssiDbm: Int,
    val note: String,
)

data class ChannelSnapshot(
    val id: String,
    val timestampMs: Long,
    val band: Band,
    val apCount: Int,
    val bestChannel: Int,
    val bestScore: Int,
    val coChannelAtCurrent: Int,
    val currentChannel: Int?,
)

data class TracerouteHop(
    val ttl: Int,
    val responderIp: String,
    val rttMs: Double?,
    val reachedTarget: Boolean,
)

val HOTSPOT_SESSION_TAGS = listOf("General", "Office", "Travel", "Backup", "Gaming")

enum class DeviceTrust(val label: String) {
    TRUSTED("TRUSTED"),
    UNKNOWN("UNKNOWN"),
    WATCH("WATCH"),
}

data class SavedDeviceLabel(
    val key: String, // "$scope|$ip"
    val ip: String,
    val scope: String,
    val nickname: String,
    val trust: DeviceTrust,
    val lastSeenMs: Long,
)
