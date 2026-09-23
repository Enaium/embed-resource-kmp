package cn.enaium.resources

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

/** Proves on every platform that the decoder handles real compressor output. */
class InflateTest {

    @Test
    fun decodesReferenceStreamsThroughThePortableDecoder() {
        for (payload in TEST_PAYLOADS) {
            val plain = payload.plain()
            assertContentEquals(
                expected = plain,
                actual = PureInflater.inflate(Base64Codec.decode(arrayOf(payload.compressed)), plain.size),
                message = payload.name,
            )
        }
    }

    @Test
    fun decodesReferenceStreamsThroughThePlatformDecoder() {
        for (payload in TEST_PAYLOADS) {
            val plain = payload.plain()
            assertContentEquals(
                expected = plain,
                actual = inflateZlib(Base64Codec.decode(arrayOf(payload.compressed)), plain.size),
                message = payload.name,
            )
        }
    }

    @Test
    fun rejectsTruncatedStreams() {
        val payload = TEST_PAYLOADS.first { it.name == "repetitive" }
        val truncated = Base64Codec.decode(arrayOf(payload.compressed))
        val stream = truncated.copyOf(truncated.size - 4)

        assertFailsWith<IllegalStateException> { PureInflater.inflate(stream, payload.plain().size) }
    }

    @Test
    fun rejectsCorruptedChecksums() {
        val payload = TEST_PAYLOADS.first { it.name == "repetitive" }
        val corrupted = Base64Codec.decode(arrayOf(payload.compressed))
        corrupted[corrupted.size - 1] = (corrupted[corrupted.size - 1] + 1).toByte()

        assertFailsWith<IllegalStateException> { PureInflater.inflate(corrupted, payload.plain().size) }
    }

    @Test
    fun rejectsMismatchedSizes() {
        val payload = TEST_PAYLOADS.first { it.name == "repetitive" }
        val stream = Base64Codec.decode(arrayOf(payload.compressed))

        assertFailsWith<IllegalStateException> { PureInflater.inflate(stream, payload.plain().size - 1) }
        assertFailsWith<IllegalStateException> { PureInflater.inflate(stream, payload.plain().size + 1) }
    }
}
