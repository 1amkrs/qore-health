package com.qorehealth.core.domain.usecase

/**
 * Pure Kotlin barcode encoders (Code 39 & Code 128B + simple deterministic QR matrix v1-v4 byte mode with GF(256) RS).
 * Zero external binary dependencies.
 */
object BarcodeEncoder {

    /** Encodes printable ASCII text into Code 128B bar modules (true = black bar, false = space). */
    fun encodeCode128B(text: String): List<Boolean> {
        val safe = text.filter { it.code in 32..126 }.ifEmpty { "0" }
        val values = mutableListOf(104) // Start Code B
        var checksum = 104
        safe.forEachIndexed { idx, ch ->
            val v = ch.code - 32
            values.add(v)
            checksum += v * (idx + 1)
        }
        values.add(checksum % 103)
        values.add(106) // Stop

        val modules = mutableListOf<Boolean>()
        for (v in values) {
            val pat = CODE128_PATTERNS[v]
            var isBar = true
            for (c in pat) {
                val width = c - '0'
                repeat(width) { modules.add(isBar) }
                isBar = !isBar
            }
        }
        return modules
    }

    /** Encodes uppercase alphanumeric text into Code 39 bar modules. */
    fun encodeCode39(text: String): List<Boolean> {
        val allowed = CODE39_MAP.keys
        val cleaned = "*${text.uppercase().filter { it in allowed && it != '*' }.ifEmpty { "0" }}*"
        val modules = mutableListOf<Boolean>()
        cleaned.forEachIndexed { idx, ch ->
            val pat = CODE39_MAP[ch] ?: return@forEachIndexed
            pat.forEachIndexed { i, sym ->
                val isBar = (i % 2 == 0)
                val w = if (sym == 'w') 3 else 1
                repeat(w) { modules.add(isBar) }
            }
            if (idx < cleaned.lastIndex) modules.add(false) // inter-character narrow gap
        }
        return modules
    }

    /**
     * Generates a scannable QR code (Version 1..4, Byte mode, ECC Level L) matrix:
     * `result[y][x] == true` represents a dark module.
     */
    fun encodeQrMatrix(text: String): Array<BooleanArray>? {
        val dataBytes = text.encodeToByteArray()
        val spec = QR_VERSIONS_L.firstOrNull { dataBytes.size + 2 <= it.dataCodewords } ?: return null
        val size = spec.size
        val bits = StringBuilder()
        bits.append("0100") // Byte mode
        bits.append(dataBytes.size.toString(2).padStart(8, '0'))
        for (b in dataBytes) bits.append((b.toInt() and 0xFF).toString(2).padStart(8, '0'))
        val maxDataBits = spec.dataCodewords * 8
        val termLen = minOf(4, maxDataBits - bits.length)
        repeat(termLen) { bits.append('0') }
        while (bits.length % 8 != 0) bits.append('0')
        val dataCw = IntArray(spec.dataCodewords)
        var cwIdx = 0
        var bitPos = 0
        while (bitPos < bits.length && cwIdx < spec.dataCodewords) {
            dataCw[cwIdx++] = bits.substring(bitPos, bitPos + 8).toInt(2)
            bitPos += 8
        }
        val pad = intArrayOf(0xEC, 0x11)
        var p = 0
        while (cwIdx < spec.dataCodewords) {
            dataCw[cwIdx++] = pad[p % 2]
            p++
        }
        val eccCw = reedSolomon(dataCw, spec.eccCodewords)
        val allCw = dataCw + eccCw

        val matrix = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        fun placeFinder(r0: Int, c0: Int) {
            for (r in -1..7) for (c in -1..7) {
                val rr = r0 + r
                val cc = c0 + c
                if (rr !in 0 until size || cc !in 0 until size) continue
                val dark = r in 0..6 && c in 0..6 && (r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4))
                matrix[rr][cc] = dark
                reserved[rr][cc] = true
            }
        }
        placeFinder(0, 0)
        placeFinder(0, size - 7)
        placeFinder(size - 7, 0)

