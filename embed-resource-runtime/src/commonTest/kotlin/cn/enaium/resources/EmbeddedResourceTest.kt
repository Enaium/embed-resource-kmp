package cn.enaium.resources

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EmbeddedResourceTest {

    @Test
    fun readsStoredResources() {
        val resource = EmbeddedResource(compressed = false, size = 3, "YWJj")

        assertContentEquals(byteArrayOf(0x61, 0x62, 0x63), resource.read())
    }

    @Test
    fun readsCompressedResources() {
        val payload = TEST_PAYLOADS.first { it.name == "repetitive" }
        val resource = EmbeddedResource(compressed = true, size = payload.plain().size, payload.compressed)

        assertContentEquals(payload.plain(), resource.read())
    }

    @Test
    fun readsResourcesSplitIntoChunks() {
        val payload = TEST_PAYLOADS.first { it.name == "duplicated" }
        val encoded = payload.compressed
        val half = (encoded.length / 2 / 4) * 4
        val resource = EmbeddedResource(compressed = true, size = payload.plain().size, encoded.substring(0, half), encoded.substring(half))

        assertContentEquals(payload.plain(), resource.read())
    }

    @Test
    fun readsEmptyResources() {
        val resource = EmbeddedResource(compressed = false, size = 0, "")

        assertContentEquals(ByteArray(0), resource.read())
    }

    @Test
    fun readsText() {
        val payload = TEST_PAYLOADS.first { it.name == "text" }
        val resource = EmbeddedResource(compressed = true, size = payload.plain().size, payload.compressed)

        assertEquals(payload.plain().decodeToString(), resource.readText())
    }

    @Test
    fun rejectsPayloadsThatDoNotMatchTheirMetadata() {
        val payload = TEST_PAYLOADS.first { it.name == "stored" }

        assertFailsWith<IllegalStateException> {
            EmbeddedResource(compressed = false, size = payload.plain().size + 1, payload.compressed).read()
        }
        assertFailsWith<IllegalStateException> {
            EmbeddedResource(compressed = true, size = payload.plain().size, "not base64!").read()
        }
    }

    @Test
    fun describesItself() {
        assertEquals("EmbeddedResource(size=3, compressed=false, chunks=1)", EmbeddedResource(false, 3, "YWJj").toString())
    }
}
