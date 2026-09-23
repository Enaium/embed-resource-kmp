package cn.enaium.resources

import java.util.Base64
import java.util.Random
import java.util.zip.Deflater
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/**
 * The JVM is the only target with a platform inflater and a platform Base64 codec, so this is the place where the
 * hand written implementations are checked against them.
 */
class JvmInteropTest {

    @Test
    fun portableDecoderAgreesWithTheJvmInflater() {
        val random = Random(20260914)
        val sizes = intArrayOf(0, 1, 2, 3, 4, 7, 8, 255, 256, 4096, 32767, 32768, 32769, 65535, 65536, 200_000)

        for (level in 0..9) {
            for (size in sizes) {
                for (plain in listOf(randomBytes(random, size), compressibleBytes(size))) {
                    val compressed = deflate(plain, level)
                    assertContentEquals(plain, inflateZlib(compressed, plain.size), "platform decoder, level $level, size $size")
                    assertContentEquals(plain, PureInflater.inflate(compressed, plain.size), "portable decoder, level $level, size $size")
                }
            }
        }
    }

    @Test
    fun portableDecoderRejectsCorruptedData() {
        val plain = compressibleBytes(4096)
        val compressed = deflate(plain, 6)

        // The corpus that zlib emits for this input is long enough to corrupt well inside the deflate data, past the
        // header whose FLEVEL bits are informational and may be ignored.
        for (position in listOf(compressed.size / 4, compressed.size / 2, compressed.size * 3 / 4)) {
            val corrupted = compressed.copyOf()
            corrupted[position] = (corrupted[position] + 1).toByte()

            val decoded = runCatching { PureInflater.inflate(corrupted, plain.size) }.getOrNull()
            if (decoded != null) {
                assertFalse(decoded.contentEquals(plain), "corruption at $position produced the original data")
            }
        }
    }

    @Test
    fun decoderRejectsNonZlibData() {
        assertFailsWith<IllegalStateException> { PureInflater.inflate(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8), 4) }
        assertFailsWith<IllegalStateException> { PureInflater.inflate(ByteArray(0), 1) }
    }

    @Test
    fun base64DecoderAgreesWithTheJdkCodec() {
        val random = Random(7)

        for (size in 0..200) {
            val bytes = randomBytes(random, size)
            val encoded = Base64.getEncoder().encodeToString(bytes)
            assertContentEquals(bytes, Base64Codec.decode(arrayOf(encoded)), "size $size")

            val half = (encoded.length / 2 / 4) * 4
            val chunks = arrayOf(encoded.substring(0, half), encoded.substring(half))
            assertContentEquals(bytes, Base64Codec.decode(chunks), "chunked size $size")
        }
    }

    @Test
    fun base64DecoderRejectsInvalidInput() {
        assertFailsWith<IllegalStateException> { Base64Codec.decode(arrayOf("YWJ")) }
        assertFailsWith<IllegalStateException> { Base64Codec.decode(arrayOf("YWJj*")) }
        assertFailsWith<IllegalStateException> { Base64Codec.decode(arrayOf("YW\u00e9j")) }
    }

    private fun deflate(data: ByteArray, level: Int): ByteArray {
        val deflater = Deflater(level)
        try {
            deflater.setInput(data)
            deflater.finish()
            val buffer = ByteArray(data.size + 1024)
            val size = deflater.deflate(buffer)
            check(deflater.finished()) { "test buffer too small" }
            return buffer.copyOf(size)
        } finally {
            deflater.end()
        }
    }

    private fun randomBytes(random: Random, size: Int): ByteArray = ByteArray(size) { random.nextInt(256).toByte() }

    private fun compressibleBytes(size: Int): ByteArray = ByteArray(size) { "compressible payload, repeated. ".get(it % 30).code.toByte() }
}
