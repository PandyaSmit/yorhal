package io.github.pandyasmit.yorhal.siqor.domain

/**
 * Offline IEEE OUI lookup (150+ common consumer, enterprise, mobile, and IoT prefixes)
 * plus IEEE 802 locally-administered / randomized MAC address detection.
 */
object OuiLookup {

    /**
     * Returns true when the second-least-significant bit of the first octet is 1
     * (unicast locally administered address, commonly used for Wi-Fi MAC randomization).
     */
    fun isRandomizedMac(mac: String): Boolean {
        val hex = mac.trim().replace(":", "").replace("-", "").replace(".", "")
        if (hex.length < 2) return false
        val firstOctet = hex.substring(0, 2).toIntOrNull(16) ?: return false
        val isMulticast = (firstOctet and 0x01) != 0
        val isLocal = (firstOctet and 0x02) != 0
        return !isMulticast && isLocal
    }

    fun normalizePrefix(mac: String): String? {
        val hex = mac.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }
        if (hex.length < 6) return null
        return "${hex.substring(0, 2)}:${hex.substring(2, 4)}:${hex.substring(4, 6)}"
    }

    fun lookupVendor(mac: String): String {
        if (mac.isBlank() || mac == "02:00:00:00:00:00") return "Private / Redacted"
        val prefix = normalizePrefix(mac) ?: return "Unknown"
        PREFIXES[prefix]?.let { return it }
        if (isRandomizedMac(mac)) return "Randomized MAC"
        return "Unknown"
    }

    val entryCount: Int get() = PREFIXES.size

    private val PREFIXES: Map<String, String> = mapOf(
        // TP-Link
        "00:31:92" to "TP-Link", "10:27:F5" to "TP-Link", "14:EB:B6" to "TP-Link",
        "1C:3B:F3" to "TP-Link", "30:B5:C2" to "TP-Link", "34:60:F9" to "TP-Link",
        "50:C7:BF" to "TP-Link", "54:AF:97" to "TP-Link", "60:32:B1" to "TP-Link",
        "74:DA:88" to "TP-Link", "84:16:F9" to "TP-Link", "98:DA:C4" to "TP-Link",
        "A0:F3:C1" to "TP-Link", "AC:84:C6" to "TP-Link", "B0:4E:26" to "TP-Link",
        "B0:A7:B9" to "TP-Link", "C0:25:E9" to "TP-Link", "D8:07:B6" to "TP-Link",
        "E8:48:B8" to "TP-Link", "F4:F2:6D" to "TP-Link",
        // Netgear
        "00:14:6C" to "Netgear", "08:BD:43" to "Netgear", "10:0C:6B" to "Netgear",
        "20:4E:7F" to "Netgear", "28:80:88" to "Netgear", "44:94:FC" to "Netgear",
        "6C:B0:CE" to "Netgear", "80:37:73" to "Netgear", "9C:3D:CF" to "Netgear",
        "A0:40:A0" to "Netgear", "C0:FF:D4" to "Netgear", "E0:46:9A" to "Netgear",
        // ASUS
        "04:92:26" to "ASUS", "04:D4:C4" to "ASUS", "10:7B:44" to "ASUS",
        "1C:87:2C" to "ASUS", "2C:FD:A1" to "ASUS", "38:D5:47" to "ASUS",
        "40:B0:76" to "ASUS", "50:46:5D" to "ASUS", "60:45:CB" to "ASUS",
        "70:8B:CD" to "ASUS", "9C:5C:8E" to "ASUS", "AC:22:0B" to "ASUS",
        "B0:6E:BF" to "ASUS", "D4:5D:64" to "ASUS", "F0:2F:74" to "ASUS",
        // Ubiquiti
        "00:27:22" to "Ubiquiti", "04:18:D6" to "Ubiquiti", "18:E8:29" to "Ubiquiti",
        "24:5A:4C" to "Ubiquiti", "24:A4:3C" to "Ubiquiti", "44:D9:E7" to "Ubiquiti",
        "60:22:32" to "Ubiquiti", "68:72:51" to "Ubiquiti", "70:A7:41" to "Ubiquiti",
        "74:83:C2" to "Ubiquiti", "78:8A:20" to "Ubiquiti", "80:2A:A8" to "Ubiquiti",
        "B4:FB:E4" to "Ubiquiti", "DC:9F:DB" to "Ubiquiti", "E0:63:DA" to "Ubiquiti",
        "F0:9F:C2" to "Ubiquiti", "FC:EC:DA" to "Ubiquiti",
        // Cisco / Meraki / Linksys
        "00:1B:D5" to "Cisco", "00:24:97" to "Cisco", "0C:8D:DB" to "Cisco Meraki",
        "34:56:FE" to "Cisco Meraki", "88:15:44" to "Cisco Meraki", "E0:55:3D" to "Cisco Meraki",
        "00:18:F8" to "Linksys", "14:91:82" to "Linksys", "20:AA:4B" to "Linksys",
        "30:23:03" to "Linksys", "58:EF:68" to "Linksys", "C0:56:27" to "Linksys",
        // Aruba / HPE / Ruckus
        "00:0B:86" to "Aruba", "18:64:72" to "Aruba", "20:4C:03" to "Aruba",
        "24:DE:C6" to "Aruba", "40:E3:D6" to "Aruba", "6C:F3:7F" to "Aruba",
        "94:B4:0F" to "Aruba", "AC:A3:1E" to "Aruba", "D8:C7:C8" to "Aruba",
        "00:24:82" to "Ruckus", "2C:E6:CC" to "Ruckus", "58:93:96" to "Ruckus",
        "74:91:1A" to "Ruckus", "C0:C5:20" to "Ruckus",
        // MikroTik
        "00:0C:42" to "MikroTik", "18:FD:74" to "MikroTik", "2C:C8:1B" to "MikroTik",
        "48:8F:5A" to "MikroTik", "64:D1:54" to "MikroTik", "74:4D:28" to "MikroTik",
        "B8:69:F4" to "MikroTik", "C4:AD:34" to "MikroTik", "CC:2D:E0" to "MikroTik",
        "D4:CA:6D" to "MikroTik", "DC:2C:6E" to "MikroTik", "E4:8D:8C" to "MikroTik",
        // D-Link
        "00:17:9A" to "D-Link", "14:D6:4D" to "D-Link", "1C:7E:E5" to "D-Link",
        "28:10:7B" to "D-Link", "34:08:04" to "D-Link", "78:54:2E" to "D-Link",
        "90:94:E4" to "D-Link", "C8:D3:A3" to "D-Link", "F0:7D:68" to "D-Link",
        // Huawei / ZTE / Nokia / FiberHome
        "00:E0:FC" to "Huawei", "04:FE:8D" to "Huawei", "24:44:27" to "Huawei",
        "28:6E:D4" to "Huawei", "48:46:FB" to "Huawei", "54:89:98" to "Huawei",
        "70:72:3C" to "Huawei", "80:B6:86" to "Huawei", "9C:C1:72" to "Huawei",
        "B4:43:26" to "Huawei", "CC:A2:23" to "Huawei", "F4:C7:14" to "Huawei",
        "14:60:80" to "ZTE", "2C:26:C5" to "ZTE", "34:4D:EA" to "ZTE",
        "54:22:F8" to "ZTE", "68:1A:B2" to "ZTE", "84:74:60" to "ZTE",
        "B0:75:D5" to "ZTE", "CC:7B:35" to "ZTE", "E4:7E:66" to "ZTE",
        "04:20:84" to "Nokia", "20:08:89" to "Nokia", "58:6D:8F" to "Nokia",
        "68:9E:29" to "Nokia", "90:0A:62" to "Nokia", "A4:7A:A4" to "Nokia",
        "28:D1:AF" to "FiberHome", "60:A4:B7" to "FiberHome", "78:1D:BA" to "FiberHome",
        // Apple / Google / Samsung / Xiaomi / OnePlus
        "00:17:F2" to "Apple", "04:0C:CE" to "Apple", "18:AF:61" to "Apple",
        "28:CF:E9" to "Apple", "3C:22:FB" to "Apple", "40:6C:8F" to "Apple",
        "60:03:08" to "Apple", "70:56:81" to "Apple", "8C:85:90" to "Apple",
        "A4:83:E7" to "Apple", "BC:92:6B" to "Apple", "F0:18:98" to "Apple",
        "00:1A:11" to "Google", "3C:5A:B4" to "Google", "54:60:09" to "Google",
        "94:EB:2C" to "Google", "D8:6C:63" to "Google", "F4:F5:D8" to "Google",
        "00:12:47" to "Samsung", "14:49:E0" to "Samsung", "24:4B:03" to "Samsung",
        "38:01:97" to "Samsung", "50:CC:F8" to "Samsung", "78:47:1D" to "Samsung",
        "84:25:DB" to "Samsung", "A0:82:1F" to "Samsung", "BC:14:85" to "Samsung",
        "CC:07:AB" to "Samsung", "E4:7C:F9" to "Samsung",
        "04:CF:8C" to "Xiaomi", "14:F6:5A" to "Xiaomi", "28:6C:07" to "Xiaomi",
        "34:80:B3" to "Xiaomi", "50:EC:50" to "Xiaomi", "64:09:80" to "Xiaomi",
        "78:11:DC" to "Xiaomi", "8C:BE:BE" to "Xiaomi", "9C:99:A0" to "Xiaomi",
        "D4:97:0B" to "Xiaomi", "F0:B4:29" to "Xiaomi", "F8:A4:5F" to "Xiaomi",
        "94:65:2D" to "OnePlus", "C0:EE:FB" to "OnePlus", "AC:37:43" to "OnePlus",
        // Amazon / eero / Intel / Realtek / Espressif / Raspberry Pi / Qualcomm
        "18:74:2E" to "Amazon", "34:D2:70" to "Amazon", "44:65:0D" to "Amazon",
        "68:54:FD" to "Amazon", "74:C2:46" to "Amazon", "A0:02:DC" to "Amazon",
        "FC:65:DE" to "Amazon", "40:4D:7F" to "eero", "C8:B4:22" to "eero",
        "00:1B:77" to "Intel", "34:13:E8" to "Intel", "48:51:B7" to "Intel",
        "80:86:F2" to "Intel", "A4:34:D9" to "Intel", "D4:3D:7E" to "Intel",
        "00:E0:4C" to "Realtek", "48:5D:60" to "Realtek", "80:1F:02" to "Realtek",
        "18:FE:34" to "Espressif", "24:0A:C4" to "Espressif", "30:AE:A4" to "Espressif",
        "84:F3:EB" to "Espressif", "A4:CF:12" to "Espressif", "CC:50:E3" to "Espressif",
        "B8:27:EB" to "Raspberry Pi", "DC:A6:32" to "Raspberry Pi", "E4:5F:01" to "Raspberry Pi",
        "2C:CF:67" to "Raspberry Pi", "00:03:7F" to "Qualcomm", "00:0A:F5" to "Qualcomm",
        // Tenda / Mercusys / Netis / Syrotech / Jio / Reliance
        "C8:3A:35" to "Tenda", "D8:32:14" to "Tenda", "50:2B:73" to "Tenda",
        "04:95:E6" to "Tenda", "90:9A:4A" to "Mercusys", "C0:06:C3" to "Mercusys",
        "E4:FA:C4" to "Mercusys", "00:72:63" to "Netis", "E4:BE:ED" to "Netis",
        "B4:A7:C6" to "Syrotech", "78:98:E8" to "D-Link", "44:AD:D9" to "D-Link",
    )
}
