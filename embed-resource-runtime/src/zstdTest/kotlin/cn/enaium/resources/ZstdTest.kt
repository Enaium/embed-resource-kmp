package cn.enaium.resources

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

/** Round trips against frames produced by the reference `zstd` CLI. */
class ZstdTest {

    @Test
    fun decodesReferenceFrames() {
        for (payload in ZSTD_PAYLOADS) {
            val plain = payload.plain()
            assertContentEquals(plain, inflateZstd(Base64Codec.decode(arrayOf(payload.compressed)), plain.size), payload.name)
        }
    }

    @Test
    fun readsZstdResourcesThroughTheFacadeType() {
        for (payload in ZSTD_PAYLOADS) {
            val plain = payload.plain()
            val resource = EmbeddedResource(Compression.ZSTD, plain.size, cacheDecoded = true, payload.compressed)

            assertContentEquals(plain, resource.read(), payload.name)
            assertContentEquals(plain, resource.read(), payload.name)
        }
    }

    @Test
    fun rejectsTruncatedFrames() {
        val payload = ZSTD_PAYLOADS.first { it.name == "repetitive" }
        val frame = Base64Codec.decode(arrayOf(payload.compressed))

        assertFailsWith<IllegalStateException> { inflateZstd(frame.copyOf(frame.size - 4), payload.plain().size) }
    }

    @Test
    fun rejectsTrailingBytes() {
        val payload = ZSTD_PAYLOADS.first { it.name == "small" }
        val frame = Base64Codec.decode(arrayOf(payload.compressed))

        assertFailsWith<IllegalStateException> { inflateZstd(frame + byteArrayOf(1, 2, 3), payload.plain().size) }
    }

    @Test
    fun rejectsMismatchedSizes() {
        val payload = ZSTD_PAYLOADS.first { it.name == "small" }
        val frame = Base64Codec.decode(arrayOf(payload.compressed))

        assertFailsWith<IllegalStateException> { inflateZstd(frame, payload.plain().size - 1) }
    }
}
