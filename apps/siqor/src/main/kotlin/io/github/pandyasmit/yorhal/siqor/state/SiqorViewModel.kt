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
import io.github.pandyasmit.yorhal.siqor.data.NetToolsClient
import io.github.pandyasmit.yorhal.siqor.data.SiqorRepository
import io.github.pandyasmit.yorhal.siqor.data.WifiScannerMonitor
import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.domain.NetDiagnostics
import io.github.pandyasmit.yorhal.siqor.domain.Phase3Engines
import io.github.pandyasmit.yorhal.siqor.domain.SecurityAndHealth
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ChannelOverlapStats
import io.github.pandyasmit.yorhal.siqor.model.ChannelSnapshot
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.DeviceTrust
import io.github.pandyasmit.yorhal.siqor.model.DnsQueryResult
import io.github.pandyasmit.yorhal.siqor.model.DnsRecordType
import io.github.pandyasmit.yorhal.siqor.model.HealthReport
import io.github.pandyasmit.yorhal.siqor.model.HotspotClient
import io.github.pandyasmit.yorhal.siqor.model.HotspotRateSample
import io.github.pandyasmit.yorhal.siqor.model.HotspotSession
import io.github.pandyasmit.yorhal.siqor.model.HotspotSnapshot
import io.github.pandyasmit.yorhal.siqor.model.LanHost
import io.github.pandyasmit.yorhal.siqor.model.LocalOnlyHotspotState
import io.github.pandyasmit.yorhal.siqor.model.NetTool
import io.github.pandyasmit.yorhal.siqor.model.PingSample
import io.github.pandyasmit.yorhal.siqor.model.PingStats
import io.github.pandyasmit.yorhal.siqor.model.PortResult
import io.github.pandyasmit.yorhal.siqor.model.RoamingEvent
import io.github.pandyasmit.yorhal.siqor.model.SavedHotspotProfile
import io.github.pandyasmit.yorhal.siqor.model.SavedWifiCredential
import io.github.pandyasmit.yorhal.siqor.model.ScanFilter
import io.github.pandyasmit.yorhal.siqor.model.ScanThrottleState
import io.github.pandyasmit.yorhal.siqor.model.SecurityFinding
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.SiqorPrefs
import io.github.pandyasmit.yorhal.siqor.model.SiqorTab
import io.github.pandyasmit.yorhal.siqor.model.SpeedTestResult
import io.github.pandyasmit.yorhal.siqor.model.TracerouteHop
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork
import io.github.pandyasmit.yorhal.siqor.model.WolDevice
import io.github.pandyasmit.yorhal.siqor.service.HotspotWatchdogService
import io.github.pandyasmit.yorhal.siqor.service.formatBytes
import io.github.pandyasmit.yorhal.siqor.service.formatDuration
import io.github.pandyasmit.yorhal.siqor.widget.SiqorGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class SiqorUiState(
    val selectedTab: SiqorTab = SiqorTab.HOME,
    val selectedNetTool: NetTool = NetTool.SPEED,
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
    // Phase 3 Wi-Fi deep-dive
    val roamingEvents: List<RoamingEvent> = emptyList(),
    val channelSnapshots: List<ChannelSnapshot> = emptyList(),
    // Hotspot
    val hotspot: HotspotSnapshot = HotspotSnapshot(),
    val hotspotRateHistory: List<HotspotRateSample> = emptyList(),
    val selectedHotspotTag: String = "General",
    val watchdogRunning: Boolean = false,
    val localHotspot: LocalOnlyHotspotState = LocalOnlyHotspotState(),
    val clients: List<HotspotClient> = emptyList(),
    val isProbingClients: Boolean = false,
    val sessions: List<HotspotSession> = emptyList(),
    val savedProfile: SavedHotspotProfile = SavedHotspotProfile(),
    val savedWifiCredentials: List<SavedWifiCredential> = emptyList(),
    val savedDeviceLabels: List<io.github.pandyasmit.yorhal.siqor.model.SavedDeviceLabel> = emptyList(),
    val revealedHotspotPassword: String = "",
    // NET tools (Phase 2 & 3)
    val lanHosts: List<LanHost> = emptyList(),
    val isScanningLan: Boolean = false,
    val lanScanProgress: Float = 0f,
    val selectedLanHost: LanHost? = null,
    val portProbeResults: List<PortResult> = emptyList(),
    val isProbingPorts: Boolean = false,
    val pingTarget: String = "1.1.1.1",
    val isPinging: Boolean = false,
    val pingSamples: List<PingSample> = emptyList(),
    val pingStats: PingStats = PingStats(),
    val isTracingRoute: Boolean = false,
    val tracerouteHops: List<TracerouteHop> = emptyList(),
    val isRunningSpeedTest: Boolean = false,
    val speedStage: String = "",
    val speedProgress: Float = 0f,
    val speedLiveMbps: Double = 0.0,
    val speedHistory: List<SpeedTestResult> = emptyList(),
    val dnsQueryResult: DnsQueryResult? = null,
    val isQueryingDns: Boolean = false,
    val wolDevices: List<WolDevice> = emptyList(),
    // Toast
    val toast: String? = null,
)

class SiqorViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SiqorRepository(application)
    private val scanner = WifiScannerMonitor(application)
    private val hotspotManager = HotspotManager(application)
    private val netClient = NetToolsClient(application)

    private val _state = MutableStateFlow(
        SiqorUiState(
            prefs = repo.loadPrefs(),
            sessions = repo.loadSessions(),
            savedProfile = repo.loadHotspotProfile(),
            savedWifiCredentials = repo.loadSavedWifiCredentials(),
            savedDeviceLabels = repo.loadDeviceLabels(),
            speedHistory = repo.loadSpeedHistory(),
            wolDevices = repo.loadWolDevices(),
            roamingEvents = repo.loadRoamingLog(),
            channelSnapshots = repo.loadChannelSnapshots(),
        ),
    )
    val state: StateFlow<SiqorUiState> = _state.asStateFlow()

    private var userPickedGraphBand = false
    private var lastObservedLink: ConnectedLink? = null
    private var pingJob: Job? = null
    private var traceJob: Job? = null
    private var speedJob: Job? = null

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
                pushWidgetUpdate()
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
            HotspotWatchdogService.rateHistory.collect { hist ->
                _state.update { it.copy(hotspotRateHistory = hist) }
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

    fun selectNetTool(tool: NetTool) {
        _state.update { it.copy(selectedNetTool = tool) }
    }

    fun selectNetToolByName(name: String?) {
        val target = NetTool.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: return
        _state.update { it.copy(selectedNetTool = target) }
    }

    /** Keeps Speed Test 1 tap away from HOME or the global top header bar. */
    fun openSpeedTest(autoStart: Boolean = false) {
        _state.update { it.copy(selectedTab = SiqorTab.NET, selectedNetTool = NetTool.SPEED) }
        if (autoStart && !_state.value.isRunningSpeedTest) {
            runSpeedTest()
        }
    }

    fun openPingForHost(host: String) {
        _state.update {
            it.copy(
                selectedTab = SiqorTab.NET,
                selectedNetTool = NetTool.PING,
                pingTarget = host,
                selectedLanHost = null,
            )
        }
        startPing(host)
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

    fun saveChannelSnapshot() {
        val st = _state.value
        val bandAps = st.networks.count { it.band == st.graphBand }
        val snap = Phase3Engines.buildChannelSnapshot(st.graphBand, bandAps, st.overlapStats)
        val updated = repo.appendChannelSnapshot(snap)
        _state.update { it.copy(channelSnapshots = updated) }
        showToast("Saved ${st.graphBand.label} channel snapshot.")
    }

    fun clearChannelSnapshots() {
        repo.clearChannelSnapshots()
        _state.update { it.copy(channelSnapshots = emptyList()) }
        showToast("Channel snapshots cleared.")
    }

    fun clearRoamingLog() {
        repo.clearRoamingLog()
        _state.update { it.copy(roamingEvents = emptyList()) }
        showToast("Roaming log cleared.")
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
        checkRoamingTransition(link)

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
        pushWidgetUpdate()
    }

    private fun refreshLiveTelemetry() {
        val hasPerm = scanner.hasLocationPermission()
        val locOn = scanner.isLocationEnabled()
        val wifiOn = scanner.isWifiEnabled()
        val curAps = _state.value.networks
        val link = scanner.readConnectedLink(curAps)
        checkRoamingTransition(link)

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
                sessionTag = _state.value.selectedHotspotTag,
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
        pushWidgetUpdate()
    }

    private fun checkRoamingTransition(current: ConnectedLink) {
        val event = Phase3Engines.detectRoamingEvent(lastObservedLink, current)
        if (current.isConnected) {
            lastObservedLink = current
        }
        if (event != null) {
            val updated = repo.appendRoamingEvent(event)
            _state.update { it.copy(roamingEvents = updated) }
        }
    }

    private fun pushWidgetUpdate() {
        val st = _state.value
        val lastSpeed = st.speedHistory.firstOrNull()
        val (title, primary, secondary) = when {
            st.watchdogRunning -> Triple(
                "SIQOR · WATCHDOG",
                "${formatDuration(st.hotspot.uptimeSeconds)} · ${formatBytes(st.hotspot.txBytesSession + st.hotspot.rxBytesSession)}",
                "${st.hotspot.sessionTag} · ${st.hotspot.batteryPct}% · ${"%.1f".format(st.hotspot.tempCelsius)}°C",
            )
            st.connected.isConnected -> Triple(
                "SIQOR · ${st.connected.band.label.uppercase()} CH ${st.connected.channel}",
                "${st.connected.ssid} (${st.connected.rssiDbm} dBm)",
                lastSpeed?.let { "Last: ↓${"%.1f".format(it.downloadMbps)} ↑${"%.1f".format(it.uploadMbps)} Mbps" }
                    ?: "Score ${st.health.score}/100 · ${st.health.grade}",
            )
            else -> Triple(
                "SIQOR",
                "Offline / No Wi-Fi",
                if (st.hotspot.isActive) "System Hotspot Active" else "Tap SPEED to test connection",
            )
        }
        SiqorGlanceWidget.pushSnapshot(getApplication(), title, primary, secondary)
    }

    // ---- NET Tools (Phase 2 & 3) ----

    fun scanLanSubnet() {
        val st = _state.value
        val localIp = when {
            st.connected.isConnected && st.connected.ipv4 != "—" -> st.connected.ipv4
            st.hotspot.isActive && st.hotspot.localIp.isNotBlank() -> st.hotspot.localIp
            else -> {
                showToast("Connect to Wi-Fi or start hotspot to scan your subnet.")
                return
            }
        }
        val gw = if (st.connected.isConnected && st.connected.gateway != "—") st.connected.gateway else ""
        _state.update { it.copy(isScanningLan = true, lanScanProgress = 0f, lanHosts = emptyList()) }
        viewModelScope.launch {
            val found = netClient.scanSubnet(localIp, gw) { progress ->
                _state.update { it.copy(lanScanProgress = progress) }
            }
            _state.update { it.copy(lanHosts = found, isScanningLan = false, lanScanProgress = 1f) }
            showToast("Subnet scan complete: ${found.size} host(s).")
        }
    }

    fun selectLanHost(host: LanHost?) {
        _state.update { it.copy(selectedLanHost = host, portProbeResults = emptyList(), isProbingPorts = false) }
        if (host != null && !host.isSelf) {
            _state.update { it.copy(isProbingPorts = true) }
            viewModelScope.launch {
                val res = netClient.probePorts(host.ip)
                if (_state.value.selectedLanHost?.ip == host.ip) {
                    _state.update { it.copy(portProbeResults = res, isProbingPorts = false) }
                }
            }
        }
    }

    fun setPingTarget(target: String) {
        _state.update { it.copy(pingTarget = target) }
    }

    fun startPing(target: String = _state.value.pingTarget) {
        val clean = target.trim()
        if (clean.isBlank()) {
            showToast("Enter a host or IP to ping.")
            return
        }
        pingJob?.cancel()
        _state.update {
            it.copy(
                pingTarget = clean,
                isPinging = true,
                pingSamples = emptyList(),
                pingStats = PingStats(),
            )
        }
        pingJob = viewModelScope.launch {
            var seq = 1
            while (isActive && seq <= 60) {
                val sample = netClient.pingOnce(clean, seq)
                _state.update { st ->
                    val updated = (st.pingSamples + sample).takeLast(60)
                    st.copy(
                        pingSamples = updated,
                        pingStats = NetDiagnostics.computePingStats(updated),
                    )
                }
                seq++
                delay(1000L)
            }
            _state.update { it.copy(isPinging = false) }
        }
    }

    fun stopPing() {
        pingJob?.cancel()
        pingJob = null
        _state.update { it.copy(isPinging = false) }
    }

    fun startTraceroute(target: String = _state.value.pingTarget) {
        val clean = target.trim()
        if (clean.isBlank()) {
            showToast("Enter a host or IP to trace.")
            return
        }
        traceJob?.cancel()
        _state.update { it.copy(isTracingRoute = true, tracerouteHops = emptyList()) }
        traceJob = viewModelScope.launch {
            for (ttl in 1..18) {
                if (!isActive) break
                val hop = netClient.tracerouteHop(clean, ttl)
                _state.update { it.copy(tracerouteHops = it.tracerouteHops + hop) }
                if (hop.reachedTarget) break
            }
            _state.update { it.copy(isTracingRoute = false) }
        }
    }

    fun stopTraceroute() {
        traceJob?.cancel()
        traceJob = null
        _state.update { it.copy(isTracingRoute = false) }
    }

    fun runSpeedTest() {
        if (_state.value.isRunningSpeedTest) return
        val label = if (_state.value.connected.isConnected) _state.value.connected.ssid else "Active Connection"
        speedJob?.cancel()
        _state.update {
            it.copy(
                isRunningSpeedTest = true,
                speedStage = "LATENCY",
                speedProgress = 0.05f,
                speedLiveMbps = 0.0,
            )
        }
        speedJob = viewModelScope.launch {
            val res = netClient.runSpeedTest(label) { stage, progress, liveMbps ->
                _state.update {
                    it.copy(
                        speedStage = stage,
                        speedProgress = progress,
                        speedLiveMbps = liveMbps,
                    )
                }
            }
            res.onSuccess { result ->
                val updated = repo.appendSpeedResult(result)
                _state.update {
                    it.copy(
                        isRunningSpeedTest = false,
                        speedStage = "DONE",
                        speedProgress = 1f,
                        speedHistory = updated,
                    )
                }
                pushWidgetUpdate()
                showToast("Speed: ${"%.1f".format(result.downloadMbps)} ↓ / ${"%.1f".format(result.uploadMbps)} ↑ Mbps")
            }.onFailure { err ->
                _state.update { it.copy(isRunningSpeedTest = false, speedStage = "", speedProgress = 0f) }
                showToast("Speed test failed: ${err.message ?: "No connection"}")
            }
        }
    }

    fun cancelSpeedTest() {
        speedJob?.cancel()
        speedJob = null
        _state.update { it.copy(isRunningSpeedTest = false, speedStage = "", speedProgress = 0f) }
    }

    fun clearSpeedHistory() {
        repo.clearSpeedHistory()
        _state.update { it.copy(speedHistory = emptyList()) }
        pushWidgetUpdate()
        showToast("Speed test history cleared.")
    }

    fun queryDns(domain: String, type: DnsRecordType, serverIp: String) {
        if (domain.isBlank()) {
            showToast("Enter a domain name.")
            return
        }
        val effectiveServer = serverIp.ifBlank {
            _state.value.connected.dnsServers.firstOrNull() ?: "1.1.1.1"
        }
        _state.update { it.copy(isQueryingDns = true) }
        viewModelScope.launch {
            val result = netClient.queryDns(domain, type, effectiveServer)
            _state.update { it.copy(dnsQueryResult = result, isQueryingDns = false) }
            if (result.error.isNotBlank()) showToast(result.error)
        }
    }

    fun addWolDevice(name: String, mac: String, broadcastIp: String, port: Int) {
        val norm = NetDiagnostics.normalizeMac(mac)
        if (name.isBlank() || norm == null) {
            showToast("Enter a device name and valid MAC (AA:BB:CC:DD:EE:FF).")
            return
        }
        val bcast = broadcastIp.ifBlank {
            val link = _state.value.connected
            if (link.isConnected && link.ipv4 != "—") {
                NetDiagnostics.computeBroadcastIpv4(link.ipv4, link.subnetPrefix.takeIf { it > 0 } ?: 24)
            } else {
                "255.255.255.255"
            }
        }
        val dev = WolDevice(
            id = UUID.randomUUID().toString().take(8),
            name = name.trim(),
            mac = norm,
            broadcastIp = bcast.trim(),
            port = port.coerceIn(1, 65535),
        )
        val updated = listOf(dev) + _state.value.wolDevices
        repo.saveWolDevices(updated)
        _state.update { it.copy(wolDevices = updated) }
        showToast("Saved ${dev.name}.")
    }

    fun deleteWolDevice(id: String) {
        val updated = _state.value.wolDevices.filterNot { it.id == id }
        repo.saveWolDevices(updated)
        _state.update { it.copy(wolDevices = updated) }
    }

    fun sendWolPacket(device: WolDevice) {
        viewModelScope.launch {
            netClient.sendWol(device)
                .onSuccess { showToast("Wake-on-LAN packet sent to ${device.name}.") }
                .onFailure { showToast("WoL failed: ${it.message ?: "error"}") }
        }
    }

    // ---- Hotspot ----

    fun setHotspotTag(tag: String) {
        _state.update { it.copy(selectedHotspotTag = tag) }
    }

    fun startWatchdog() {
        HotspotWatchdogService.start(getApplication(), _state.value.selectedHotspotTag)
        showToast("Hotspot watchdog started (${_state.value.selectedHotspotTag}).")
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

    fun buildDiagnosticsReport(): String {
        val st = _state.value
        return Phase3Engines.formatDiagnosticsReport(
            generatedAtMs = System.currentTimeMillis(),
            link = st.connected,
            health = st.health,
            findings = st.findings,
            overlap = st.overlapStats,
            latestSpeed = st.speedHistory.firstOrNull(),
            hotspot = st.hotspot,
            roamingEvents = st.roamingEvents,
            snapshots = st.channelSnapshots,
        )
    }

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

    fun saveWifiCredential(ssid: String, password: String, security: SecurityType) {
        if (ssid.isBlank()) {
            showToast("Enter a Wi-Fi network name (SSID).")
            return
        }
        val updated = repo.saveWifiCredential(ssid, password, security)
        _state.update { it.copy(savedWifiCredentials = updated) }
        showToast("Saved password for \"${ssid.trim()}\" locally.")
    }

    fun deleteWifiCredential(ssid: String) {
        val updated = repo.deleteSavedWifiCredential(ssid)
        _state.update { it.copy(savedWifiCredentials = updated) }
        showToast("Removed saved password for \"$ssid\".")
    }

    fun saveDeviceLabel(scope: String, ip: String, nickname: String, trust: DeviceTrust) {
        val updated = repo.saveDeviceLabel(scope, ip, nickname, trust)
        _state.update { it.copy(savedDeviceLabels = updated) }
        showToast("Updated device $ip (${trust.label}).")
    }

    fun deleteDeviceLabel(key: String) {
        val updated = repo.deleteDeviceLabel(key)
        _state.update { it.copy(savedDeviceLabels = updated) }
        showToast("Removed saved device label.")
    }

    fun clearToast() {
        _state.update { it.copy(toast = null) }
    }

    override fun onCleared() {
        pingJob?.cancel()
        traceJob?.cancel()
        speedJob?.cancel()
        hotspotManager.stopLocalOnlyHotspot()
        scanner.close()
        runCatching { getApplication<Application>().unregisterReceiver(scanReceiver) }
        super.onCleared()
    }
}
