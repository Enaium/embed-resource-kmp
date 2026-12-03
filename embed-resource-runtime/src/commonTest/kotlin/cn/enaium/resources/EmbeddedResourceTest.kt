package cn.enaium.resources

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmbeddedResourceTest {

    @Test
    fun readsStoredResources() {
        val resource = EmbeddedResource(Compression.NONE, 3, cacheDecoded = false, "YWJj")

        assertContentEquals(byteArrayOf(0x61, 0x62, 0x63), resource.read())
    }

    @Test
    fun readsZlibResources() {
        val payload = TEST_PAYLOADS.first { it.name == "repetitive" }
        val resource = EmbeddedResource(Compression.ZLIB, payload.plain().size, cacheDecoded = false, payload.compressed)

        assertContentEquals(payload.plain(), resource.read())
    }

    @Test
    fun readsResourcesSplitIntoChunks() {
        val payload = TEST_PAYLOADS.first { it.name == "duplicated" }
        val encoded = payload.compressed
        val half = (encoded.length / 2 / 4) * 4
        val resource = EmbeddedResource(
            Compression.ZLIB,
            payload.plain().size,
            cacheDecoded = false,
            encoded.substring(0, half),
            encoded.substring(half),
        )

        assertContentEquals(payload.plain(), resource.read())
    }

    @Test
    fun readsEmptyResources() {
        val resource = EmbeddedResource(Compression.NONE, 0, cacheDecoded = false, "")

        assertContentEquals(ByteArray(0), resource.read())
    }

    @Test
    fun readsText() {
        val payload = TEST_PAYLOADS.first { it.name == "text" }
        val resource = EmbeddedResource(Compression.ZLIB, payload.plain().size, cacheDecoded = false, payload.compressed)

        assertEquals(payload.plain().decodeToString(), resource.readText())
    }

    @Test
    fun cachedReadsNeverExposeTheCachedArray() {
        val payload = TEST_PAYLOADS.first { it.name == "text" }
        val resource = EmbeddedResource(Compression.ZLIB, payload.plain().size, cacheDecoded = true, payload.compressed)

        val first = resource.read()
        val second = resource.read()
        assertFalse(first === second, "every read hands out a fresh array")
        first.fill(0)

        assertContentEquals(payload.plain(), resource.read(), "mutating a result must not corrupt the cache")
    }

    @Test
    fun uncachedReadsDecodeIndependently() {
        val payload = TEST_PAYLOADS.first { it.name == "text" }
        val resource = EmbeddedResource(Compression.ZLIB, payload.plain().size, cacheDecoded = false, payload.compressed)

        val first = resource.read()
        first.fill(0)

        assertContentEquals(payload.plain(), resource.read())
    }

    @Test
    fun rejectsPayloadsThatDoNotMatchTheirMetadata() {
        val payload = TEST_PAYLOADS.first { it.name == "stored" }

        assertFailsWith<IllegalStateException> {
            EmbeddedResource(Compression.NONE, payload.plain().size + 1, cacheDecoded = false, payload.compressed).read()
        }
        assertFailsWith<IllegalStateException> {
            EmbeddedResource(Compression.ZLIB, payload.plain().size, cacheDecoded = false, "not base64!").read()
        }
    }

    @Test
    fun describesItself() {
        assertEquals(
            "EmbeddedResource(algorithm=NONE, size=3, cacheDecoded=true, chunks=1)",
            EmbeddedResource(Compression.NONE, 3, cacheDecoded = true, "YWJj").toString(),
        )
    }
}
