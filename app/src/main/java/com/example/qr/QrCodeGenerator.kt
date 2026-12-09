package com.example.qr

/**
 * Pure Kotlin, zero-dependency ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level M, Versions 1..10).
 * Generates scannable standard QR codes 100% offline with zero external library footprint.
 */
data class QrMatrix(
    val size: Int,
    val modules: BooleanArray
) {
    fun get(x: Int, y: Int): Boolean = modules[y * size + x]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrMatrix) return false
        return size == other.size && modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int = 31 * size + modules.contentHashCode()
}

object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalDataCodewords: Int,
        val eccPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray
    )

    // ISO/IEC 18004 Error Correction Level M parameters for Versions 1..10
    private val versionSpecs = listOf(
        VersionSpec(1, 16, 10, 1, intArrayOf()),
        VersionSpec(2, 28, 16, 1, intArrayOf(6, 18)),
        VersionSpec(3, 44, 26, 1, intArrayOf(6, 22)),
        VersionSpec(4, 64, 18, 2, intArrayOf(6, 26)),
        VersionSpec(5, 86, 24, 2, intArrayOf(6, 30)),
        VersionSpec(6, 108, 16, 4, intArrayOf(6, 34)),
        VersionSpec(7, 124, 18, 4, intArrayOf(6, 22, 38)),
        VersionSpec(8, 154, 22, 4, intArrayOf(6, 24, 42)),
        VersionSpec(9, 182, 22, 5, intArrayOf(6, 26, 46)),
        VersionSpec(10, 216, 26, 5, intArrayOf(6, 28, 50))
    )

    // Precomputed 15-bit BCH format info strings for ECC Level M (00) and Mask 0..7
    private val formatBitsLevelM = intArrayOf(
        0x5412, 0x5125, 0x5E7C, 0x5B4B, 0x45F9, 0x40CE, 0x4F97, 0x4AA0
    )

    // Precomputed 18-bit version info strings for Versions 7..10
    private val versionInfoBits = mapOf(
        7 to 0x07C94,
        8 to 0x085BC,
        9 to 0x09A99,
        10 to 0x0A4D3
    )

    fun encode(text: String): QrMatrix {
        val dataBytes = text.toByteArray(Charsets.UTF_8)
        val spec = versionSpecs.firstOrNull { spec ->
            val countBits = if (spec.version <= 9) 8 else 16
            val neededBits = 4 + countBits + dataBytes.size * 8
            neededBits <= spec.totalDataCodewords * 8
        } ?: error("QR مەزمۇنى بەك ئۇزۇن (${dataBytes.size} بايت)")

        val dataCodewords = buildDataCodewords(dataBytes, spec)
        val allCodewords = addErrorCorrectionAndInterleave(dataCodewords, spec)
        return buildMatrix(allCodewords, spec)
    }

    private fun buildDataCodewords(data: ByteArray, spec: VersionSpec): ByteArray {
        val bits = ArrayList<Boolean>(spec.totalDataCodewords * 8)
        fun appendBits(value: Int, length: Int) {
            for (i in length - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }
        // Mode indicator: Byte mode = 0100
        appendBits(0b0100, 4)
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(data.size, countBits)
        for (b in data) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val capacityBits = spec.totalDataCodewords * 8
        val terminator = minOf(4, capacityBits - bits.size)
        appendBits(0, terminator)
        while (bits.size % 8 != 0) bits.add(false)
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < capacityBits) {
            appendBits(padBytes[padIdx % 2], 8)
            padIdx++
        }
        val out = ByteArray(spec.totalDataCodewords)
        for (i in out.indices) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or (if (bits[i * 8 + b]) 1 else 0)
            }
            out[i] = v.toByte()
        }
        return out
    }

    private fun addErrorCorrectionAndInterleave(data: ByteArray, spec: VersionSpec): ByteArray {
        val numBlocks = spec.numBlocks
        val shortBlockLen = spec.totalDataCodewords / numBlocks
        val numLongBlocks = spec.totalDataCodewords % numBlocks
        val numShortBlocks = numBlocks - numLongBlocks

        val dataBlocks = ArrayList<ByteArray>(numBlocks)
        val eccBlocks = ArrayList<ByteArray>(numBlocks)
        val divisor = rsComputeDivisor(spec.eccPerBlock)

        var offset = 0
        for (i in 0 until numBlocks) {
            val len = shortBlockLen + if (i >= numShortBlocks) 1 else 0
            val block = data.copyOfRange(offset, offset + len)
            offset += len
            dataBlocks.add(block)
            eccBlocks.add(rsComputeRemainder(block, divisor))
        }

        val maxDataLen = shortBlockLen + if (numLongBlocks > 0) 1 else 0
        val result = ArrayList<Byte>(spec.totalDataCodewords + numBlocks * spec.eccPerBlock)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) result.add(block[i])
            }
        }
        for (i in 0 until spec.eccPerBlock) {
            for (ecc in eccBlocks) {
                result.add(ecc[i])
            }
        }
        return result.toByteArray()
    }

    private fun rsComputeDivisor(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < degree) {
                    result[j] = ((result[j].toInt() and 0xFF) xor (result[j + 1].toInt() and 0xFF)).toByte()
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun rsComputeRemainder(data: ByteArray, divisor: ByteArray): ByteArray {
        val result = ByteArray(divisor.size)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor (result[0].toInt() and 0xFF)
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in divisor.indices) {
                result[i] = ((result[i].toInt() and 0xFF) xor gfMultiply(divisor[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun buildMatrix(codewords: ByteArray, spec: VersionSpec): QrMatrix {
        val size = spec.version * 4 + 17
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        fun setFn(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y * size + x] = dark
                isFunction[y * size + x] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFn(cx + dx, cy + dy, dark)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 0 until size) {
            if (!isFunction[6 * size + i]) setFn(i, 6, i % 2 == 0)
            if (!isFunction[i * size + 6]) setFn(6, i, i % 2 == 0)
        }

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                val isCorner = (cx == 6 && cy == 6) ||
                    (cx == 6 && cy == centers.last()) ||
                    (cx == centers.last() && cy == 6)
                if (!isCorner) {
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                            setFn(cx + dx, cy + dy, dist != 1)
                        }
                    }
                }
            }
        }

        // Reserve format info areas & dark module
        for (i in 0..8) {
            if (i != 6) {
                setFn(8, i, false)
                setFn(i, 8, false)
            }
        }
        for (i in 0 until 8) {
            setFn(size - 1 - i, 8, false)
            if (i < 7) setFn(8, size - 1 - i, false)
        }
        setFn(8, size - 8, true) // Dark module

        // Version info (versions >= 7)
        versionInfoBits[spec.version]?.let { vBits ->
            for (i in 0 until 18) {
                val dark = ((vBits ushr i) and 1) != 0
                val a = size - 11 + i % 3
                val b = i / 3
                setFn(a, b, dark)
                setFn(b, a, dark)
            }
        }

        // Place data bits in zigzag columns
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right--
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (colOffset in 0..1) {
                    val x = right - colOffset
                    if (!isFunction[y * size + x]) {
                        val dark = if (bitIndex < totalBits) {
                            val byteVal = codewords[bitIndex / 8].toInt() and 0xFF
                            ((byteVal ushr (7 - (bitIndex % 8))) and 1) != 0
                        } else {
                            false
                        }
                        modules[y * size + x] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // Choose best mask (0..7) minimizing penalty
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = modules.copyOf()
        for (mask in 0..7) {
            val candidate = modules.copyOf()
            applyMask(candidate, isFunction, size, mask)
            drawFormatBits(candidate, size, formatBitsLevelM[mask])
            val penalty = computePenalty(candidate, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }
        return QrMatrix(size = size, modules = bestModules)
    }

    private fun applyMask(modules: BooleanArray, isFunction: BooleanArray, size: Int, mask: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (!isFunction[y * size + x]) {
                    val invert = when (mask) {
                        0 -> (x + y) % 2 == 0
                        1 -> y % 2 == 0
                        2 -> x % 3 == 0
                        3 -> (x + y) % 3 == 0
                        4 -> (y / 2 + x / 3) % 2 == 0
                        5 -> ((x * y) % 2) + ((x * y) % 3) == 0
                        6 -> (((x * y) % 2) + ((x * y) % 3)) % 2 == 0
                        else -> (((x + y) % 2) + ((x * y) % 3)) % 2 == 0
                    }
                    if (invert) modules[y * size + x] = !modules[y * size + x]
                }
            }
        }
    }

    private fun drawFormatBits(modules: BooleanArray, size: Int, bits: Int) {
        for (i in 0..5) modules[i * size + 8] = ((bits ushr i) and 1) != 0
        modules[7 * size + 8] = ((bits ushr 6) and 1) != 0
        modules[8 * size + 8] = ((bits ushr 7) and 1) != 0
        modules[8 * size + 7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) modules[8 * size + (14 - i)] = ((bits ushr i) and 1) != 0

        for (i in 0..7) modules[8 * size + (size - 1 - i)] = ((bits ushr i) and 1) != 0
        for (i in 8..14) modules[(size - 15 + i) * size + 8] = ((bits ushr i) and 1) != 0
    }

    private fun computePenalty(modules: BooleanArray, size: Int): Int {
        var penalty = 0
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        return penalty
    }
}
