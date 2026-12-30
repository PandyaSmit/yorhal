package io.github.pandyasmit.yorhal.karvo.model

import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme

enum class KarvoTab(val label: String) {
    HOME("HOME"),
    FILES("FILES"),
    HISTORY("LOG"),
    SETTINGS("SET"),
}

enum class NetworkMode(val label: String) {
    WIFI("WI-FI"),
    HOTSPOT("HOTSPOT"),
}

enum class HotspotMode {
    OFF,
    STARTING,
    LOCAL_ONLY,
    MANUAL_EXISTING,
    ERROR,
}

enum class SessionStatus {
    PENDING,
    APPROVED,
    REVOKED,
}

enum class TransferDirection(val label: String) {
    SEND("OUT"),
    RECEIVE("IN"),
}

enum class TransferStatus(val label: String) {
    ACTIVE("LIVE"),
    COMPLETED("DONE"),
    ABORTED("STOPPED"),
    FAILED("FAILED"),
}

data class InterfaceAddr(
    val iface: String,
    val ip: String,
    val isHotspotLikely: Boolean = false,
)

data class DeviceSession(
    val id: String,
    val deviceName: String,
    val userAgent: String,
    val remoteIp: String,
    val verifyCode: String,
    val status: SessionStatus,
    val createdAtMs: Long,
    val lastSeenAtMs: Long,
)

data class SharedFileItem(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val fromFolder: Boolean,
    val uriString: String = "",
)

data class ActiveTransfer(
    val id: String,
    val fileName: String,
    val direction: TransferDirection,
    val deviceName: String,
    val totalBytes: Long,
    val transferredBytes: Long,
    val bytesPerSec: Long,
    val status: TransferStatus,
    val startedAtMs: Long,
)

data class TransferRecord(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val direction: TransferDirection,
    val deviceName: String,
    val timestampMs: Long,
    val status: TransferStatus,
    val error: String = "",
)

data class KarvoPrefs(
    val port: Int = 8443,
    val deviceName: String = "Karvo Android",
    val autoApproveSameDevice: Boolean = false,
    val receivedFolderUri: String = "",
    val receivedFolderLabel: String = "",
    val sharedFolderUri: String = "",
    val sharedFolderLabel: String = "",
    val tacticalTheme: TacticalTheme = TacticalTheme.MONO,
    val cornerStyle: CornerStyle = CornerStyle.CHAMFER,
    val semanticSignals: Boolean = true,
    val scanlines: Boolean = false,
)

data class HotspotSnapshot(
    val mode: HotspotMode = HotspotMode.OFF,
    val ssid: String = "",
    val password: String = "",
    val errorMessage: String = "",
)

data class KarvoUiState(
    val activeTab: KarvoTab = KarvoTab.HOME,
    val networkMode: NetworkMode = NetworkMode.WIFI,
    val serverRunning: Boolean = false,
    val port: Int = 8443,
    val pairingSecret: String = "",
    val interfaces: List<InterfaceAddr> = emptyList(),
    val selectedIp: String = "",
    val hotspot: HotspotSnapshot = HotspotSnapshot(),
    val sessions: List<DeviceSession> = emptyList(),
    val activeTransfers: List<ActiveTransfer> = emptyList(),
    val sharedFiles: List<SharedFileItem> = emptyList(),
    val history: List<TransferRecord> = emptyList(),
    val freeBytes: Long = -1L,
    val prefs: KarvoPrefs = KarvoPrefs(),
    val toast: String? = null,
) {
    val activeUrl: String
        get() = if (selectedIp.isNotBlank() && serverRunning) {
            "http://$selectedIp:$port"
        } else {
            ""
        }

    val pairingUrl: String
        get() = if (activeUrl.isNotBlank() && pairingSecret.isNotBlank()) {
            "$activeUrl/#pair=$pairingSecret"
        } else {
            ""
        }
}
