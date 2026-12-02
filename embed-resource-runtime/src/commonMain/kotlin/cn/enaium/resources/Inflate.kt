package cn.enaium.resources

/**
 * Decompresses a zlib (RFC 1950) stream of exactly [size] bytes.
 *
 * The JVM and Android use `java.util.zip.Inflater`; every other target uses [PureInflater], so the runtime needs no
 * platform library (Kotlin/Native, Kotlin/JS and Kotlin/Wasm have none to offer synchronously).
 */
internal expect fun inflateZlib(data: ByteArray, size: Int): ByteArray

/**
 * Pure Kotlin DEFLATE (RFC 1951) decoder for zlib streams.
 *
 * The implementation follows the structure of Mark Adler's `puff.c`: canonical Huffman codes are decoded bit by bit
 * instead of through a lookup table, which keeps the decoder small and obviously correct at the cost of speed. The
 * JVM, the only target with a native inflater, takes that path instead.
 */
internal object PureInflater {

    private const val MAX_BITS = 15
    private const val END_OF_BLOCK = 256
    private const val FIRST_LENGTH_SYMBOL = 257
    private const val LAST_LENGTH_SYMBOL = 285
    private const val LITERAL_SYMBOLS = 288
    private const val DISTANCE_SYMBOLS = 30
    private const val MAX_WINDOW = 32768
    private const val ADLER_MODULUS = 65521

