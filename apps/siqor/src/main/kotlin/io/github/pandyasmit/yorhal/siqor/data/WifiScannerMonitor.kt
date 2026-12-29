package io.github.pandyasmit.yorhal.siqor.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import io.github.pandyasmit.yorhal.siqor.domain.ChannelAnalyzer
import io.github.pandyasmit.yorhal.siqor.domain.IeDecoder
import io.github.pandyasmit.yorhal.siqor.domain.OuiLookup
import io.github.pandyasmit.yorhal.siqor.model.Band
import io.github.pandyasmit.yorhal.siqor.model.ConnectedLink
import io.github.pandyasmit.yorhal.siqor.model.RawIe
import io.github.pandyasmit.yorhal.siqor.model.ScanThrottleState
import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import io.github.pandyasmit.yorhal.siqor.model.WifiNetwork
import java.net.Inet4Address

/**
 * Android Wi-Fi scan trigger, rolling 2-minute throttle budget tracker,
 * active link snapshot reader (uses FLAG_INCLUDE_LOCATION_INFO on API 31+ to avoid redacted SSIDs),
 * and ScanResult -> domain mapper.
 */
class WifiScannerMonitor(private val context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val scanTimestampsMs = ArrayDeque<Long>()
    private var lastScanSucceeded = true

    @Volatile
    private var callbackWifiInfo: WifiInfo? = null
    private var locationNetworkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerLocationWifiCallback()
    }

    private fun registerLocationWifiCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val cb = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    (networkCapabilities.transportInfo as? WifiInfo)?.let { callbackWifiInfo = it }
                }
            }

            override fun onLost(network: Network) {
                callbackWifiInfo = null
            }
        }
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(req, cb)
            locationNetworkCallback = cb
        }
    }

    fun close() {
        locationNetworkCallback?.let { cb ->
            runCatching { connectivityManager.unregisterNetworkCallback(cb) }
        }
        locationNetworkCallback = null
    }

    companion object {
        private const val THROTTLE_WINDOW_MS = 120_000L
        private const val MAX_SCANS_PER_WINDOW = 4
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }.getOrDefault(false)

    fun isWifiEnabled(): Boolean = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)

    fun throttleState(nowMs: Long = System.currentTimeMillis()): ScanThrottleState {
        pruneWindow(nowMs)
        val used = scanTimestampsMs.size
        val nextSlotSec = if (used >= MAX_SCANS_PER_WINDOW && scanTimestampsMs.isNotEmpty()) {
            val oldest = scanTimestampsMs.first()
            (((oldest + THROTTLE_WINDOW_MS) - nowMs) / 1000L).toInt().coerceAtLeast(1)
        } else {
            0
        }
        return ScanThrottleState(
            usedInWindow = used,
            maxPerWindow = MAX_SCANS_PER_WINDOW,
            nextSlotInSeconds = nextSlotSec,
            lastScanMs = scanTimestampsMs.lastOrNull() ?: 0L,
            lastScanSucceeded = lastScanSucceeded,
        )
    }

    @Suppress("DEPRECATION")
    fun triggerScan(): Boolean {
        val now = System.currentTimeMillis()
        val ok = runCatching { wifiManager.startScan() }.getOrDefault(false)
        lastScanSucceeded = ok
        if (ok) {
            pruneWindow(now)
            scanTimestampsMs.addLast(now)
        }
        return ok
    }

    @SuppressLint("MissingPermission")
    fun readCachedScanResults(): List<WifiNetwork> {
        if (!hasLocationPermission()) return emptyList()
        val raw = runCatching { wifiManager.scanResults }.getOrNull() ?: return emptyList()
        val now = System.currentTimeMillis()
        return raw.mapNotNull { sr -> mapScanResult(sr, now) }
            .sortedByDescending { it.rssiDbm }
    }

    private fun isValidSsid(raw: String?): Boolean {
        val s = raw?.removeSurrounding("\"") ?: return false
        return s.isNotBlank() && !s.equals("<unknown ssid>", ignoreCase = true)
    }

    private fun isValidBssid(raw: String?): Boolean {
        val b = raw?.uppercase() ?: return false
        return b.isNotBlank() && b != "02:00:00:00:00:00"
    }

    @SuppressLint("MissingPermission")
    fun readConnectedLink(cachedAps: List<WifiNetwork>): ConnectedLink {
        val network = connectivityManager.activeNetwork
        val caps = network?.let { connectivityManager.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        if (!isWifi) return ConnectedLink(isConnected = false)

        val linkProps = network?.let { connectivityManager.getLinkProperties(it) }
        val cbInfo = callbackWifiInfo
        val capInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps?.transportInfo as? WifiInfo
        } else null
        @Suppress("DEPRECATION")
        val legacyInfo = runCatching { wifiManager.connectionInfo }.getOrNull()

        val info = cbInfo ?: capInfo ?: legacyInfo
        if (info == null || (info.networkId == -1 && info.rssi <= -127)) {
            return ConnectedLink(isConnected = false)
        }

        // Prefer first unredacted SSID/BSSID across callback, transportInfo, and legacy connectionInfo
        val candidates = listOfNotNull(cbInfo, legacyInfo, capInfo)
        val rawSsid = candidates.mapNotNull { it.ssid }.firstOrNull { isValidSsid(it) }?.removeSurrounding("\"")
        val rawBssid = candidates.mapNotNull { it.bssid }.firstOrNull { isValidBssid(it) }?.uppercase() ?: ""
        val ssid = when {
            rawSsid != null -> rawSsid
            !hasLocationPermission() -> "Location Needed"
            !isLocationEnabled() -> "Turn On Location"
            else -> "Hidden / Unknown"
        }
        val bssid = rawBssid
        val freq = info.frequency
        val band = ChannelAnalyzer.bandFromFrequency(freq)
        val channel = ChannelAnalyzer.channelFromFrequency(freq)
        val matchingAp = cachedAps.firstOrNull {
            bssid.isNotBlank() && it.bssid.equals(bssid, ignoreCase = true)
        }
        val widthMhz = matchingAp?.channelWidthMhz ?: 20
        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ChannelAnalyzer.wifiStandardLabel(info.wifiStandard)
        } else {
            matchingAp?.wifiStandard ?: "Wi-Fi"
        }

        val ipv4Addr = linkProps?.linkAddresses?.firstOrNull { it.address is Inet4Address }
        val ipv4 = ipv4Addr?.address?.hostAddress ?: "—"
        val prefix = ipv4Addr?.prefixLength ?: 0
        val gateway = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress ?: "—"
        val dns = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?: emptyList()

        val txSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.txLinkSpeedMbps else info.linkSpeed
        val rxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.rxLinkSpeedMbps else info.linkSpeed
        val security = matchingAp?.ie?.security ?: guessSecurityFromWifiInfo(info)

        return ConnectedLink(
            isConnected = true,
            ssid = ssid,
            bssid = bssid,
            rssiDbm = info.rssi,
            linkSpeedMbps = info.linkSpeed,
            txLinkSpeedMbps = txSpeed,
            rxLinkSpeedMbps = rxSpeed,
            frequencyMhz = freq,
            channel = channel,
            band = band,
            channelWidthMhz = widthMhz,
            wifiStandard = standard,
            ipv4 = ipv4,
            gateway = gateway,
            dnsServers = dns,
            subnetPrefix = prefix,
            isMetered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false,
            security = security,
            vendor = OuiLookup.lookupVendor(bssid),
            interfaceName = linkProps?.interfaceName ?: "",
            hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true ||
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
        )
    }

    private fun guessSecurityFromWifiInfo(info: WifiInfo): SecurityType {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return when (info.currentSecurityType) {
                WifiInfo.SECURITY_TYPE_SAE -> SecurityType.WPA3
                WifiInfo.SECURITY_TYPE_OWE -> SecurityType.OWE
                WifiInfo.SECURITY_TYPE_PSK -> SecurityType.WPA2
                WifiInfo.SECURITY_TYPE_WEP -> SecurityType.WEP
                WifiInfo.SECURITY_TYPE_OPEN -> SecurityType.OPEN
                else -> SecurityType.WPA2
            }
        }
        return SecurityType.WPA2
    }

    private fun mapScanResult(sr: ScanResult, nowMs: Long): WifiNetwork? {
        val bssid = sr.BSSID?.uppercase() ?: return null
        val freq = sr.frequency
        val band = ChannelAnalyzer.bandFromFrequency(freq)
        val channel = ChannelAnalyzer.channelFromFrequency(freq)
        val widthMhz = when (sr.channelWidth) {
            ScanResult.CHANNEL_WIDTH_40MHZ -> 40
            ScanResult.CHANNEL_WIDTH_80MHZ -> 80
            ScanResult.CHANNEL_WIDTH_160MHZ,
            ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                sr.channelWidth == ScanResult.CHANNEL_WIDTH_320MHZ
            ) 320 else 20
        }
        val rawSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sr.wifiSsid?.toString()?.removeSurrounding("\"") ?: ""
        } else {
            @Suppress("DEPRECATION")
            sr.SSID ?: ""
        }
        val isHidden = rawSsid.isBlank()
        val stdLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ChannelAnalyzer.wifiStandardLabel(sr.wifiStandard)
        } else {
            "Wi-Fi"
        }
        val rawIes: List<RawIe> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                sr.informationElements.map { el ->
                    val buf = el.bytes.duplicate()
                    val arr = ByteArray(buf.remaining())
                    buf.get(arr)
                    RawIe(id = el.id, bytes = arr, idExt = el.idExt)
                }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val ieSummary = IeDecoder.decode(sr.capabilities ?: "", rawIes, stdLabel)
        val center0 = if (sr.centerFreq0 > 0) sr.centerFreq0 else freq
        return WifiNetwork(
            bssid = bssid,
            ssid = if (isHidden) "Hidden Network" else rawSsid,
            isHidden = isHidden,
            rssiDbm = sr.level,
            frequencyMhz = freq,
            centerFreq0Mhz = center0,
            channel = channel,
            band = band,
            channelWidthMhz = widthMhz,
            capabilities = sr.capabilities ?: "",
            ie = ieSummary,
            vendor = OuiLookup.lookupVendor(bssid),
            isRandomizedMac = OuiLookup.isRandomizedMac(bssid),
            isDfs = ChannelAnalyzer.isDfsChannel(band, channel),
            isPsc6Ghz = ChannelAnalyzer.isPsc6Ghz(band, channel),
            wifiStandard = stdLabel,
            lastSeenMs = nowMs,
        )
    }

    private fun pruneWindow(nowMs: Long) {
        while (scanTimestampsMs.isNotEmpty() && nowMs - scanTimestampsMs.first() >= THROTTLE_WINDOW_MS) {
            scanTimestampsMs.removeFirst()
        }
    }
}
