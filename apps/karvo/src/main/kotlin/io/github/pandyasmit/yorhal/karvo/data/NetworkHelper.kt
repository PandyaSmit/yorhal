package io.github.pandyasmit.yorhal.karvo.data

import io.github.pandyasmit.yorhal.karvo.model.InterfaceAddr
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

object NetworkHelper {
    private val HOTSPOT_PREFIXES = listOf(
        "ap_br_", "ap", "swlan", "softap", "wlan1", "wlan2", "wlan3", "br", "rndis", "tether",
    )

    fun listLocalIpv4(preferHotspot: Boolean = false): List<InterfaceAddr> {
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
            // Intentionally avoid `!ni.isVirtual` so OEM bridged hotspot interfaces (`ap_br_*`, `br*`) remain visible.
            val name = ni.name.orEmpty().lowercase(Locale.ROOT)
            if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("dummy")) {
                continue
            }
            val addrs = ni.inetAddresses ?: continue
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    val ip = addr.hostAddress.orEmpty()
                    if (ip.isBlank()) continue
                    val hotspotLikely = isLikelyHotspot(name, ip)
                    result.add(InterfaceAddr(iface = ni.name.orEmpty(), ip = ip, isHotspotLikely = hotspotLikely))
                }
            }
        }

        return result.distinctBy { it.ip }.sortedWith(
            compareByDescending<InterfaceAddr> {
                if (preferHotspot) it.isHotspotLikely else !it.isHotspotLikely
            }.thenByDescending {
                it.ip.startsWith("192.168.")
            }.thenBy { it.iface },
        )
    }

    private fun isLikelyHotspot(ifaceLower: String, ip: String): Boolean {
        if (HOTSPOT_PREFIXES.any { ifaceLower.startsWith(it) }) return true
        // Common Android LocalOnlyHotspot / SoftAP subnets
        if (ip.startsWith("192.168.43.") || ip.startsWith("192.168.49.") || ip.startsWith("192.168.137.") || ip.startsWith("172.20.10.")) {
            return true
        }
        return false
    }
}