    private val LENGTH_BASE = intArrayOf(
        3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258,
    )
    private val LENGTH_EXTRA_BITS = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0,
    )
    private val DISTANCE_BASE = intArrayOf(
        1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145,
        8193, 12289, 16385, 24577,
    )
    private val DISTANCE_EXTRA_BITS = intArrayOf(
        0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13,
    )
    private val CODE_LENGTH_ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)

    private val FIXED_LITERAL_LENGTHS = IntArray(LITERAL_SYMBOLS) { symbol ->
        when (symbol) {
            in 0..143 -> 8
            in 144..255 -> 9
            in 256..279 -> 7
            else -> 8
        }
    }
    private val FIXED_DISTANCE_LENGTHS = IntArray(DISTANCE_SYMBOLS) { 5 }

    private val fixedLiteralCodes = Huffman(LITERAL_SYMBOLS).also { it.load(FIXED_LITERAL_LENGTHS, 0, LITERAL_SYMBOLS) }
    private val fixedDistanceCodes = Huffman(DISTANCE_SYMBOLS).also { it.load(FIXED_DISTANCE_LENGTHS, 0, DISTANCE_SYMBOLS) }

    fun inflate(data: ByteArray, size: Int): ByteArray {
        if (size < 0) invalidEmbeddedResource("negative resource size $size")

        val reader = BitReader(data)
        val cmf = reader.readBits(8)
        val flg = reader.readBits(8)
        if (cmf and 0x0F != 8) invalidEmbeddedResource("unsupported zlib compression method ${cmf and 0x0F}")
        if (cmf ushr 4 > 7) invalidEmbeddedResource("invalid zlib window size")
        if ((cmf shl 8 or flg) % 31 != 0) invalidEmbeddedResource("invalid zlib header")
        if (flg and 0x20 != 0) invalidEmbeddedResource("zlib preset dictionaries are not supported")

        val output = Output(ByteArray(size))
        val literalCodes = Huffman(LITERAL_SYMBOLS)
        val distanceCodes = Huffman(DISTANCE_SYMBOLS)
        val codeLengthCodes = Huffman(CODE_LENGTH_ORDER.size)

        var last: Boolean
        do {
            last = reader.readBits(1) == 1
            when (reader.readBits(2)) {
                0 -> stored(reader, output)
                1 -> block(reader, output, fixedLiteralCodes, fixedDistanceCodes)
                2 -> {
                    dynamic(reader, literalCodes, distanceCodes, codeLengthCodes)
                    block(reader, output, literalCodes, distanceCodes)
                }
                else -> invalidEmbeddedResource("invalid deflate block type")
            }
        } while (!last)

        if (output.size != size) invalidEmbeddedResource("expected $size bytes but the stream holds ${output.size}")
        val checksum = reader.readAdler32()
        if (checksum != output.adler32()) invalidEmbeddedResource("zlib checksum mismatch")
        return output.bytes
    }

    /** Copies a block that was stored uncompressed. */
    private fun stored(reader: BitReader, output: Output) {
        reader.alignToByte()
        val length = reader.readBits(8) or (reader.readBits(8) shl 8)
        val complement = reader.readBits(8) or (reader.readBits(8) shl 8)
        if (length != complement.inv() and 0xFFFF) invalidEmbeddedResource("stored block length mismatch")
        repeat(length) {
            output.write(reader.readBits(8))
        }
    }

    /** Reads the Huffman tables of a dynamically coded block. */
    private fun dynamic(reader: BitReader, literalCodes: Huffman, distanceCodes: Huffman, codeLengthCodes: Huffman) {
        val literalCount = reader.readBits(5) + 257
        val distanceCount = reader.readBits(5) + 1
        val codeLengthCount = reader.readBits(4) + 4
        if (literalCount > LITERAL_SYMBOLS) invalidEmbeddedResource("$literalCount literal/length codes")
        if (distanceCount > DISTANCE_SYMBOLS) invalidEmbeddedResource("$distanceCount distance codes")

        val codeLengths = IntArray(LITERAL_SYMBOLS + DISTANCE_SYMBOLS)
        for (index in 0 until codeLengthCount) {
            codeLengths[CODE_LENGTH_ORDER[index]] = reader.readBits(3)
        }
        // RFC 1951 requires the code length alphabet itself to be complete.
        if (codeLengthCodes.load(codeLengths, 0, CODE_LENGTH_ORDER.size) != 0) {
            invalidEmbeddedResource("incomplete code length alphabet")
        }

        var index = 0
        val total = literalCount + distanceCount
        while (index < total) {
            when (val symbol = codeLengthCodes.decode(reader)) {
                in 0..15 -> codeLengths[index++] = symbol
                16 -> {
                    if (index == 0) invalidEmbeddedResource("code length repeat without a previous length")
                    val previous = codeLengths[index - 1]
                    repeat(3 + reader.readBits(2)) { codeLengths[boundedIndex(index++, total)] = previous }
                }
                17 -> repeat(3 + reader.readBits(3)) { codeLengths[boundedIndex(index++, total)] = 0 }
                18 -> repeat(11 + reader.readBits(7)) { codeLengths[boundedIndex(index++, total)] = 0 }
                else -> invalidEmbeddedResource("invalid code length symbol $symbol")
            }
        }
        if (codeLengths[END_OF_BLOCK] == 0) invalidEmbeddedResource("missing end-of-block code")

        requireUsable(literalCodes, codeLengths, 0, literalCount, "literal/length")
        requireUsable(distanceCodes, codeLengths, literalCount, distanceCount, "distance")
    }

    private fun boundedIndex(index: Int, total: Int): Int {
        if (index >= total) invalidEmbeddedResource("more code lengths than declared")
        return index
    }

    /**
     * RFC 1951 allows a code that is incomplete only when it degenerates to a single one-bit code, which is what
     * `puff.c` checks and what decoders in the wild accept.
     */
    private fun requireUsable(codes: Huffman, codeLengths: IntArray, offset: Int, size: Int, kind: String) {
        val status = codes.load(codeLengths, offset, size)
        if (status != 0 && size != codes.count[0] + codes.count[1]) {
            invalidEmbeddedResource("invalid $kind code lengths")
        }
    }

    private fun block(reader: BitReader, output: Output, literalCodes: Huffman, distanceCodes: Huffman) {
        while (true) {
            val symbol = literalCodes.decode(reader)
            if (symbol < END_OF_BLOCK) {
                output.write(symbol)
                continue
            }
            if (symbol == END_OF_BLOCK) return
            if (symbol > LAST_LENGTH_SYMBOL) invalidEmbeddedResource("invalid length symbol $symbol")

            val lengthIndex = symbol - FIRST_LENGTH_SYMBOL
            val length = LENGTH_BASE[lengthIndex] + reader.readBits(LENGTH_EXTRA_BITS[lengthIndex])

            val distanceSymbol = distanceCodes.decode(reader)
            if (distanceSymbol >= DISTANCE_SYMBOLS) invalidEmbeddedResource("invalid distance symbol $distanceSymbol")
            val distance = DISTANCE_BASE[distanceSymbol] + reader.readBits(DISTANCE_EXTRA_BITS[distanceSymbol])
            if (distance > MAX_WINDOW) invalidEmbeddedResource("distance $distance exceeds the deflate window")
            if (distance > output.size) invalidEmbeddedResource("distance $distance reaches before the first byte")

            output.copy(distance, length)
        }
    }

    /**
     * Canonical Huffman code as described in RFC 1951, decoded by walking the code lengths in order.
     */
    private class Huffman(symbols: Int) {

        /** Number of codes of every length, `count[0]` counts unused lengths. */
        val count = IntArray(MAX_BITS + 1)

        private val symbolTable = IntArray(symbols)
        private val offsets = IntArray(MAX_BITS + 1)

        /**
         * Loads the code described by `lengths[offset until offset + size]`.
         *
         * Returns `0` for a complete code, a negative value for an over-subscribed code and a positive value for an
         * incomplete one.
         */
        fun load(lengths: IntArray, offset: Int, size: Int): Int {
            count.fill(0)
            for (index in 0 until size) {
                count[lengths[offset + index]]++
            }
            if (count[0] == size) return 0

            var left = 1
            for (bits in 1..MAX_BITS) {
                left = (left shl 1) - count[bits]
                if (left < 0) return left
            }

            // The insertion below advances these offsets, so they are rebuilt from zero for every table: a stream has
            // many dynamic blocks, each with its own code lengths.
            offsets.fill(0)
            for (bits in 1 until MAX_BITS) {
                offsets[bits + 1] = offsets[bits] + count[bits]
            }
            for (index in 0 until size) {
                val bits = lengths[offset + index]
                if (bits != 0) symbolTable[offsets[bits]++] = index
            }
            return left
        }

        fun decode(reader: BitReader): Int {
            var code = 0
            var first = 0
            var index = 0
            for (bits in 1..MAX_BITS) {
                code = code or reader.readBit()
                val ofLength = count[bits]
                if (code - first < ofLength) return symbolTable[index + (code - first)]
                index += ofLength
                first = (first + ofLength) shl 1
                code = code shl 1
            }
            invalidEmbeddedResource("invalid Huffman code")
        }
    }

    /** Bit stream as defined by RFC 1951: bytes are consumed least significant bit first. */
    private class BitReader(private val data: ByteArray) {

        private var index = 0
        private var bits = 0
        private var bitCount = 0

        fun readBit(): Int {
            if (bitCount == 0) {
                bits = nextByte()
                bitCount = 8
            }
            val value = bits and 1
            bits = bits ushr 1
            bitCount--
            return value
        }

        fun readBits(count: Int): Int {
            while (bitCount < count) {
                bits = bits or (nextByte() shl bitCount)
                bitCount += 8
            }
            val value = bits and ((1 shl count) - 1)
            bits = bits ushr count
            bitCount -= count
            return value
        }

        /** Discards the bits that are left in the current byte, as stored blocks and the checksum require. */
        fun alignToByte() {
            bits = 0
            bitCount = 0
        }

        /** Reads the Adler-32 trailer that follows the last block. */
        fun readAdler32(): Int {
            alignToByte()
            return (readBits(8) shl 24) or (readBits(8) shl 16) or (readBits(8) shl 8) or readBits(8)
        }

        private fun nextByte(): Int {
            if (index >= data.size) invalidEmbeddedResource("unexpected end of zlib stream")
            return data[index++].toInt() and 0xFF
        }
    }

    /** Destination of the decoded bytes, which verifies the size and the Adler-32 checksum on the fly. */
    private class Output(val bytes: ByteArray) {

        var size: Int = 0
            private set

        private var checksumA = 1
        private var checksumB = 0

        fun write(value: Int) {
            if (size == bytes.size) invalidEmbeddedResource("stream is longer than the expected ${bytes.size} bytes")
            bytes[size++] = value.toByte()
            checksumA += value and 0xFF
            if (checksumA >= ADLER_MODULUS) checksumA -= ADLER_MODULUS
            checksumB += checksumA
            if (checksumB >= ADLER_MODULUS) checksumB -= ADLER_MODULUS
        }

        fun copy(distance: Int, length: Int) {
            var from = size - distance
            repeat(length) {
                write(bytes[from++].toInt())
            }
        }

        fun adler32(): Int = (checksumB shl 16) or checksumA
    }
}
