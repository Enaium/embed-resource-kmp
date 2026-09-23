package cn.enaium.sample

import cn.enaium.sample.resources.Resources
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EmbeddedResourcesTest {

    @Test
    fun listsEveryVisibleResource() {
        assertEquals(
            listOf(
                "bin/blob.bin",
                "data/config.json",
                "data/notes.txt",
                "empty.txt",
                "images/logo.png",
                "unicode/价格\$usd.json",
            ),
            Resources.paths,
        )
    }

    @Test
    fun readsTextResources() {
        assertEquals("embedded resources work on every platform\n", Resources.readText("data/notes.txt"))

        val config = Resources.readText("data/config.json")!!
        assertTrue(config.startsWith("{\n  \"resources\": [\n"))
        assertTrue(config.endsWith("  ]\n}\n"))
        assertEquals(4145, Resources.readBytes("data/config.json")!!.size)
    }

    @Test
    fun readsBinaryResourcesThatSpanChunksAndFiles() {
        val blob = Resources.readBytes("bin/blob.bin")!!
        assertEquals(40960, blob.size)
        assertEquals(-1105345308, checksum(blob))

        val logo = Resources.readBytes("images/logo.png")!!
        assertEquals(2048, logo.size)
        assertEquals(-987810770, checksum(logo))
    }

    @Test
    fun readsEmptyResources() {
        assertContentEquals(ByteArray(0), Resources.readBytes("empty.txt"))
    }

    @Test
    fun readsResourcesRepeatedly() {
        assertContentEquals(Resources.readBytes("bin/blob.bin"), Resources.readBytes("bin/blob.bin"))
    }

    @Test
    fun readsResourcesWithNamesThatNeedEscaping() {
        assertEquals("{\"price\": \"9.99\", \"currency\": \"USD\"}\n", Resources.readText("unicode/价格\$usd.json"))
    }

    @Test
    fun skipsHiddenFiles() {
        for (path in SKIPPED_FILES.keys) {
            assertFalse(Resources.exists(path), path)
            assertNull(Resources.readBytes(path), path)
        }
    }

    @Test
    fun reportsMissingResources() {
        assertFalse(Resources.exists("data/missing.json"))
        assertNull(Resources.readBytes("data/missing.json"))
        assertNull(Resources.readText("data/missing.json"))
    }

    private fun checksum(bytes: ByteArray): Int {
        var hash = 1
        for (byte in bytes) {
            hash = hash * 31 + (byte.toInt() and 0xFF)
        }
        return hash
    }
}
