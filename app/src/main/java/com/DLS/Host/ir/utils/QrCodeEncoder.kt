package com.DLS.Host.ir.utils

/**
 * Pure-Kotlin ISO/IEC 18004 Byte-mode QR Code encoder (Versions 1..6, ECC Level L).
 * Zero external dependencies. Returns a square BooleanArray matrix of modules.
 */
object QrCodeEncoder {

    data class QrMatrix(val size: Int, val modules: BooleanArray) {
        fun get(x: Int, y: Int): Boolean = modules[y * size + x]
    }

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val blocks: Int,
        val alignCenters: IntArray
    )

    private val versions = listOf(
        VersionSpec(1, 21, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, 2, intArrayOf(6, 34))
    )

    // GF(256) log/exp tables for primitive polynomial 0x11D
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeEc(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            if (factor != 0) {
                for (i in 0 until ecLen) {
                    rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
                }
            }
        }
        return rem
    }

    fun encode(text: String): QrMatrix {
        val payload = text.toByteArray(Charsets.UTF_8)
        val spec = versions.firstOrNull { payload.size <= it.dataCodewords - 2 } ?: versions.last()
        val maxBytes = spec.dataCodewords - 2
        val dataBytes = if (payload.size > maxBytes) payload.copyOf(maxBytes) else payload

        // Build bit buffer: mode(0100) + length(8 bits) + payload + terminator + pad
        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add(((value ushr i) and 1) == 1)
            }
        }
        pushBits(0b0100, 4)
        pushBits(dataBytes.size, 8)
        for (b in dataBytes) pushBits(b.toInt() and 0xFF, 8)

        val capacityBits = spec.dataCodewords * 8
        val termLen = minOf(4, capacityBits - bits.size)
        repeat(termLen) { bits.add(false) }
        while (bits.size % 8 != 0) bits.add(false)

        val codewords = IntArray(spec.dataCodewords)
        var cwIdx = 0
        for (i in 0 until bits.size step 8) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or (if (bits[i + j]) 1 else 0)
            }
            codewords[cwIdx++] = v
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (cwIdx < spec.dataCodewords) {
            codewords[cwIdx++] = padBytes[padIdx % 2]
            padIdx++
        }

        // Split into RS blocks & interleave
        val blockDataLen = spec.dataCodewords / spec.blocks
        val dataBlocks = Array(spec.blocks) { b ->
            codewords.copyOfRange(b * blockDataLen, (b + 1) * blockDataLen)
        }
        val ecBlocks = Array(spec.blocks) { b ->
            rsComputeEc(dataBlocks[b], spec.ecPerBlock)
        }
        val finalStream = ArrayList<Int>(spec.dataCodewords + spec.ecPerBlock * spec.blocks)
        for (i in 0 until blockDataLen) {
            for (b in 0 until spec.blocks) finalStream.add(dataBlocks[b][i])
        }
        for (i in 0 until spec.ecPerBlock) {
            for (b in 0 until spec.blocks) finalStream.add(ecBlocks[b][i])
        }

        val size = spec.size
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                val idx = y * size + x
                modules[idx] = dark
                isFunction[idx] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until size || y !in 0 until size) continue
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunc(x, y, dark)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            setFunc(i, 6, dark)
            setFunc(6, i, dark)
        }

        // Alignment patterns
        if (spec.alignCenters.isNotEmpty()) {
            for (cy in spec.alignCenters) {
                for (cx in spec.alignCenters) {
                    val overlapsFinder =
                        (cx == 6 && cy == 6) ||
                        (cx == 6 && cy == size - 7) ||
                        (cx == size - 7 && cy == 6)
                    if (overlapsFinder) continue
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                            setFunc(cx + dx, cy + dy, dist != 1)
                        }
                    }
                }
            }
        }

        // Dark module
        setFunc(8, size - 8, true)

        // Reserve format info bits (written after data placement)
        for (i in 0..8) {
            if (!isFunction[8 * size + i]) setFunc(i, 8, false)
            if (!isFunction[i * size + 8]) setFunc(8, i, false)
        }
        for (i in 0..7) {
            setFunc(size - 1 - i, 8, false)
            if (i < 7) setFunc(8, size - 1 - i, false)
        }

        // Place data bits in zigzag columns
        var bitIndex = 0
        val totalBits = finalStream.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val upward = ((right + 1) and 2) == 0
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        val dark = if (bitIndex < totalBits) {
                            val byteVal = finalStream[bitIndex ushr 3]
                            ((byteVal ushr (7 - (bitIndex and 7))) and 1) == 1
                        } else false
                        bitIndex++
                        // Apply mask 0: (x + y) % 2 == 0
                        modules[idx] = if ((x + y) % 2 == 0) !dark else dark
                    }
                }
            }
            right -= 2
        }

        // Write format information (ECC Level L = 01, Mask = 000)
        val formatData = (0b01 shl 3) or 0b000
        var rem = formatData shl 10
        val gen = 0b10100110111
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (gen shl (i - 10))
            }
        }
        val formatBits = ((formatData shl 10) or rem) xor 0b101010000010010
        fun fmtBit(i: Int): Boolean = ((formatBits ushr i) and 1) == 1

        // Copy 1: around top-left finder
        for (i in 0..5) setFunc(8, i, fmtBit(i))
        setFunc(8, 7, fmtBit(6))
        setFunc(8, 8, fmtBit(7))
        setFunc(7, 8, fmtBit(8))
        for (i in 9..14) setFunc(14 - i, 8, fmtBit(i))

        // Copy 2: bottom-left & top-right
        for (i in 0..7) setFunc(size - 1 - i, 8, fmtBit(i))
        for (i in 8..14) setFunc(8, size - 15 + i, fmtBit(i))
        setFunc(8, size - 8, true) // Dark module

        return QrMatrix(size, modules)
    }
}
