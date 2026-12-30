package io.github.pandyasmit.yorhal.karvo.state

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.karvo.data.HotspotController
import io.github.pandyasmit.yorhal.karvo.data.KarvoRepository
import io.github.pandyasmit.yorhal.karvo.data.NetworkHelper
import io.github.pandyasmit.yorhal.karvo.data.SafStorageBridge
import io.github.pandyasmit.yorhal.karvo.domain.SessionManager
import io.github.pandyasmit.yorhal.karvo.domain.StaticAssetProvider
import io.github.pandyasmit.yorhal.karvo.model.HotspotMode
import io.github.pandyasmit.yorhal.karvo.model.KarvoPrefs
import io.github.pandyasmit.yorhal.karvo.model.KarvoTab
import io.github.pandyasmit.yorhal.karvo.model.KarvoUiState
import io.github.pandyasmit.yorhal.karvo.model.NetworkMode
import io.github.pandyasmit.yorhal.karvo.model.TransferRecord
import io.github.pandyasmit.yorhal.karvo.server.KarvoHttpServer
import io.github.pandyasmit.yorhal.karvo.service.KarvoService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class KarvoViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = KarvoRepository(application)
    private val sessions = SessionManager()
    private val storage = SafStorageBridge(application)
    private val assetProvider = object : StaticAssetProvider {
        override fun openAsset(assetPath: String): ByteArray? = try {
            getApplication<Application>().assets.open(assetPath).use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }

    private val _state = MutableStateFlow(KarvoUiState())
    val state: StateFlow<KarvoUiState> = _state.asStateFlow()

    private val server = KarvoHttpServer(
        sessions = sessions,
        storage = storage,
        assets = assetProvider,
        deviceNameProvider = { _state.value.prefs.deviceName },
        networkModeProvider = { _state.value.networkMode.label },
        autoApproveProvider = { _state.value.prefs.autoApproveSameDevice },
        onStateChanged = { syncLiveState() },
        onTransferFinished = { record -> appendHistory(record) },
    )

    private val hotspot = HotspotController(application) { hs ->
        _state.update { it.copy(hotspot = hs) }
        if (hs.mode == HotspotMode.LOCAL_ONLY || hs.mode == HotspotMode.MANUAL_EXISTING) {
            startServerInternal()
            pollInterfacesForHotspot()
        } else if (hs.mode == HotspotMode.ERROR && hs.errorMessage.isNotBlank()) {
            showToast(hs.errorMessage)
        }
        refreshInterfaces()
    }

    private var ipPollJob: Job? = null
    private var preHotspotIps: Set<String> = emptySet()

    init {
        val prefs = repo.loadPrefs()
        val history = repo.loadHistory()
        if (prefs.sharedFolderUri.isNotBlank()) {
            runCatching { storage.setSharedFolder(Uri.parse(prefs.sharedFolderUri)) }
        }
        if (prefs.receivedFolderUri.isNotBlank()) {
            runCatching { storage.setReceivedFolder(Uri.parse(prefs.receivedFolderUri)) }
        }
        val ifaces = NetworkHelper.listLocalIpv4(context = application, preferHotspot = false)
        _state.update {
            it.copy(
                port = prefs.port,
                pairingSecret = sessions.pairingSecret,
                interfaces = ifaces,
                selectedIp = ifaces.firstOrNull()?.ip.orEmpty(),
                sharedFiles = storage.listSharedFiles(),
                history = history,
                freeBytes = storage.availableBytes(),
                prefs = prefs,
            )
        }
        KarvoService.onStopRequested = {
            viewModelScope.launch(Dispatchers.Main) { stopAll() }
        }
    }

    override fun onCleared() {
        KarvoService.onStopRequested = null
        ipPollJob?.cancel()
        server.stop()
        hotspot.stop()
        KarvoService.stop(getApplication())
        super.onCleared()
    }

    fun selectTab(tab: KarvoTab) {
        _state.update { it.copy(activeTab = tab) }
        if (tab == KarvoTab.FILES) refreshSharedFiles()
    }

    fun setNetworkMode(mode: NetworkMode) {
        if (_state.value.networkMode == mode) return
        if (_state.value.serverRunning) {
            stopAll()
        }
        preHotspotIps = emptySet()
        _state.update { it.copy(networkMode = mode) }
        refreshInterfaces(forceReselect = true)
    }

    fun startWifiMode() {
        preHotspotIps = emptySet()
        _state.update { it.copy(networkMode = NetworkMode.WIFI) }
        refreshInterfaces(forceReselect = true)
        startServerInternal()
    }

    fun startLocalOnlyHotspot() {
        // Snapshot existing (e.g. Wi-Fi) IPs before starting AP so we reliably lock onto the new AP interface.
        preHotspotIps = NetworkHelper.listLocalIpv4(context = getApplication(), preferHotspot = false)
            .map { it.ip }
            .toSet()
        _state.update { it.copy(networkMode = NetworkMode.HOTSPOT, selectedIp = "") }
        hotspot.startLocalOnlyHotspot()
    }

    fun startWithExistingHotspot() {
        preHotspotIps = emptySet()
        _state.update { it.copy(networkMode = NetworkMode.HOTSPOT) }
        refreshInterfaces(forceReselect = true)
        hotspot.markManualExisting()
    }

    fun stopAll() {
        ipPollJob?.cancel()
        server.stop()
        hotspot.stop()
        preHotspotIps = emptySet()
        KarvoService.stop(getApplication())
        _state.update {
            it.copy(
                serverRunning = false,
                pairingSecret = sessions.pairingSecret,
                sessions = emptyList(),
                activeTransfers = emptyList(),
            )
        }
        showToast("Server stopped")
    }

    fun selectIp(ip: String) {
        _state.update { it.copy(selectedIp = ip) }
        if (_state.value.serverRunning) {
            KarvoService.start(getApplication(), "http://$ip:${_state.value.port}")
        }
    }

    fun refreshInterfaces(forceReselect: Boolean = false) {
        val preferHotspot = _state.value.networkMode == NetworkMode.HOTSPOT
        val ifaces = NetworkHelper.listLocalIpv4(
            context = getApplication(),
            preferHotspot = preferHotspot,
            preHotspotIps = if (preferHotspot) preHotspotIps else emptySet(),
        )
        val bestHotspot = if (preferHotspot) {
            ifaces.firstOrNull { it.isHotspotLikely || (preHotspotIps.isNotEmpty() && it.ip !in preHotspotIps) }
        } else {
            null
        }
        _state.update { cur ->
            val currentAddr = ifaces.firstOrNull { it.ip == cur.selectedIp }
            val nextIp = when {
                bestHotspot != null && (currentAddr == null || !currentAddr.isHotspotLikely || forceReselect) -> bestHotspot.ip
                forceReselect -> ifaces.firstOrNull()?.ip.orEmpty()
                currentAddr != null -> currentAddr.ip
                else -> ifaces.firstOrNull()?.ip.orEmpty()
            }
            if (cur.serverRunning && nextIp.isNotBlank() && nextIp != cur.selectedIp) {
                KarvoService.start(getApplication(), "http://$nextIp:${cur.port}")
            }
            cur.copy(
                interfaces = ifaces,
                selectedIp = nextIp,
                freeBytes = storage.availableBytes(),
            )
        }
    }

    fun approveSession(sessionId: String) {
        val approved = sessions.approve(sessionId)
        syncLiveState()
        if (approved != null) showToast("Approved ${approved.deviceName}")
    }

    fun revokeSession(sessionId: String) {
        sessions.revoke(sessionId)
        syncLiveState()
        showToast("Device disconnected")
    }

    fun abortTransfer(transferId: String) {
        server.abortTransfer(transferId)
        syncLiveState()
    }

    fun rotatePairingLink() {
        val next = sessions.rotatePairingSecret()
        _state.update { it.copy(pairingSecret = next) }
        showToast("Pairing link refreshed")
    }

    fun addPickedFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val resolver = getApplication<Application>().contentResolver
        var added = 0
        for (uri in uris) {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (storage.addPickedFile(uri) != null) added++
        }
        refreshSharedFiles()
        showToast(if (added == 1) "Shared 1 file" else "Shared $added files")
    }

    fun removePickedFile(id: String) {
        storage.removePickedFile(id)
        refreshSharedFiles()
    }

    fun clearPickedFiles() {
        storage.clearPickedFiles()
        refreshSharedFiles()
        showToast("Cleared picked files")
    }

    fun setSharedFolder(uri: Uri?) {
        val ctx = getApplication<Application>()
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        storage.setSharedFolder(uri)
        val label = uri?.let { folderLabel(it) }.orEmpty()
        updatePrefs { it.copy(sharedFolderUri = uri?.toString().orEmpty(), sharedFolderLabel = label) }
        refreshSharedFiles()
        showToast(if (uri != null) "Sharing folder: $label" else "Shared folder cleared")
    }

    fun setReceivedFolder(uri: Uri?) {
        val ctx = getApplication<Application>()
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        storage.setReceivedFolder(uri)
        val label = uri?.let { folderLabel(it) }.orEmpty()
        updatePrefs { it.copy(receivedFolderUri = uri?.toString().orEmpty(), receivedFolderLabel = label) }
        showToast(if (uri != null) "Saving to: $label" else "Using default Karvo folder")
    }

    fun refreshSharedFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = storage.listSharedFiles()
            val free = storage.availableBytes()
            _state.update { it.copy(sharedFiles = list, freeBytes = free) }
        }
    }

    fun clearHistory() {
        repo.saveHistory(emptyList())
        _state.update { it.copy(history = emptyList()) }
        showToast("History cleared")
    }

    fun setDeviceName(name: String) {
        val clean = name.trim().take(40).ifBlank { "Karvo Android" }
        updatePrefs { it.copy(deviceName = clean) }
    }

    fun setPort(portText: String) {
        val parsed = portText.trim().toIntOrNull()
        if (parsed == null || parsed !in 1024..65535) {
            showToast("Port must be between 1024 and 65535")
            return
        }
        updatePrefs { it.copy(port = parsed) }
        _state.update { it.copy(port = parsed) }
        if (_state.value.serverRunning) {
            stopAll()
            showToast("Port updated to $parsed — tap Start again")
        } else {
            showToast("Port set to $parsed")
        }
    }

    fun setAutoApprove(enabled: Boolean) = updatePrefs { it.copy(autoApproveSameDevice = enabled) }
    fun setTacticalTheme(theme: TacticalTheme) = updatePrefs { it.copy(tacticalTheme = theme) }
    fun setCornerStyle(style: CornerStyle) = updatePrefs { it.copy(cornerStyle = style) }
    fun setSemanticSignals(enabled: Boolean) = updatePrefs { it.copy(semanticSignals = enabled) }
    fun setScanlines(enabled: Boolean) = updatePrefs { it.copy(scanlines = enabled) }

    fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showToast("$label copied")
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toast = msg) }
    }

    fun clearToast() {
        _state.update { it.copy(toast = null) }
    }

    private fun startServerInternal() {
        val port = _state.value.prefs.port
        try {
            if (!server.isRunning) {
                server.start(port)
            }
            val urlHint = _state.value.selectedIp.takeIf { it.isNotBlank() }?.let { "http://$it:$port" }
                ?: "Port $port ready"
            KarvoService.start(getApplication(), urlHint)
            _state.update {
                it.copy(
                    serverRunning = true,
                    port = server.listeningPort,
                    pairingSecret = sessions.pairingSecret,
                    freeBytes = storage.availableBytes(),
                )
            }
        } catch (e: Exception) {
            showToast("Port $port unavailable: ${e.message.orEmpty()}")
        }
    }

    private fun pollInterfacesForHotspot() {
        ipPollJob?.cancel()
        ipPollJob = viewModelScope.launch {
            repeat(20) {
                delay(300L)
                if (!_state.value.serverRunning && _state.value.networkMode != NetworkMode.HOTSPOT) return@launch
                refreshInterfaces(forceReselect = false)
                val cur = _state.value
                val lockedOnAp = cur.interfaces.any {
                    it.ip == cur.selectedIp && (it.isHotspotLikely || (preHotspotIps.isNotEmpty() && it.ip !in preHotspotIps))
                }
                if (lockedOnAp) return@launch
            }
        }
    }

    private fun syncLiveState() {
        _state.update {
            it.copy(
                serverRunning = server.isRunning,
                sessions = sessions.listSessions(),
                activeTransfers = server.getActiveTransfers(),
                freeBytes = storage.availableBytes(),
            )
        }
    }

    private fun appendHistory(record: TransferRecord) {
        val updated = (listOf(record) + _state.value.history).take(200)
        repo.saveHistory(updated)
        _state.update { it.copy(history = updated) }
    }

    private fun updatePrefs(transform: (KarvoPrefs) -> KarvoPrefs) {
        val next = transform(_state.value.prefs)
        repo.savePrefs(next)
        _state.update { it.copy(prefs = next) }
    }

    private fun folderLabel(uri: Uri): String = try {
        val docId = DocumentsContract.getTreeDocumentId(uri)
        docId.substringAfter(':').substringAfterLast('/').ifBlank { docId }
    } catch (_: Exception) {
        uri.lastPathSegment ?: "Selected folder"
    }
}
