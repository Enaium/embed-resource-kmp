package cn.enaium.resources.compressor

import com.github.luben.zstd.Zstd
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ZstdCompressorTest {

    @Test
    fun roundTripsEveryPayload() {
        val compressor = ZstdCompressor()
        for (plain in payloads()) {
            assertContentEquals(plain, Zstd.decompress(compressor.compress(plain), plain.size))
        }
    }

    @Test
    fun roundTripsEveryLevel() {
        for (level in listOf(1, 3, 9, 19, 22)) {
            val compressor = ZstdCompressor(level)
            for (plain in payloads()) {
                assertContentEquals(plain, Zstd.decompress(compressor.compress(plain), plain.size), "level $level")
            }
        }
    }

    @Test
    fun shrinksCompressiblePayloads() {
        val plain = ("{\"repeated\":\"" + "value-".repeat(1000) + "\"}").encodeToByteArray()

        val compressed = ZstdCompressor(3).compress(plain)

        assertTrue(compressed.size < plain.size / 10, "${compressed.size} of ${plain.size} bytes")
    }

    @Test
    fun keepsIncompressiblePayloadsSmall() {
        val plain = ByteArray(4096) { (it * 31 % 251).toByte() }

        val compressed = ZstdCompressor(3).compress(plain)

        // A zstd frame header and block headers cost a few dozen bytes on top of the stored blocks.
        assertTrue(compressed.size <= plain.size + 64, "${compressed.size} of ${plain.size} bytes")
    }

    @Test
    fun rejectsLevelsOutsideTheZstdRange() {
        assertFailsWith<IllegalArgumentException> { ZstdCompressor(0) }
        assertFailsWith<IllegalArgumentException> { ZstdCompressor(23) }
    }

    @Test
    fun compressesEmptyInput() {
        assertContentEquals(ByteArray(0), Zstd.decompress(ZstdCompressor().compress(ByteArray(0)), 0))
    }

    @Test
    fun createsTheCompressorOfEachAlgorithm() {
        assertTrue(Compressors.of(CompressionAlgorithm.ZLIB) is ZlibCompressor)
        assertTrue(Compressors.of(CompressionAlgorithm.ZSTD) is ZstdCompressor)
        assertEquals(CompressionAlgorithm.ZLIB.defaultLevel, (Compressors.of(CompressionAlgorithm.ZLIB) as ZlibCompressor).level)
        assertEquals(CompressionAlgorithm.ZSTD.defaultLevel, (Compressors.of(CompressionAlgorithm.ZSTD) as ZstdCompressor).level)
        assertEquals(9, (Compressors.of(CompressionAlgorithm.ZSTD, 9) as ZstdCompressor).level)
    }

    @Test
    fun resolvesAlgorithmsById() {
        assertEquals(CompressionAlgorithm.ZLIB, CompressionAlgorithm.fromId("zlib"))
        assertEquals(CompressionAlgorithm.ZSTD, CompressionAlgorithm.fromId("zstd"))
        assertEquals(null, CompressionAlgorithm.fromId("gzip"))
    }

    private fun payloads(): List<ByteArray> = listOf(
        ByteArray(0),
        byteArrayOf(0),
        "small text".encodeToByteArray(),
        ("{\"repeated\":\"" + "value-".repeat(1000) + "\"}").encodeToByteArray(),
        ByteArray(4096) { (it * 31 % 251).toByte() },
        ByteArray(200_000) { (it % 7 + 40).toByte() },
    )
}
