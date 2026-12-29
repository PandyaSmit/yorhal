package io.github.pandyasmit.yorhal.siqor.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import io.github.pandyasmit.yorhal.siqor.model.HotspotClient
import io.github.pandyasmit.yorhal.siqor.model.LocalOnlyHotspotState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class DetectedHotspotInterface(
    val isActive: Boolean,
    val interfaceName: String = "",
    val localIp: String = "",
    val subnetPrefix: Int = 24,
    val subnetCidr: String = "",
)

data class DeviceHealthReadout(
    val batteryPct: Int,
    val isCharging: Boolean,
    val tempCelsius: Float,
)

/**
 * Dependable Hotspot Workbench backend:
 * - Mode A: Detects active system internet hotspot interface, battery/thermal, TrafficStats bytes,
 *   and best-effort LAN client discovery (TCP/ICMP + mDNS — honest about Android 10+ ARP restrictions).
 * - Mode B: Real 1-tap Local-Only Offline Hotspot via WifiManager.startLocalOnlyHotspot().
 */
class HotspotManager(context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var localOnlyReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private val HOTSPOT_IF_PREFIXES = listOf("ap", "swlan", "softap", "wlan1", "wlan2", "rndis", "bt-pan")
    }

    /** Detects likely active tethering/hotspot IPv4 interface without root or private APIs. */
    fun detectHotspotInterface(): DetectedHotspotInterface {
        val ifaces = runCatching {
            NetworkInterface.getNetworkInterfaces()?.let { Collections.list(it) } ?: emptyList()
        }.getOrDefault(emptyList())

        for (iface in ifaces) {
            val isUp = runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)
            if (!isUp) continue
            val name = iface.name.lowercase()
            val matchesName = HOTSPOT_IF_PREFIXES.any { name.startsWith(it) }
            val addrs = iface.interfaceAddresses
            val ipv4 = addrs.firstOrNull { it.address is Inet4Address } ?: continue
            val ip = ipv4.address.hostAddress ?: continue
            val matchesSubnet = ip.startsWith("192.168.43.") ||
                ip.startsWith("192.168.137.") ||
                ip.startsWith("192.168.225.") ||
                ip.startsWith("10.42.0.") ||
                (matchesName && (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")))
            if (matchesName || matchesSubnet) {
                val prefix = ipv4.networkPrefixLength.toInt().coerceIn(8, 30)
                val base = ip.substringBeforeLast('.') + ".0/$prefix"
                return DetectedHotspotInterface(
                    isActive = true,
                    interfaceName = iface.name,
                    localIp = ip,
                    subnetPrefix = prefix,
                    subnetCidr = base,
                )
            }
        }
        return DetectedHotspotInterface(isActive = false)
    }

    fun readDeviceHealth(): DeviceHealthReadout {
        val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return DeviceHealthReadout(
            batteryPct = pct,
            isCharging = charging,
            tempCelsius = tempTenths / 10f,
        )
    }

    /** Returns total device Tx/Rx bytes for delta tracking (never returns UNSUPPORTED directly). */
    fun readTotalTrafficBytes(): Pair<Long, Long> {
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        return tx to rx
    }

    @SuppressLint("MissingPermission")
    fun startLocalOnlyHotspot(onUpdate: (LocalOnlyHotspotState) -> Unit) {
        stopLocalOnlyHotspot()
        onUpdate(LocalOnlyHotspotState(isStarting = true))
        runCatching {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                        localOnlyReservation = reservation
                        val (ssid, pass, band) = extractLocalOnlyConfig(reservation)
                        onUpdate(
                            LocalOnlyHotspotState(
                                isStarting = false,
                                isRunning = true,
                                ssid = ssid,
                                passphrase = pass,
                                bandLabel = band,
                            ),
                        )
                    }

                    override fun onStopped() {
                        localOnlyReservation = null
                        onUpdate(LocalOnlyHotspotState(isStarting = false, isRunning = false))
                    }

                    override fun onFailed(reason: Int) {
                        localOnlyReservation = null
                        val msg = when (reason) {
                            ERROR_NO_CHANNEL -> "No free Wi-Fi channel available right now."
                            ERROR_GENERIC -> "Android declined to start the offline hotspot."
                            ERROR_INCOMPATIBLE_MODE -> "Turn off the system hotspot or Wi-Fi Direct first."
                            ERROR_TETHERING_DISALLOWED -> "Hotspot is restricted by device policy."
                            else -> "Could not start local hotspot (code $reason)."
                        }
                        onUpdate(LocalOnlyHotspotState(isStarting = false, isRunning = false, error = msg))
                    }
                },
                mainHandler,
            )
        }.onFailure { err ->
            onUpdate(
                LocalOnlyHotspotState(
                    isStarting = false,
                    isRunning = false,
                    error = err.message ?: "Local-only hotspot requires Location permission.",
                ),
            )
        }
    }

    fun stopLocalOnlyHotspot() {
        runCatching { localOnlyReservation?.close() }
        localOnlyReservation = null
    }

    @Suppress("DEPRECATION")
    private fun extractLocalOnlyConfig(res: WifiManager.LocalOnlyHotspotReservation): Triple<String, String, String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val softAp = res.softApConfiguration
            val ssid = softAp.wifiSsid?.toString()?.removeSurrounding("\"")
                ?: softAp.ssid?.removeSurrounding("\"")
                ?: "Local Hotspot"
            val pass = softAp.passphrase ?: ""
            val rawStr = runCatching { softAp.toString() }.getOrDefault("")
            val band = when {
                rawStr.contains("6G", ignoreCase = true) || rawStr.contains("band=4", ignoreCase = true) -> "6 GHz"
                rawStr.contains("5G", ignoreCase = true) || rawStr.contains("band=2", ignoreCase = true) -> "5 GHz"
                rawStr.contains("2.4", ignoreCase = true) || rawStr.contains("band=1", ignoreCase = true) -> "2.4 GHz"
                else -> "Auto (Local AP)"
            }
            Triple(ssid, pass, band)
        } else {
            val cfg = res.wifiConfiguration
            Triple(cfg?.SSID?.removeSurrounding("\"") ?: "Local Hotspot", cfg?.preSharedKey ?: "", "2.4 GHz")
        }
    }

    /**
     * Best-effort hotspot client probe: bounded parallel reachability + TCP port checks on the /24 subnet.
     * Note: Android 10+ hides /proc/net/arp from apps, so silent devices that drop ICMP/probes may not appear.
     */
    suspend fun probeSubnetClients(localIp: String): List<HotspotClient> = withContext(Dispatchers.IO) {
        val parts = localIp.split('.')
        if (parts.size != 4) return@withContext emptyList()
        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
        val selfHost = parts[3].toIntOrNull() ?: -1

        val mdnsHints = ConcurrentHashMap<String, String>()
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        val serviceTypes = listOf("_http._tcp.", "_ipp._tcp.", "_googlecast._tcp.", "_airplay._tcp.")
        for (type in serviceTypes) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit
                override fun onServiceFound(service: NsdServiceInfo) {
                    runCatching {
                        nsdManager.resolveService(
                            service,
                            object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, code: Int) = Unit
                                override fun onServiceResolved(info: NsdServiceInfo) {
                                    val hostIp = info.host?.hostAddress ?: return
                                    mdnsHints[hostIp] = info.serviceName.take(28)
                                }
                            },
                        )
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            }
            if (runCatching { nsdManager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess) {
                listeners.add(listener)
            }
        }

        val candidates = (1..254).filter { it != selfHost }
        val found = Collections.synchronizedList(mutableListOf<HotspotClient>())

        try {
            // Bounded chunks of 32 concurrent probes so it completes quickly without draining battery
            for (chunk in candidates.chunked(32)) {
                coroutineScope {
                    chunk.map { lastOctet ->
                        async {
                            val ip = "$prefix.$lastOctet"
                            val start = System.currentTimeMillis()
                            val reachable = runCatching {
                                InetAddress.getByName(ip).isReachable(180)
                            }.getOrDefault(false) || checkCommonPort(ip)
                            if (reachable) {
                                val rtt = (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
                                val host = runCatching {
                                    val canonical = InetAddress.getByName(ip).canonicalHostName
                                    if (canonical == ip) "LAN Device" else canonical
                                }.getOrDefault("LAN Device")
                                found.add(
                                    HotspotClient(
                                        ip = ip,
                                        hostName = mdnsHints[ip] ?: host,
                                        vendor = "ARP hidden by Android",
                                        serviceHint = mdnsHints[ip] ?: "",
                                        isReachable = true,
                                        latencyMs = rtt,
                                    ),
                                )
                            }
                        }
                    }.awaitAll()
                }
            }
        } finally {
            for (l in listeners) {
                runCatching { nsdManager.stopServiceDiscovery(l) }
            }
        }

        // Also surface any mDNS responders that dropped ICMP/TCP
        val knownIps = found.map { it.ip }.toSet()
        for ((ip, name) in mdnsHints) {
            if (ip !in knownIps && ip != localIp) {
                found.add(
                    HotspotClient(
                        ip = ip,
                        hostName = name,
                        vendor = "mDNS responder",
                        serviceHint = name,
                        isReachable = true,
                        latencyMs = null,
                    ),
                )
            }
        }
        found.sortedBy { it.ip.substringAfterLast('.').toIntOrNull() ?: 999 }
    }

    private fun checkCommonPort(ip: String): Boolean {
        val ports = intArrayOf(80, 443, 53, 8080, 62078)
        for (port in ports) {
            val ok = runCatching {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ip, port), 120)
                    true
                }
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }
}
