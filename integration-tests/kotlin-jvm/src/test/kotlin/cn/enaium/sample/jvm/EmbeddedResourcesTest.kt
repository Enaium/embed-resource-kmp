package cn.enaium.sample.jvm

import cn.enaium.sample.jvm.resources.Resources
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EmbeddedResourcesTest {

    /** SHA-256 of the fixture files, computed from the files themselves. */
    private val digests = mapOf(
        "data/blob.bin" to "95ae1e056a98567301840b8a9f2c8d37fa66d08ad8aa8ad1922b7865a5ef9ef3",
        "messages/hello.txt" to "55533151756dce8d261317375e9a5b9d075f56fb94674b8832a8047f323da7f5",
    )

    @Test
    fun readsResourcesInAPlainKotlinJvmProject() {
        assertEquals(listOf("data/blob.bin", "messages/hello.txt"), Resources.paths)
        assertEquals("hello from a plain Kotlin/JVM project\n", Resources.readText("messages/hello.txt"))
    }

    @Test
    fun matchesTheSourceFiles() {
        val root = File("src/main/resources")
        val files = root.walkTopDown().filter { it.isFile }.toList()

        assertTrue(files.isNotEmpty(), "no fixture files were found in ${root.absolutePath}")
        for (file in files) {
            val path = file.relativeTo(root).invariantSeparatorsPath
            assertContentEquals(file.readBytes(), Resources.readBytes(path), path)
        }
    }

    @Test
    fun matchesTheDigestsOfTheSourceFiles() {
        for ((path, digest) in digests) {
            assertEquals(digest, sha256(Resources.readBytes(path)!!), path)
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
}
