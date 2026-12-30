package io.github.pandyasmit.yorhal.karvo.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.github.pandyasmit.yorhal.karvo.model.InterfaceAddr
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

object NetworkHelper {
    private val HOTSPOT_PREFIXES = listOf(
        "ap_br_", "ap", "swlan", "softap", "wlan1", "wlan2", "wlan3", "wifi_ap", "br", "rndis", "tether", "p2p-wlan",
    )

    private val EXCLUDED_CONTAINS = listOf(
        "rmnet", "ccmni", "clat", "epdg", "v4-", "seth", "pdp", "wwan", "dummy", "tun", "ppp", "ipsec", "lo",
    )

    /**
     * Lists non-cellular, non-VPN local IPv4 interfaces suitable for hosting Karvo.
     *
     * Intentionally does NOT filter on `!ni.isVirtual` so OEM bridged hotspot interfaces
     * (such as `ap_br_wlan2` or `br0`) remain visible.
     *
     * When [preferHotspot] is true, any IP not present in [preHotspotIps] is promoted as a
     * newly created hotspot interface even if the OEM uses an unusual interface name or subnet.
     */
    fun listLocalIpv4(
        context: Context? = null,
        preferHotspot: Boolean = false,
        preHotspotIps: Set<String> = emptySet(),
    ): List<InterfaceAddr> {
        val cellularIps = if (context != null) getCellularAndVpnIps(context) else emptySet()
        val result = mutableListOf<InterfaceAddr>()
        val interfaces = try {
            NetworkInterface.getNetworkInterfaces()
        } catch (_: Exception) {
            return emptyList()
        } ?: return emptyList()

        while (interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            val up = try {
                ni.isUp && !ni.isLoopback
            } catch (_: Exception) {
                false
            }
            if (!up) continue
            val rawName = ni.name.orEmpty()
            if (isExcludedInterfaceName(rawName)) continue

            val addrs = ni.inetAddresses ?: continue
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    val ip = addr.hostAddress.orEmpty()
                    if (ip.isBlank() || ip in cellularIps) continue
                    // Skip CGNAT range (100.64.0.0/10) commonly used by mobile carriers.
                    if (isCarrierGradeNat(ip)) continue
                    val hotspotLikely = isLikelyHotspot(rawName, ip) || (preferHotspot && ip !in preHotspotIps && preHotspotIps.isNotEmpty())
                    result.add(InterfaceAddr(iface = rawName, ip = ip, isHotspotLikely = hotspotLikely))
                }
            }
        }

        return sortInterfaces(result.distinctBy { it.ip }, preferHotspot, preHotspotIps)
    }

    internal fun sortInterfaces(
        list: List<InterfaceAddr>,
        preferHotspot: Boolean,
        preHotspotIps: Set<String> = emptySet(),
    ): List<InterfaceAddr> = list.sortedWith(
        compareByDescending<InterfaceAddr> {
            preferHotspot && preHotspotIps.isNotEmpty() && it.ip !in preHotspotIps
        }.thenByDescending {
            if (preferHotspot) it.isHotspotLikely else !it.isHotspotLikely
        }.thenByDescending {
            it.ip.startsWith("192.168.")
        }.thenBy { it.iface },
    )

    internal fun isExcludedInterfaceName(ifaceName: String): Boolean {
        val name = ifaceName.lowercase(Locale.ROOT)
        if (name == "lo") return true
        return EXCLUDED_CONTAINS.any { token ->
            if (token == "lo") false else name.contains(token)
        }
    }

    internal fun isLikelyHotspot(ifaceName: String, ip: String): Boolean {
        val name = ifaceName.lowercase(Locale.ROOT)
        if (HOTSPOT_PREFIXES.any { name.startsWith(it) }) return true
        // Common Android LocalOnlyHotspot / Personal Hotspot subnets
        if (
            ip.startsWith("192.168.43.") ||
            ip.startsWith("192.168.49.") ||
            ip.startsWith("192.168.137.") ||
            ip.startsWith("172.20.10.")
        ) {
            return true
        }
        return false
    }

    internal fun isCarrierGradeNat(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4) return false
        val first = parts[0].toIntOrNull() ?: return false
        val second = parts[1].toIntOrNull() ?: return false
        return first == 100 && second in 64..127
    }

    private fun getCellularAndVpnIps(context: Context): Set<String> {
        val out = mutableSetOf<String>()
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return emptySet()
            @Suppress("DEPRECATION")
            for (net in cm.allNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                val isCellOrVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                if (!isCellOrVpn) continue
                val lp = cm.getLinkProperties(net) ?: continue
                for (la in lp.linkAddresses) {
                    val addr = la.address
                    if (addr is Inet4Address) {
                        addr.hostAddress?.let(out::add)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return out
    }
}
