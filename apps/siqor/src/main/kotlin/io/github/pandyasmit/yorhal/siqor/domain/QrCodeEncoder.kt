package io.github.pandyasmit.yorhal.siqor.domain

import io.github.pandyasmit.yorhal.siqor.model.SecurityType
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin Wi-Fi QR payload formatter and ISO/IEC 18004 byte-mode QR encoder
 * (Versions 1..10, ECC Level M) — zero external dependencies required.
 */
object QrCodeEncoder {

    fun escapeWifiField(value: String): String {
        val out = StringBuilder(value.length + 4)
        for (ch in value) {
            when (ch) {
                '\\', ';', ',', ':', '"' -> {
                    out.append('\\')
                    out.append(ch)
                }
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    fun buildWifiPayload(
        ssid: String,
        password: String,
        security: SecurityType,
        hidden: Boolean = false,
    ): String {
        val type = when (security) {
            SecurityType.OPEN, SecurityType.OWE -> "nopass"
            SecurityType.WEP -> "WEP"
            SecurityType.WPA3 -> "SAE"
            else -> "WPA"
        }
        val sb = StringBuilder()
        sb.append("WIFI:T:").append(type).append(';')
        sb.append("S:").append(escapeWifiField(ssid)).append(';')
        if (type != "nopass" && password.isNotEmpty()) {
            sb.append("P:").append(escapeWifiField(password)).append(';')
        }
        if (hidden) sb.append("H:true;")
        sb.append(';')
        return sb.toString()
    }

    /** Encodes [text] into a square boolean matrix (true = dark module) using ECC Level M. */
    fun encode(text: String): Array<BooleanArray> {
        val payload = text.toByteArray(StandardCharsets.UTF_8)
        val version = chooseVersionM(payload.size)
        val spec = VERSION_SPECS_M[version - 1]
        val size = 17 + 4 * version

        val dataBits = BitBuffer()
        // Mode: Byte = 0100
        dataBits.append(0b0100, 4)
        // Character count indicator: 8 bits for versions 1..9, 16 bits for 10+
        val countBits = if (version <= 9) 8 else 16
        dataBits.append(payload.size, countBits)
        for (byte in payload) {
            dataBits.append(byte.toInt() and 0xFF, 8)
        }

        val totalDataCodewords = spec.totalDataCodewords
        val maxDataBits = totalDataCodewords * 8
        // Terminator (up to 4 zero bits)
        val terminator = minOf(4, maxDataBits - dataBits.length)
        dataBits.append(0, terminator)
        // Byte align
        val padToByte = (8 - (dataBits.length % 8)) % 8
        dataBits.append(0, padToByte)
        // Pad codewords 0xEC, 0x11 alternating
        var padIndex = 0
        while (dataBits.length < maxDataBits) {
            dataBits.append(if (padIndex % 2 == 0) 0xEC else 0x11, 8)
            padIndex++
        }

        val dataBytes = dataBits.toByteArray()
        val interleaved = interleaveWithEcc(dataBytes, spec)

        // Choose best mask (0..7)
        var bestMatrix: Array<BooleanArray>? = null
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            val mat = buildMatrix(version, size, interleaved, mask)
            val penalty = computePenalty(mat)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMatrix = mat
            }
        }
        return bestMatrix!!
    }

    private fun chooseVersionM(byteLen: Int): Int {
        for (v in 1..VERSION_SPECS_M.size) {
            val countBits = if (v <= 9) 8 else 16
            val capacityBytes = (VERSION_SPECS_M[v - 1].totalDataCodewords * 8 - 4 - countBits) / 8
            if (byteLen <= capacityBytes) return v
        }
        error("QR payload too long (${byteLen} bytes > max ${VERSION_SPECS_M.last().totalDataCodewords} bytes).")
    }

    private data class VersionSpec(
        val version: Int,
        val ecPerBlock: Int,
        val group1Blocks: Int,
        val group1Data: Int,
        val group2Blocks: Int = 0,
        val group2Data: Int = 0,
        val alignmentCenters: IntArray = intArrayOf(),
    ) {
        val totalDataCodewords: Int get() = group1Blocks * group1Data + group2Blocks * group2Data
    }

    // ISO/IEC 18004 Table 9 (ECC Level M) for Versions 1..10
    private val VERSION_SPECS_M = arrayOf(
        VersionSpec(1, 10, 1, 16, 0, 0, intArrayOf()),
        VersionSpec(2, 16, 1, 28, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 26, 1, 44, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 18, 2, 32, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 24, 2, 43, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 16, 4, 27, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 18, 4, 31, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 22, 2, 38, 2, 39, intArrayOf(6, 24, 42)),
        VersionSpec(9, 22, 3, 36, 2, 37, intArrayOf(6, 26, 46)),
        VersionSpec(10, 26, 4, 43, 1, 44, intArrayOf(6, 28, 50)),
    )

    private fun interleaveWithEcc(data: ByteArray, spec: VersionSpec): ByteArray {
        val dataBlocks = mutableListOf<ByteArray>()
        val eccBlocks = mutableListOf<ByteArray>()
        var offset = 0
        repeat(spec.group1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group1Data)
            offset += spec.group1Data
            dataBlocks.add(block)
            eccBlocks.add(rsEncode(block, spec.ecPerBlock))
        }
        repeat(spec.group2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group2Data)
            offset += spec.group2Data
            dataBlocks.add(block)
            eccBlocks.add(rsEncode(block, spec.ecPerBlock))
        }
        val maxData = dataBlocks.maxOf { it.size }
        val result = ArrayList<Byte>(data.size + eccBlocks.sumOf { it.size })
        for (i in 0 until maxData) {
            for (blk in dataBlocks) if (i < blk.size) result.add(blk[i])
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ecc in eccBlocks) result.add(ecc[i])
        }
        return result.toByteArray()
    }

    // GF(256) with primitive polynomial 0x11D
    private val GF_EXP = IntArray(512).also { exp ->
        var x = 1
        for (i in 0 until 255) {
            exp[i] = x
            exp[i + 255] = x
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
    }
    private val GF_LOG = IntArray(256).also { log ->
        for (i in 0 until 255) log[GF_EXP[i]] = i
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGenerator(ecCount: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsEncode(data: ByteArray, ecCount: Int): ByteArray {
        val gen = rsGenerator(ecCount)
        val remainder = IntArray(ecCount)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor remainder[0]
            System.arraycopy(remainder, 1, remainder, 0, ecCount - 1)
            remainder[ecCount - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecCount) {
                    remainder[j] = remainder[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return ByteArray(ecCount) { remainder[it].toByte() }
    }

    private fun buildMatrix(version: Int, size: Int, codewords: ByteArray, mask: Int): Array<BooleanArray> {
        val modules = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y][x] = dark
                reserved[y][x] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val xx = cx + dx
                    val yy = cy + dy
                    if (xx !in 0 until size || yy !in 0 until size) continue
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunc(xx, yy, dark)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            setFunc(i, 6, dark)
            setFunc(6, i, dark)
        }

        // Alignment patterns
        val centers = VERSION_SPECS_M[version - 1].alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                if ((cx == 6 && cy == 6) ||
                    (cx == 6 && cy == size - 7) ||
                    (cx == size - 7 && cy == 6)
                ) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(cx + dx, cy + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info strips
        for (i in 0..8) {
            if (!reserved[8][i]) setFunc(i, 8, false)
            if (!reserved[i][8]) setFunc(8, i, false)
        }
        for (i in 0..7) {
            if (!reserved[8][size - 1 - i]) setFunc(size - 1 - i, 8, false)
            if (!reserved[size - 1 - i][8]) setFunc(8, size - 1 - i, false)
        }
        // Dark module
        setFunc(8, 4 * version + 9, true)

        // Version info (version >= 7)
        if (version >= 7) {
            val rem = bchRemainder(version, 0x1F25, 12)
            val bits = (version shl 12) or rem
            for (i in 0 until 18) {
                val dark = ((bits shr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, dark)
                setFunc(b, a, dark)
            }
        }

        // Place data bits in zig-zag columns
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val upward = ((right + 1) and 2) == 0
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    if (!reserved[y][x]) {
                        var dark = if (bitIndex < totalBits) {
                            ((codewords[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        if (maskCondition(mask, x, y)) dark = !dark
                        modules[y][x] = dark
                        bitIndex++
                    }
                }
            }
            right -= 2
        }

        // Format info: ECC level M = 00 (bit 0 LSB at (8,0) & (size-1,8); bit 14 MSB at (0,8) & (8,size-1))
        val fmtData = (0b00 shl 3) or mask
        val fmtBits = ((fmtData shl 10) or bchRemainder(fmtData, 0x537, 10)) xor 0x5412
        for (i in 0..5) modules[i][8] = ((fmtBits shr i) and 1) != 0
        modules[7][8] = ((fmtBits shr 6) and 1) != 0
        modules[8][8] = ((fmtBits shr 7) and 1) != 0
        modules[8][7] = ((fmtBits shr 8) and 1) != 0
        for (i in 9..14) modules[8][14 - i] = ((fmtBits shr i) and 1) != 0

        for (i in 0..7) modules[8][size - 1 - i] = ((fmtBits shr i) and 1) != 0
        for (i in 8..14) modules[size - 15 + i][8] = ((fmtBits shr i) and 1) != 0

        return modules
    }

    private fun maskCondition(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (y / 2 + x / 3) % 2 == 0
        5 -> (x * y) % 2 + (x * y) % 3 == 0
        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
        7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
        else -> false
    }

    private fun bchRemainder(value: Int, generator: Int, shift: Int): Int {
        var data = value shl shift
        val genBitLen = 32 - Integer.numberOfLeadingZeros(generator)
        while ((32 - Integer.numberOfLeadingZeros(data)) >= genBitLen) {
            val diff = (32 - Integer.numberOfLeadingZeros(data)) - genBitLen
            data = data xor (generator shl diff)
        }
        return data
    }

    private fun computePenalty(m: Array<BooleanArray>): Int {
        val n = m.size
        var penalty = 0
        // Rule 1: runs of 5+ in rows/cols
        for (y in 0 until n) {
            var run = 1
            for (x in 1 until n) {
                if (m[y][x] == m[y][x - 1]) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty += 1
                } else run = 1
            }
        }
        for (x in 0 until n) {
            var run = 1
            for (y in 1 until n) {
                if (m[y][x] == m[y - 1][x]) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty += 1
                } else run = 1
            }
        }
        // Rule 2: 2x2 blocks
        for (y in 0 until n - 1) {
            for (x in 0 until n - 1) {
                val c = m[y][x]
                if (m[y][x + 1] == c && m[y + 1][x] == c && m[y + 1][x + 1] == c) {
                    penalty += 3
                }
            }
        }
        // Rule 4: dark ratio deviation
        var darkCount = 0
        for (row in m) for (cell in row) if (cell) darkCount++
        val pct = (darkCount * 100) / (n * n)
        penalty += (kotlin.math.abs(pct - 50) / 5) * 10
        return penalty
    }

    private class BitBuffer {
        private val bits = ArrayList<Boolean>(256)
        val length: Int get() = bits.size
        fun append(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }
        fun toByteArray(): ByteArray {
            val bytes = ByteArray((bits.size + 7) / 8)
            for (i in bits.indices) {
                if (bits[i]) bytes[i ushr 3] = (bytes[i ushr 3].toInt() or (1 shl (7 - (i and 7)))).toByte()
            }
            return bytes
        }
    }
}
