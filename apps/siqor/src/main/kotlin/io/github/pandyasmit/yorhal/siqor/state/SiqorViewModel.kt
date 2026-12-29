package io.github.pandyasmit.yorhal.siqor.state

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.pandyasmit.yorhal.siqor.data.HotspotManager
import io.github.pandyasmit.yorhal.siqor.data.SiqorRepository
import io.github.pandyasmit.yorhal.siqor.data.WifiScannerMonitor
import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.domain.SecurityAndHealth
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ChannelOverlapStats
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.HealthReport
import io.github.pandyasmit.yorhal.siqor.model.HotspotClient
import io.github.pandyasmit.yorhal.siqor.model.HotspotSession
import io.github.pandyasmit.yorhal.siqor.model.HotspotSnapshot
import io.github.pandyasmit.yorhal.siqor.model.LocalOnlyHotspotState
import io.github.pandyasmit.yorhal.siqor.model.SavedHotspotProfile
import io.github.pandyasmit.yorhal.siqor.model.ScanFilter
import io.github.pandyasmit.yorhal.siqor.model.ScanThrottleState
import io.github.pandyasmit.yorhal.siqor.model.SecurityFinding
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.SiqorPrefs
import io.github.pandyasmit.yorhal.siqor.model.SiqorTab
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork
import io.github.pandyasmit.yorhal.siqor.service.HotspotWatchdogService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SiqorUiState(
    val selectedTab: SiqorTab = SiqorTab.HOME,
    val prefs: SiqorPrefs = SiqorPrefs(),
    val hasLocationPermission: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val connected: ConnectedLink = ConnectedLink(),
    val rssiHistory: List<Int> = emptyList(),
    val networks: List<WifiNetwork> = emptyList(),
    val scanFilter: ScanFilter = ScanFilter.ALL,
    val graphBand: Band = Band.GHZ_2_4,
    val throttle: ScanThrottleState = ScanThrottleState(),
    val isScanning: Boolean = false,
    val overlapStats: ChannelOverlapStats? = null,
    val health: HealthReport = HealthReport(0, "OFFLINE", "Waiting for link...", emptyList()),
    val findings: List<SecurityFinding> = emptyList(),
    val selectedNetwork: WifiNetwork? = null,
    val hotspot: HotspotSnapshot = HotspotSnapshot(),
    val watchdogRunning: Boolean = false,
    val localHotspot: LocalOnlyHotspotState = LocalOnlyHotspotState(),
    val clients: List<HotspotClient> = emptyList(),
    val isProbingClients: Boolean = false,
    val sessions: List<HotspotSession> = emptyList(),
    val savedProfile: SavedHotspotProfile = SavedHotspotProfile(),
    val revealedHotspotPassword: String = "",
    val toast: String? = null,
)

class SiqorViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SiqorRepository(application)
    private val scanner = WifiScannerMonitor(application)
    private val hotspotManager = HotspotManager(application)

    private val _state = MutableStateFlow(
        SiqorUiState(
            prefs = repo.loadPrefs(),
            sessions = repo.loadSessions(),
            savedProfile = repo.loadHotspotProfile(),
        ),
    )
    val state: StateFlow<SiqorUiState> = _state.asStateFlow()

    private var userPickedGraphBand = false

    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                refreshWifiAndAnalysis(fromScanCallback = true)
            }
        }
    }

    init {
        runCatching {
            application.registerReceiver(
                scanReceiver,
                IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            )
        }
        refreshWifiAndAnalysis()
        viewModelScope.launch {
            HotspotWatchdogService.isRunning.collect { running ->
                _state.update { it.copy(watchdogRunning = running) }
                if (!running) {
                    _state.update { it.copy(sessions = repo.loadSessions()) }
                }
            }
        }
        viewModelScope.launch {
            HotspotWatchdogService.snapshot.collect { snap ->
                if (_state.value.watchdogRunning) {
                    _state.update { it.copy(hotspot = snap) }
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                refreshLiveTelemetry()
                val sec = _state.value.prefs.autoPollSeconds.coerceIn(2, 30)
                delay(sec * 1000L)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _state.update { it.copy(throttle = scanner.throttleState()) }
                delay(1000L)
            }
        }
    }

    fun selectTab(tab: SiqorTab) {
        _state.update { it.copy(selectedTab = tab) }
        if (tab == SiqorTab.SCAN) {
            refreshWifiAndAnalysis()
        }
    }

    fun selectTabByName(name: String?) {
        val target = SiqorTab.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: return
        selectTab(target)
    }

    fun setScanFilter(filter: ScanFilter) {
        val newGraphBand = when (filter) {
            ScanFilter.BAND_2_4 -> { userPickedGraphBand = true; Band.GHZ_2_4 }
            ScanFilter.BAND_5 -> { userPickedGraphBand = true; Band.GHZ_5 }
            ScanFilter.BAND_6 -> { userPickedGraphBand = true; Band.GHZ_6 }
            else -> _state.value.graphBand
        }
        _state.update { st ->
            st.copy(
                scanFilter = filter,
                graphBand = newGraphBand,
                overlapStats = ChannelAnalyzer.analyzeBand(
                    band = newGraphBand,
                    networks = st.networks,
                    connectedChannel = if (st.connected.band == newGraphBand) st.connected.channel else null,
                    connectedBssid = st.connected.bssid,
                ),
            )
        }
    }

    fun setGraphBand(band: Band) {
        userPickedGraphBand = true
        _state.update { st ->
            st.copy(
                graphBand = band,
                overlapStats = ChannelAnalyzer.analyzeBand(
                    band = band,
                    networks = st.networks,
                    connectedChannel = if (st.connected.band == band) st.connected.channel else null,
                    connectedBssid = st.connected.bssid,
                ),
            )
        }
    }

    fun selectNetwork(network: WifiNetwork?) {
        _state.update { it.copy(selectedNetwork = network) }
    }

    fun onPermissionsChanged() {
        refreshWifiAndAnalysis()
    }

    fun triggerScan() {
        val perm = scanner.hasLocationPermission()
        val locOn = scanner.isLocationEnabled()
        if (!perm) {
            showToast("Grant Location permission to scan nearby Wi-Fi.")
            return
        }
        if (!locOn) {
            showToast("Turn on OS Location so Android returns scan results.")
            return
        }
        val th = scanner.throttleState()
        _state.update { it.copy(isScanning = true) }
        val ok = scanner.triggerScan()
        if (!ok) {
            _state.update { it.copy(isScanning = false, throttle = scanner.throttleState()) }
            val msg = if (th.usedInWindow >= th.maxPerWindow) {
                "Scan limit reached (4/2 min). Next slot in ${th.nextSlotInSeconds}s."
            } else {
                "Android throttled the scan — showing latest cached results."
            }
            showToast(msg)
            refreshWifiAndAnalysis()
        } else {
            showToast("Scanning nearby networks...")
            _state.update { it.copy(throttle = scanner.throttleState()) }
            viewModelScope.launch {
                delay(2500L)
                if (_state.value.isScanning) {
                    refreshWifiAndAnalysis()
                }
            }
        }
    }

    fun refreshWifiAndAnalysis(fromScanCallback: Boolean = false) {
        val hasPerm = scanner.hasLocationPermission()
        val locOn = scanner.isLocationEnabled()
        val wifiOn = scanner.isWifiEnabled()
        val aps = if (hasPerm) scanner.readCachedScanResults() else emptyList()
        val link = scanner.readConnectedLink(aps)

        val graphBand = when {
            userPickedGraphBand -> _state.value.graphBand
            link.band != Band.UNKNOWN -> link.band
            aps.any { it.band == Band.GHZ_5 } -> Band.GHZ_5
            else -> Band.GHZ_2_4
        }
        val overlap = ChannelAnalyzer.analyzeBand(
            band = graphBand,
            networks = aps,
            connectedChannel = if (link.band == graphBand) link.channel else null,
            connectedBssid = link.bssid,
        )
        val linkBandOverlap = if (link.band == graphBand) overlap else ChannelAnalyzer.analyzeBand(
            band = link.band,
            networks = aps,
            connectedChannel = link.channel,
            connectedBssid = link.bssid,
        )
        val health = SecurityAndHealth.computeHealth(link, if (link.isConnected) linkBandOverlap else null, aps)
        val findings = SecurityAndHealth.auditNetworks(aps, link)

        _state.update { st ->
            val hist = if (link.isConnected && link.rssiDbm > -120) {
                (st.rssiHistory + link.rssiDbm).takeLast(60)
            } else {
                st.rssiHistory
            }
            st.copy(
                hasLocationPermission = hasPerm,
                isLocationEnabled = locOn,
                isWifiEnabled = wifiOn,
                connected = link,
                rssiHistory = hist,
                networks = aps,
                graphBand = graphBand,
                overlapStats = overlap,
                health = health,
                findings = findings,
                throttle = scanner.throttleState(),
                isScanning = if (fromScanCallback) false else false,
            )
        }
    }

    private fun refreshLiveTelemetry() {
        val hasPerm = scanner.hasLocationPermission()
        val locOn = scanner.isLocationEnabled()
        val wifiOn = scanner.isWifiEnabled()
        val curAps = _state.value.networks
        val link = scanner.readConnectedLink(curAps)
        val overlap = ChannelAnalyzer.analyzeBand(
            band = _state.value.graphBand,
            networks = curAps,
            connectedChannel = if (link.band == _state.value.graphBand) link.channel else null,
            connectedBssid = link.bssid,
        )
        val health = SecurityAndHealth.computeHealth(link, if (link.isConnected) overlap else null, curAps)

        val watchdogOn = HotspotWatchdogService.isRunning.value
        val updatedHotspot = if (!watchdogOn) {
            val det = hotspotManager.detectHotspotInterface()
            val dev = hotspotManager.readDeviceHealth()
            HotspotSnapshot(
                isActive = det.isActive,
                interfaceName = det.interfaceName,
                localIp = det.localIp,
                subnetCidr = det.subnetCidr,
                batteryPct = dev.batteryPct,
                isCharging = dev.isCharging,
                tempCelsius = dev.tempCelsius,
                sourceLabel = if (det.isActive) "System Hotspot Active" else "Hotspot Standby",
            )
        } else {
            HotspotWatchdogService.snapshot.value
        }

        _state.update { st ->
            val hist = if (link.isConnected && link.rssiDbm > -120) {
                (st.rssiHistory + link.rssiDbm).takeLast(60)
            } else {
                st.rssiHistory
            }
            st.copy(
                hasLocationPermission = hasPerm,
                isLocationEnabled = locOn,
                isWifiEnabled = wifiOn,
                connected = link,
                rssiHistory = hist,
                health = health,
                hotspot = updatedHotspot,
                watchdogRunning = watchdogOn,
            )
        }
    }

    fun startWatchdog() {
        HotspotWatchdogService.start(getApplication())
        showToast("Hotspot watchdog started.")
    }

    fun stopWatchdog() {
        HotspotWatchdogService.stop(getApplication())
        showToast("Hotspot watchdog stopped.")
    }

    fun startLocalOnlyHotspot() {
        if (!scanner.hasLocationPermission()) {
            showToast("Grant Location permission to start Local-Only Hotspot.")
            return
        }
        hotspotManager.startLocalOnlyHotspot { loState ->
            _state.update { it.copy(localHotspot = loState) }
            if (loState.isRunning) showToast("Offline hotspot ready.")
            if (loState.error.isNotBlank()) showToast(loState.error)
        }
    }

    fun stopLocalOnlyHotspot() {
        hotspotManager.stopLocalOnlyHotspot()
        _state.update { it.copy(localHotspot = LocalOnlyHotspotState()) }
        showToast("Offline hotspot stopped.")
    }

    fun probeHotspotClients() {
        val ip = _state.value.hotspot.localIp
        if (ip.isBlank()) {
            showToast("Turn on your system hotspot first to probe connected devices.")
            return
        }
        _state.update { it.copy(isProbingClients = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val found = hotspotManager.probeSubnetClients(ip)
            _state.update {
                it.copy(
                    clients = found,
                    isProbingClients = false,
                )
            }
            showToast("Probe complete: ${found.size} responder(s).")
        }
    }

    fun saveHotspotCredentials(ssid: String, password: String, security: SecurityType) {
        if (ssid.isBlank()) {
            showToast("Enter your hotspot name (SSID).")
            return
        }
        val profile = repo.saveHotspotProfile(ssid, password, security)
        _state.update {
            it.copy(
                savedProfile = profile,
                revealedHotspotPassword = password,
            )
        }
        showToast("Hotspot credentials saved locally (encrypted).")
    }

    fun revealSavedPassword(): String {
        val pass = repo.revealHotspotPassword()
        _state.update { it.copy(revealedHotspotPassword = pass) }
        return pass
    }

    fun hideSavedPassword() {
        _state.update { it.copy(revealedHotspotPassword = "") }
    }

    fun clearSavedHotspotCredentials() {
        repo.clearHotspotProfile()
        _state.update { it.copy(savedProfile = SavedHotspotProfile(), revealedHotspotPassword = "") }
        showToast("Saved hotspot credentials wiped.")
    }

    fun exportSessionsCsv(): String = repo.formatSessionsCsv(_state.value.sessions)

    fun clearSessions() {
        repo.clearSessions()
        _state.update { it.copy(sessions = emptyList()) }
        showToast("Hotspot session history cleared.")
    }

    fun updatePrefs(transform: (SiqorPrefs) -> SiqorPrefs) {
        val next = transform(_state.value.prefs)
        repo.savePrefs(next)
        _state.update { it.copy(prefs = next) }
    }

    fun showToast(message: String) {
        _state.update { it.copy(toast = message) }
    }

    fun clearToast() {
        _state.update { it.copy(toast = null) }
    }

    override fun onCleared() {
        hotspotManager.stopLocalOnlyHotspot()
        runCatching { getApplication<Application>().unregisterReceiver(scanReceiver) }
        super.onCleared()
    }
}
