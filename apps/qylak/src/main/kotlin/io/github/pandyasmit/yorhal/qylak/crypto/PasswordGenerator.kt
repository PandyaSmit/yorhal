package io.github.pandyasmit.yorhal.qylak.crypto

import java.security.SecureRandom
import kotlin.math.log2

enum class GeneratorMode(val label: String) {
    RANDOM("Random"),
    PASSPHRASE("Passphrase"),
    PIN("PIN"),
}

enum class PasswordStrength(val label: String, val bars: Int) {
    WEAK("Weak", 1),
    FAIR("Fair", 2),
    STRONG("Strong", 3),
    EXCELLENT("Fortress", 4),
}

data class GeneratorConfig(
    val mode: GeneratorMode = GeneratorMode.RANDOM,
    val length: Int = 20,
    val includeUpper: Boolean = true,
    val includeLower: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val avoidAmbiguous: Boolean = false,
    val wordCount: Int = 5,
    val separator: String = "-",
    val capitalizeWords: Boolean = true,
    val includeWordNumber: Boolean = true,
    val pinLength: Int = 6,
)

data class GeneratedSecret(
    val value: String,
    val entropyBits: Int,
    val strength: PasswordStrength,
)

object PasswordGenerator {
    private val rng = SecureRandom()

    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{}?"
    private val AMBIGUOUS = setOf('0', 'O', 'o', '1', 'l', 'I', '|')

    // Compact offline word list (256 memorable, non-obscure words → 8 bits/word).
    private val WORD_LIST = arrayOf(
        "amber", "anchor", "apple", "apron", "atlas", "autumn", "badge", "bamboo",
        "banner", "basin", "beacon", "berry", "birch", "bison", "bloom", "boulder",
        "breeze", "brick", "bridge", "brook", "brush", "bubble", "canyon", "carbon",
        "cargo", "carpet", "castle", "cedar", "cello", "chalk", "cherry", "chime",
        "cider", "circle", "citrus", "cliff", "clock", "cloud", "clover", "cobalt",
        "coffee", "comet", "compass", "copper", "coral", "cotton", "crane", "creek",
        "crest", "crown", "crystal", "cypress", "dagger", "daisy", "dawn", "delta",
        "desert", "diamond", "dolphin", "dragon", "drift", "dune", "eagle", "echo",
        "ember", "emerald", "engine", "falcon", "fable", "fennel", "fern", "fiddle",
        "field", "finch", "fjord", "flame", "flash", "flint", "flora", "flute",
        "forest", "fossil", "fox", "frost", "garden", "garnet", "geyser", "glacier",
        "glade", "glass", "globe", "grain", "granite", "grape", "grove", "harbor",
        "harvest", "hawk", "hazel", "hearth", "heather", "helmet", "heron", "honey",
        "horizon", "indigo", "island", "ivory", "jacket", "jade", "jasmine", "jasper",
        "jigsaw", "jungle", "juniper", "kayak", "kettle", "kestrel", "kite", "koala",
        "lagoon", "lantern", "larch", "lark", "laser", "laurel", "lemon", "lichen",
        "lilac", "linden", "linen", "lotus", "lumen", "lunar", "magnet", "mango",
        "maple", "marble", "marsh", "meadow", "melon", "mercury", "mesa", "meteor",
        "mint", "mirror", "mist", "monsoon", "mosaic", "moss", "moth", "nebula",
        "nectar", "needle", "nettle", "nimbus", "nutmeg", "oasis", "ocean", "olive",
        "onyx", "opal", "orbit", "orchid", "origin", "osprey", "otter", "owl",
        "paddle", "palace", "panda", "paper", "parcel", "parlor", "pebble", "pelican",
        "pepper", "petal", "pewter", "piano", "pillar", "pine", "planet", "plaza",
        "plum", "pocket", "pollen", "poplar", "portal", "prism", "puffin", "pulse",
        "quartz", "quiver", "rabbit", "radar", "radius", "rain", "raven", "reef",
        "ribbon", "ridge", "ripple", "river", "robin", "rocket", "rowan", "ruby",
        "saddle", "saffron", "sage", "salmon", "sandal", "saturn", "scarf", "scone",
        "scroll", "shadow", "shell", "shield", "silver", "siren", "sketch", "slate",
        "snow", "solar", "sorrel", "spark", "sparrow", "spice", "spiral", "spruce",
        "star", "stone", "storm", "stream", "summit", "sunset", "swift", "symbol",
        "tango", "teapot", "temple", "thimble", "thistle", "thrush", "thunder", "tiger",
        "timber", "topaz", "torch", "trail", "tundra", "tulip", "tunnel", "valley",
    )

