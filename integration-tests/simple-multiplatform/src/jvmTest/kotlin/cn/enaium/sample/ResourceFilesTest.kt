package cn.enaium.sample

import cn.enaium.sample.resources.Resources
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Compares every embedded resource with the file it was generated from, byte for byte and digest for digest, using
 * the JDK's own SHA-256 as an independent implementation of the expected digests.
 */
class ResourceFilesTest {

    @Test
    fun matchesTheSourceFiles() {
        val root = File("src/commonMain/resources")
        val files = visibleFiles(root)

        assertTrue(files.isNotEmpty(), "no fixture files were found in ${root.absolutePath}")
        for (file in files) {
            val path = file.relativeTo(root).invariantSeparatorsPath
            assertContentEquals(file.readBytes(), Resources.readBytes(path), path)
        }
    }

    @Test
    fun matchesTheDigestsOfTheSourceFiles() {
        val root = File("src/commonMain/resources")
        for (file in visibleFiles(root)) {
            val path = file.relativeTo(root).invariantSeparatorsPath
            assertEquals(RESOURCE_HASHES[path], sha256(file.readBytes()), path)
        }
    }

    @Test
    fun testSha256AgreesWithTheJdkImplementation() {
        val blob = File("src/commonMain/resources/bin/blob.bin").readBytes()

        assertEquals(sha256(blob), Sha256.hex(blob))
        assertEquals(sha256(ByteArray(0)), Sha256.hex(ByteArray(0)))
        assertEquals(sha256(pseudoRandomBytes(300_000)), Sha256.hex(pseudoRandomBytes(300_000)))
    }

    @Test
    fun embedsEveryVisibleFileAndNothingElse() {
        val root = File("src/commonMain/resources")
        val onDisk = root.walkTopDown().filter { it.isFile }.toList()
        val visible = visibleFiles(root)

        assertTrue(onDisk.size > visible.size, "the fixture set has no hidden files any more, update the expectations")
        assertEquals(SKIPPED_FILES.size, onDisk.size - visible.size)
        assertEquals(visible.map { it.relativeTo(root).invariantSeparatorsPath }, Resources.paths)
    }

    private fun visibleFiles(root: File): List<File> = root.walkTopDown()
        .filter { it.isFile }
        .filterNot { file -> file.relativeTo(root).invariantSeparatorsPath.split('/').any { it.startsWith(".") } }
        .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
        .toList()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }

    private fun pseudoRandomBytes(size: Int, seed: Int = 2026): ByteArray {
        var state = seed
        return ByteArray(size) {
            state = state * 1103515245 + 12345
            ((state shr 16) and 0xFF).toByte()
        }
    }
}
