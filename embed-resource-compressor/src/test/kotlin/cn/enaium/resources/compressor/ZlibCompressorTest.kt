package cn.enaium.resources.compressor

import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ZlibCompressorTest {

    @Test
    fun roundTripsEveryPayload() {
        val compressor = ZlibCompressor()
        for (plain in payloads()) {
            assertContentEquals(plain, inflate(compressor.compress(plain)))
        }
    }

    @Test
    fun roundTripsEveryLevel() {
        for (level in 0..9) {
            val compressor = ZlibCompressor(level)
            for (plain in payloads()) {
                assertContentEquals(plain, inflate(compressor.compress(plain)), "level $level")
            }
        }
    }

    @Test
    fun shrinksCompressiblePayloads() {
        val plain = ("{\"repeated\":\"" + "value-".repeat(1000) + "\"}").encodeToByteArray()

        val compressed = ZlibCompressor(9).compress(plain)

        assertTrue(compressed.size < plain.size / 10, "${compressed.size} of ${plain.size} bytes")
    }

    @Test
    fun keepsIncompressiblePayloadsSmall() {
        val plain = ByteArray(4096) { (it * 31 % 251).toByte() }

        val compressed = ZlibCompressor(9).compress(plain)

        // Stored blocks add the zlib wrapper and the Adler-32 trailer, nothing more.
        assertTrue(compressed.size <= plain.size + 16, "${compressed.size} of ${plain.size} bytes")
    }

    @Test
    fun producesTheSameBytesForTheSameInput() {
        val plain = ("deterministic".repeat(100)).encodeToByteArray()

        assertContentEquals(ZlibCompressor().compress(plain), ZlibCompressor().compress(plain))
    }

    @Test
    fun rejectsLevelsOutsideTheZlibRange() {
        assertFailsWith<IllegalArgumentException> { ZlibCompressor(-1) }
        assertFailsWith<IllegalArgumentException> { ZlibCompressor(10) }
    }

    @Test
    fun compressesEmptyInput() {
        assertContentEquals(ByteArray(0), inflate(ZlibCompressor().compress(ByteArray(0))))
    }

    private fun payloads(): List<ByteArray> = listOf(
        ByteArray(0),
        byteArrayOf(0),
        "small text".encodeToByteArray(),
        "{\"repeated\":\"".encodeToByteArray() + "value-".repeat(1000).encodeToByteArray(),
        ByteArray(4096) { (it * 31 % 251).toByte() },
        ByteArray(200_000) { (it % 7 + 40).toByte() },
    )

    private fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(data)
            val buffer = ByteArray(1 shl 20)
            var size = 0
            while (!inflater.finished()) {
                val written = inflater.inflate(buffer, size, buffer.size - size)
                check(written > 0 || inflater.needsInput()) { "output buffer too small" }
                size += written
            }
            assertEquals(0, inflater.remaining, "trailing bytes")
            return buffer.copyOf(size)
        } catch (exception: DataFormatException) {
            throw AssertionError("compressed payload is not a zlib stream", exception)
        } finally {
            inflater.end()
        }
    }
}
