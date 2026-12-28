package io.github.pandyasmit.yorhal.qylak.crypto

import java.net.URI
import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpConfig(
    val secretBase32: String,
    val digits: Int = 6,
    val periodSeconds: Int = 30,
    val algorithm: String = "SHA1",
)

data class TotpCode(
    val code: String,
    val formatted: String,
    val remainingSeconds: Int,
    val periodSeconds: Int,
    val progress: Float,
)

/**
 * Pure Kotlin/JVM RFC 6238 TOTP generator supporting raw Base32 secrets and `otpauth://` URIs.
 */
object TotpGenerator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun parse(rawInput: String): TotpConfig? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("otpauth://", ignoreCase = true)) {
            runCatching {
                val uri = URI(trimmed)
                val params = uri.rawQuery.orEmpty().split("&")
                    .mapNotNull { pair ->
                        val eq = pair.indexOf('=')
                        if (eq <= 0) null
                        else pair.substring(0, eq).lowercase(Locale.ROOT) to
                            java.net.URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                    }.toMap()
                val secret = cleanBase32(params["secret"].orEmpty())
                if (secret.isEmpty() || decodeBase32(secret) == null) return null
                val digits = params["digits"]?.toIntOrNull()?.takeIf { it in 6..8 } ?: 6
                val period = params["period"]?.toIntOrNull()?.takeIf { it in 10..120 } ?: 30
                val algo = when (params["algorithm"]?.uppercase(Locale.ROOT)) {
                    "SHA256" -> "SHA256"
                    "SHA512" -> "SHA512"
                    else -> "SHA1"
                }
                TotpConfig(secret, digits, period, algo)
            }.getOrNull()
        } else {
            val cleaned = cleanBase32(trimmed)
            if (cleaned.length < 8 || decodeBase32(cleaned) == null) null
            else TotpConfig(cleaned)
        }
    }

    fun generate(rawInput: String, epochSeconds: Long = System.currentTimeMillis() / 1000L): TotpCode? {
        val config = parse(rawInput) ?: return null
        val key = decodeBase32(config.secretBase32) ?: return null
        val counter = Math.floorDiv(epochSeconds, config.periodSeconds.toLong())
        val remaining = (config.periodSeconds - Math.floorMod(epochSeconds, config.periodSeconds.toLong())).toInt()

        val macAlgo = when (config.algorithm) {
            "SHA256" -> "HmacSHA256"
            "SHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(macAlgo)
        mac.init(SecretKeySpec(key, macAlgo))
        val digest = mac.doFinal(counterBytes)

        val offset = digest.last().toInt() and 0x0F
        val binary = ((digest[offset].toInt() and 0x7F) shl 24) or
            ((digest[offset + 1].toInt() and 0xFF) shl 16) or
            ((digest[offset + 2].toInt() and 0xFF) shl 8) or
            (digest[offset + 3].toInt() and 0xFF)
        val mod = 10.0.pow(config.digits).toInt()
        val code = (binary % mod).toString().padStart(config.digits, '0')
        val formatted = if (code.length == 6) "${code.substring(0, 3)} ${code.substring(3)}" else code
        return TotpCode(
            code = code,
            formatted = formatted,
            remainingSeconds = remaining,
            periodSeconds = config.periodSeconds,
            progress = remaining.toFloat() / config.periodSeconds.toFloat(),
        )
    }

    private fun cleanBase32(raw: String): String =
        raw.uppercase(Locale.ROOT).filter { it != ' ' && it != '-' && it != '=' }

    fun decodeBase32(input: String): ByteArray? {
        val cleaned = cleanBase32(input)
        if (cleaned.isEmpty()) return null
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(cleaned.length * 5 / 8)
        for (ch in cleaned) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return if (out.isEmpty()) null else out.toByteArray()
    }
}