        spec.alignCenter?.let { ac ->
            for (r in -2..2) for (c in -2..2) {
                val dark = maxOf(kotlin.math.abs(r), kotlin.math.abs(c)) != 1
                matrix[ac + r][ac + c] = dark
                reserved[ac + r][ac + c] = true
            }
        }

        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!reserved[6][i]) { matrix[6][i] = dark; reserved[6][i] = true }
            if (!reserved[i][6]) { matrix[i][6] = dark; reserved[i][6] = true }
        }
        matrix[size - 8][8] = true; reserved[size - 8][8] = true

        // Reserve format info strips
        for (i in 0..8) {
            reserved[8][i] = true
            reserved[i][8] = true
        }
        for (i in size - 8 until size) reserved[8][i] = true
        for (i in size - 7 until size) reserved[i][8] = true

        // Zig-zag place codeword bits
        val allBits = buildString {
            for (cw in allCw) append(cw.toString(2).padStart(8, '0'))
        }
        var bi = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (reserved[row][c]) continue
                    val rawBit = bi < allBits.length && allBits[bi] == '1'
                    // Mask 0: (row + col) % 2 == 0
                    val masked = if ((row + c) % 2 == 0) !rawBit else rawBit
                    matrix[row][c] = masked
                    bi++
                }
            }
            upward = !upward
            col -= 2
        }

        // Write Format Info for Level L (01) + Mask 0 (000) -> BCH = 0x77C4
        val fmt = 0x77C4
        for (i in 0..14) {
            val bit = ((fmt shr i) and 1) == 1
            if (i < 6) matrix[i][8] = bit
            else if (i < 8) matrix[i + 1][8] = bit
            else matrix[size - 15 + i][8] = bit

            if (i < 8) matrix[8][size - 1 - i] = bit
            else if (i < 9) matrix[8][7] = bit
            else matrix[8][14 - i] = bit
        }
        return matrix
    }

    private data class QrSpec(val version: Int, val size: Int, val dataCodewords: Int, val eccCodewords: Int, val alignCenter: Int?)
    private val QR_VERSIONS_L = listOf(
        QrSpec(1, 21, 19, 7, null),
        QrSpec(2, 25, 34, 10, 18),
        QrSpec(3, 29, 55, 15, 22),
        QrSpec(4, 33, 80, 20, 26)
    )

    private val GF_EXP = IntArray(512).also { exp ->
        var x = 1
        for (i in 0 until 255) {
            exp[i] = x
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) exp[i] = exp[i - 255]
    }
    private val GF_LOG = IntArray(256).also { log ->
        for (i in 0 until 255) log[GF_EXP[i]] = i
    }

    private fun gfMul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else GF_EXP[GF_LOG[a] + GF_LOG[b]]

    private fun reedSolomon(data: IntArray, eccLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until eccLen) {
            val next = IntArray(gen.size + 1)
            val root = GF_EXP[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val rem = IntArray(eccLen)
        for (byte in data) {
            val factor = byte xor rem[0]
            System.arraycopy(rem, 1, rem, 0, eccLen - 1)
            rem[eccLen - 1] = 0
            for (j in 0 until eccLen) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return rem
    }

    private val CODE39_MAP = mapOf(
        '0' to "nnnwwnwnn", '1' to "wnnwnnnnw", '2' to "nnwwnnnnw", '3' to "wnwwnnnnn",
        '4' to "nnnwwnnnw", '5' to "wnnwwnnnn", '6' to "nnwwwnnnn", '7' to "nnnwnnwnw",
        '8' to "wnnwnnwnn", '9' to "nnwwnnwnn", 'A' to "wnnnnwnnw", 'B' to "nnwnnwnnw",
        'C' to "wnwnnwnnn", 'D' to "nnnnwwnnw", 'E' to "wnnnwwnnn", 'F' to "nnwnwwnnn",
        'G' to "nnnnnwwnw", 'H' to "wnnnnwwnn", 'I' to "nnwnnwwnn", 'J' to "nnnnwwwnn",
        'K' to "wnnnnnnww", 'L' to "nnwnnnnww", 'M' to "wnwnnnnwn", 'N' to "nnnnwnnww",
        'O' to "wnnnwnnwn", 'P' to "nnwnwnnwn", 'Q' to "nnnnnnwww", 'R' to "wnnnnnwwn",
        'S' to "nnwnnnwwn", 'T' to "nnnnwnwwn", 'U' to "wwnnnnnnw", 'V' to "nwwnnnnnw",
        'W' to "wwwnnnnnn", 'X' to "nwnnwnnnw", 'Y' to "wwnnwnnnn", 'Z' to "nwwnwnnnn",
        '-' to "nwnnnnwnw", '.' to "wwnnnnwnn", ' ' to "nwwnnnwnn", '$' to "nwnwnwnnn",
        '/' to "nwnwnnnwn", '+' to "nwnnnwnwn", '%' to "nnnwnwnwn", '*' to "nwnnwnwnn"
    )

    private val CODE128_PATTERNS = arrayOf(
        "212222","222122","222221","121223","121322","131222","122213","122312","132212","221213",
        "221312","231212","112232","122132","122231","113222","123122","123221","223211","221132",
        "221231","213212","223112","312131","311222","321122","321221","312212","322112","322211",
        "212123","212321","232121","111323","131123","131321","112313","132113","132311","211313",
        "231113","231311","112133","112331","132131","113123","113321","133121","313121","211331",
        "231131","213113","213311","213131","311123","311321","331121","312113","312311","332111",
        "314111","221411","431111","111224","111422","121124","121421","141122","141221","112214",
        "112412","122114","122411","142112","142211","241211","221114","413111","241112","134111",
        "111242","121142","121241","114212","124112","124211","411212","421112","421211","212141",
        "214121","412121","111143","111341","131141","114113","114311","411113","411311","113141",
        "114131","311141","411131","211412","211214","211232","2331112"
    )
}
