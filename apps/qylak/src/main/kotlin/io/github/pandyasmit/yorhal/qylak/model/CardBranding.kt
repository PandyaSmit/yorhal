package io.github.pandyasmit.yorhal.qylak.model

import androidx.compose.ui.graphics.Color

data class BankBrand(
    val key: String,
    val shortName: String,
    val displayName: String,
    val badgeBg: Color,
    val badgeInk: Color,
    val defaultGradientKey: String,
)

data class NetworkBrand(
    val key: String,
    val label: String,
)

data class CardTier(
    val key: String,
    val label: String,
    val bg: Color,
    val ink: Color,
)

/**
 * Built-in catalog of major Indian & global banks, 9 card networks, and metallic tiers.
 * Zero network fetches and zero external raster assets.
 */
object CardBranding {
    val banks: List<BankBrand> = listOf(
        // Major Indian banks
        BankBrand("hdfc", "HDFC", "HDFC Bank", Color(0xFF004C8F), Color.White, "cobalt"),
        BankBrand("icici", "ICICI", "ICICI Bank", Color(0xFF9C2E1B), Color.White, "sunset"),
        BankBrand("sbi", "SBI", "State Bank of India", Color(0xFF1A589C), Color.White, "lagoon"),
        BankBrand("axis", "AXIS", "Axis Bank", Color(0xFF97144D), Color.White, "berry"),
        BankBrand("kotak", "KOTAK", "Kotak Mahindra", Color(0xFFCC1F27), Color.White, "coral"),
        BankBrand("bob", "BOB", "Bank of Baroda", Color(0xFFD65A12), Color.White, "mango"),
        BankBrand("idfc", "IDFC", "IDFC FIRST Bank", Color(0xFF8B1D24), Color.White, "berry"),
        BankBrand("indusind", "INDS", "IndusInd Bank", Color(0xFF7E1D23), Color.White, "plum"),
        BankBrand("pnb", "PNB", "Punjab National Bank", Color(0xFF9A1B3A), Color.White, "berry"),
        BankBrand("canara", "CNRB", "Canara Bank", Color(0xFF0083B3), Color.White, "lagoon"),
        BankBrand("yes", "YES", "Yes Bank", Color(0xFF005AA7), Color.White, "cobalt"),
        BankBrand("federal", "FED", "Federal Bank", Color(0xFF0A4A8F), Color.White, "harbor"),
        BankBrand("rbl", "RBL", "RBL Bank", Color(0xFF283593), Color.White, "indigo"),
        BankBrand("au", "AU", "AU Small Finance", Color(0xFF5D2E8C), Color.White, "plum"),
        BankBrand("onecard", "1C", "OneCard", Color(0xFF1F242B), Color.White, "harbor"),
        BankBrand("sc", "SC", "Standard Chartered", Color(0xFF0A7A4E), Color.White, "mint"),
        // Global issuers
        BankBrand("hsbc", "HSBC", "HSBC", Color(0xFFDB0011), Color.White, "coral"),
        BankBrand("citi", "CITI", "Citibank", Color(0xFF003B70), Color.White, "cobalt"),
        BankBrand("amex", "AMEX", "American Express", Color(0xFF006FCF), Color.White, "lagoon"),
        BankBrand("dbs", "DBS", "DBS Bank", Color(0xFFD9261C), Color.White, "coral"),
        BankBrand("chase", "CHSE", "Chase", Color(0xFF117ACA), Color.White, "cobalt"),
        BankBrand("barclays", "BARC", "Barclays", Color(0xFF00AEEF), Color(0xFF082538), "lagoon"),
    )

    val networks: List<NetworkBrand> = listOf(
        NetworkBrand("Visa", "Visa"),
        NetworkBrand("Mastercard", "Mastercard"),
        NetworkBrand("RuPay", "RuPay"),
        NetworkBrand("Amex", "Amex"),
        NetworkBrand("Diners", "Diners Club"),
        NetworkBrand("Discover", "Discover"),
        NetworkBrand("JCB", "JCB"),
        NetworkBrand("UnionPay", "UnionPay"),
        NetworkBrand("Maestro", "Maestro"),
    )

    val tiers: List<CardTier> = listOf(
        CardTier("infinite", "INFINITE", Color(0xFFD9E2EC), Color(0xFF102A43)),
        CardTier("signature", "SIGNATURE", Color(0xFFE9D8A6), Color(0xFF2D2100)),
        CardTier("world_elite", "WORLD ELITE", Color(0xFFE2E8F0), Color(0xFF0F172A)),
        CardTier("select", "SELECT", Color(0xFFCDE7F0), Color(0xFF002430)),
        CardTier("platinum", "PLATINUM", Color(0xFFD8DEE9), Color(0xFF1E293B)),
        CardTier("gold", "GOLD", Color(0xFFF6D365), Color(0xFF3E2600)),
        CardTier("titanium", "TITANIUM", Color(0xFFCBD5E1), Color(0xFF1E293B)),
    )

    fun findBank(key: String?): BankBrand? =
        key?.takeIf { it.isNotBlank() }?.let { k -> banks.firstOrNull { it.key.equals(k, ignoreCase = true) } }

    fun findTier(key: String?): CardTier? =
        key?.takeIf { it.isNotBlank() }?.let { k -> tiers.firstOrNull { it.key.equals(k, ignoreCase = true) } }
}