    fun generate(config: GeneratorConfig): GeneratedSecret = when (config.mode) {
        GeneratorMode.RANDOM -> generateRandom(config)
        GeneratorMode.PASSPHRASE -> generatePassphrase(config)
        GeneratorMode.PIN -> generatePin(config.pinLength.coerceIn(4, 12))
    }

    private fun generateRandom(config: GeneratorConfig): GeneratedSecret {
        val filter: (String) -> String = { src ->
            if (config.avoidAmbiguous) src.filter { it !in AMBIGUOUS } else src
        }
        val pools = mutableListOf<String>()
        if (config.includeUpper) pools.add(filter(UPPER))
        if (config.includeLower) pools.add(filter(LOWER))
        if (config.includeDigits) pools.add(filter(DIGITS))
        if (config.includeSymbols) pools.add(filter(SYMBOLS))
        // Empty-pool guard: always keep lowercase if caller turned every toggle off.
        if (pools.isEmpty()) pools.add(filter(LOWER))

        val len = config.length.coerceIn(8, 64)
        val combined = pools.joinToString("")
        val chars = CharArray(len)
        // Guarantee at least one character from each enabled pool when length permits.
        var idx = 0
        for (pool in pools) {
            if (idx < len) chars[idx++] = pool[rng.nextInt(pool.length)]
        }
        while (idx < len) {
            chars[idx++] = combined[rng.nextInt(combined.length)]
        }
        // Fisher-Yates shuffle
        for (i in chars.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        val entropy = (len * log2(combined.length.toDouble())).toInt()
        return GeneratedSecret(String(chars), entropy, strengthForBits(entropy))
    }

    private fun generatePassphrase(config: GeneratorConfig): GeneratedSecret {
        val count = config.wordCount.coerceIn(4, 8)
        val words = Array(count) {
            val raw = WORD_LIST[rng.nextInt(WORD_LIST.size)]
            if (config.capitalizeWords) raw.replaceFirstChar { it.uppercaseChar() } else raw
        }
        val base = words.joinToString(config.separator)
        val final = if (config.includeWordNumber) "$base${config.separator}${rng.nextInt(10, 99)}" else base
        val entropy = (count * log2(WORD_LIST.size.toDouble()) + if (config.includeWordNumber) 6.5 else 0.0).toInt()
        return GeneratedSecret(final, entropy, strengthForBits(entropy))
    }

    private fun generatePin(length: Int): GeneratedSecret {
        val value = buildString(length) {
            repeat(length) { append(rng.nextInt(10)) }
        }
        val entropy = (length * log2(10.0)).toInt()
        return GeneratedSecret(value, entropy, strengthForBits(entropy))
    }

    fun estimateEntropyBits(password: String): Int {
        if (password.isEmpty()) return 0
        var pool = 0
        if (password.any { it in 'a'..'z' }) pool += 26
        if (password.any { it in 'A'..'Z' }) pool += 26
        if (password.any { it in '0'..'9' }) pool += 10
        if (password.any { !it.isLetterOrDigit() }) pool += 32
        if (pool == 0) pool = 10
        return (password.length * log2(pool.toDouble())).toInt()
    }

    fun strengthForBits(bits: Int): PasswordStrength = when {
        bits < 40 -> PasswordStrength.WEAK
        bits < 60 -> PasswordStrength.FAIR
        bits < 80 -> PasswordStrength.STRONG
        else -> PasswordStrength.EXCELLENT
    }
}
