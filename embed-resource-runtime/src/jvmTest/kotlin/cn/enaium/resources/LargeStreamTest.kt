package cn.enaium.resources

import java.util.Random
import java.util.zip.Deflater
import kotlin.test.Test
import kotlin.test.assertContentEquals

/**
 * Streams of several megabytes contain many deflate blocks, so they exercise the code that reuses decoder state
 * between blocks - something small test vectors never reach.
 */
class LargeStreamTest {

    @Test
    fun inflatesCompressibleStreamsOfSeveralMegabytes() {
        // Text with unique lines compresses into many dynamic Huffman blocks.
        val plain = buildString {
            for (line in 0 until 220_000) {
                append(line.toString().padStart(7, '0')).append(" the quick brown fox jumps over the lazy dog ")
                    .append(line % 97).append('\n')
            }
        }.encodeToByteArray()

        assertInflates(plain, level = 6)
    }

    @Test
    fun inflatesIncompressibleStreamsOfSeveralMegabytes() {
        // Random data is stored uncompressed, in 65 KiB stored blocks.
        val plain = ByteArray(4 * 1024 * 1024).also { Random(7).nextBytes(it) }

        assertInflates(plain, level = 6)
    }

    @Test
    fun inflatesMixedStreamsOfSeveralMegabytes() {
        // Half random, half repeated: dynamic blocks followed by stored blocks, like a WebAssembly payload.
        val block = ByteArray(512 * 1024).also { Random(11).nextBytes(it) }
        val plain = ByteArray(4 * 1024 * 1024)
        var offset = 0
        while (offset < plain.size) {
            block.copyInto(plain, offset, 0, minOf(block.size, plain.size - offset))
            offset += block.size
        }

        assertInflates(plain, level = 6)
    }

    private fun assertInflates(plain: ByteArray, level: Int) {
        val compressed = deflate(plain, level)
        assertContentEquals(plain, inflateZlib(compressed, plain.size), "platform decoder, ${plain.size} bytes")
        assertContentEquals(plain, PureInflater.inflate(compressed, plain.size), "portable decoder, ${plain.size} bytes")
    }

    private fun deflate(data: ByteArray, level: Int): ByteArray {
        val deflater = Deflater(level)
        try {
            deflater.setInput(data)
            deflater.finish()
            var buffer = ByteArray(data.size / 2 + 1024)
            var size = 0
            while (!deflater.finished()) {
                if (size == buffer.size) buffer = buffer.copyOf(buffer.size * 2)
                val written = deflater.deflate(buffer, size, buffer.size - size)
                check(written > 0) { "deflater made no progress" }
                size += written
            }
            return buffer.copyOf(size)
        } finally {
            deflater.end()
        }
    }
}
