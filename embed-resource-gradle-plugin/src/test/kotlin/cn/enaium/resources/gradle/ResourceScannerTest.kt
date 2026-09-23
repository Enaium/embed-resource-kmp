package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.ZlibCompressor
import java.nio.file.Files
import java.nio.file.Path
import java.util.Random
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResourceScannerTest {

    @Test
    fun listsVisibleFilesSortedByResourcePath() {
        val root = resourcesDirectory(
            "sounds/click.wav" to "wav",
            "data/config.json" to "{}",
            "images/logo.png" to "png",
            "notes.txt" to "text",
        )

        assertEquals(
            listOf("data/config.json", "images/logo.png", "notes.txt", "sounds/click.wav"),
            ResourceScanner.scan(root).map { it.path },
        )
    }

    @Test
    fun skipsHiddenFilesAndDirectories() {
        val root = resourcesDirectory(
            "data/config.json" to "{}",
            ".hidden/secret.txt" to "secret",
            ".DS_Store" to "junk",
            "images/.keep" to "",
        )

        assertEquals(listOf("data/config.json"), ResourceScanner.scan(root).map { it.path })
    }

    @Test
    fun keepsFileNamesThatAreLegalOnEveryPlatform() {
        val root = resourcesDirectory(
            "价格\$usd.json" to "{}",
            "dir with space/file (1).txt" to "text",
            "emoji-🌍.txt" to "text",
        )

        assertEquals(
            listOf("dir with space/file (1).txt", "emoji-🌍.txt", "价格\$usd.json"),
            ResourceScanner.scan(root).map { it.path },
        )
    }

    @Test
    fun returnsNothingForAnEmptyDirectory() {
        assertEquals(emptyList(), ResourceScanner.scan(createTempDirectory("embed-resources")))
    }

    private fun resourcesDirectory(vararg files: Pair<String, String>): Path {
        val root = createTempDirectory("embed-resources")
        for ((path, content) in files) {
            val file = root.resolve(path)
            file.parent.createDirectories()
            file.writeText(content)
        }
        return root
    }
}

class ResourceEmbedderTest {

    @Test
    fun compressesPayloadsThatGetSmaller() {
        val root = createTempDirectory("embed-resources")
        val file = root.resolve("data.json")
        file.writeText(repetitiveJson())

        val embedded = ResourceEmbedder(ZlibCompressor()).embed(listOf(ScannedResource("data.json", file))).single()

        assertTrue(embedded.compressed)
        assertTrue(embedded.payload.size < embedded.originalSize)
        assertEquals(file.toFile().length().toInt(), embedded.originalSize)
    }

    @Test
    fun storesPayloadsThatDoNotGetSmaller() {
        val root = createTempDirectory("embed-resources")
        val file = root.resolve("blob.bin")
        val bytes = ByteArray(4096).also { Random(1).nextBytes(it) }
        Files.write(file, bytes)

        val embedded = ResourceEmbedder(ZlibCompressor()).embed(listOf(ScannedResource("blob.bin", file))).single()

        assertEquals(false, embedded.compressed)
        assertEquals(bytes.toList(), embedded.payload.toList())
    }

    @Test
    fun storesPayloadsWhenCompressionIsDisabled() {
        val root = createTempDirectory("embed-resources")
        val file = root.resolve("data.json")
        file.writeText(repetitiveJson())

        val embedded = ResourceEmbedder(null).embed(listOf(ScannedResource("data.json", file))).single()

        assertEquals(false, embedded.compressed)
        assertEquals(file.toFile().length().toInt(), embedded.payload.size)
    }

    @Test
    fun embedsEmptyFiles() {
        val root = createTempDirectory("embed-resources")
        val file = Files.createFile(root.resolve("empty.txt"))

        val embedded = ResourceEmbedder(ZlibCompressor()).embed(listOf(ScannedResource("empty.txt", file))).single()

        assertEquals(0, embedded.originalSize)
        assertEquals(false, embedded.compressed)
        assertEquals(0, embedded.payload.size)
    }

    private fun repetitiveJson(): String = "{\"repeated\":\"" + "value-".repeat(200) + "\"}"
}
