package cn.enaium.resources.gradle

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResourceCodeGeneratorTest {

    @Test
    fun writesFacadeAndDataObject() {
        val sources = generate(
            listOf(resource("data/config.json", "abc".encodeToByteArray())),
        )

        assertEquals(listOf("ResourcesData0.kt", "Resources.kt"), sources.map { it.fileName })
        val data = sources.first().content
        assertContains(data, "package com.example.resources")
        assertContains(data, "internal object ResourcesData0 {")
        assertContains(data, "internal const val c0: String = \"YWJj\"")

        val facade = sources.last().content
        assertContains(facade, "public object Resources {")
        assertContains(facade, "public val paths: List<String> = listOf(")
        assertContains(facade, "\"data/config.json\",")
        assertContains(facade, "\"data/config.json\" to EmbeddedResource(false, 3, ResourcesData0.c0),")
    }

    @Test
    fun splitsPayloadsIntoChunksAndFiles() {
        val sources = generate(
            listOf(resource("blob.bin", ByteArray(10) { it.toByte() })),
        )

        assertEquals(listOf("ResourcesData0.kt", "ResourcesData1.kt", "Resources.kt"), sources.map { it.fileName })
        assertContains(sources[0].content, "internal const val c0: String = \"AAECAw==\"")
        assertContains(sources[0].content, "internal const val c1: String = \"BAUGBw==\"")
        assertContains(sources[1].content, "internal const val c0: String = \"CAk=\"")
        assertContains(
            sources.last().content,
            "\"blob.bin\" to EmbeddedResource(false, 10, ResourcesData0.c0, ResourcesData0.c1, ResourcesData1.c0),",
        )
    }

    @Test
    fun marksCompressedPayloads() {
        val sources = generate(listOf(resource("data.json", "abc".encodeToByteArray(), compressed = true)))

        assertContains(sources.last().content, "\"data.json\" to EmbeddedResource(true, 3, ResourcesData0.c0),")
    }

    @Test
    fun escapesPathsThatNeedIt() {
        val path = "weird/quote\"dollar\$back\\slash\u0001.txt"

        val sources = generate(listOf(resource(path, "abc".encodeToByteArray())))

        assertContains(sources.last().content, "        \"weird/quote\\\"dollar\\\$back\\\\slash\\u0001.txt\",")
    }

    @Test
    fun writesTheFacadeWithoutResources() {
        val sources = generate(emptyList())

        assertEquals(listOf("Resources.kt"), sources.map { it.fileName })
        assertContains(sources.single().content, "public val paths: List<String> = emptyList()")
        assertContains(sources.single().content, "emptyMap()")
    }

    @Test
    fun embedsEmptyPayloadsWithoutChunks() {
        val sources = generate(listOf(resource("empty.txt", ByteArray(0))))

        assertEquals(listOf("Resources.kt"), sources.map { it.fileName })
        assertContains(sources.single().content, "\"empty.txt\" to EmbeddedResource(false, 0, \"\"),")
    }

    @Test
    fun respectsTheConfiguredObjectName() {
        val generator = ResourceCodeGenerator("com.example", "AppResources", chunkSize = 4, chunksPerSourceFile = 2)

        val sources = generator.generate(listOf(resource("a.txt", "abcdef".encodeToByteArray())))

        assertEquals(listOf("AppResourcesData0.kt", "AppResources.kt"), sources.map { it.fileName })
        assertContains(sources.last().content, "public object AppResources {")
        assertContains(sources.last().content, "\"a.txt\" to EmbeddedResource(false, 6, AppResourcesData0.c0, AppResourcesData0.c1),")
    }

    @Test
    fun generatesMultiMegabytePayloadsThatDecodeAgain() {
        // Semi-random text compresses into a payload of several hundred kilobytes, spread over many chunks, data
        // files and deflate blocks.
        var state = 424242
        val plain = ByteArray(2 * 1024 * 1024) { index ->
            state = state * 1103515245 + 12345
            val value = (state ushr 16) and 0xFF
            when {
                index % 61 == 60 -> '\n'.code.toByte()
                value % 3 == 0 -> ('a'.code + value % 26).toByte()
                value % 3 == 1 -> ('0'.code + value % 10).toByte()
                else -> ' '.code.toByte()
            }
        }

        val compressedPayload = cn.enaium.resources.compressor.ZlibCompressor(6).compress(plain)
        val resource = EmbeddedResource(
            path = "data/large.bin",
            originalSize = plain.size,
            compressed = true,
            payload = compressedPayload,
        )
        val sources = ResourceCodeGenerator("com.example.resources", "Resources", 16 * 1024, 32).generate(listOf(resource))

        // Follow the references the facade emits, in order, and concatenate the constants they point at.
        val facade = sources.single { it.fileName == "Resources.kt" }.content
        val references = Regex("""ResourcesData(\d+)\.c(\d+)""")
            .findAll(facade)
            .map { match -> match.groupValues[1] to match.groupValues[2] }
            .toList()
        val constants = sources
            .filter { it.fileName.startsWith("ResourcesData") }
            .associate { source ->
                val chunks = Regex("""internal const val c(\d+): String = "([^"]*)"""")
                    .findAll(source.content)
                    .associate { match -> match.groupValues[1] to match.groupValues[2] }
                source.fileName.removeSuffix(".kt") to chunks
            }

        assertTrue(
            Regex("""large\.bin" to EmbeddedResource\(true, ${plain.size},""").containsMatchIn(facade),
            "the facade must mark the payload as compressed and keep its original size",
        )
        // Chunks are base64 encoded one by one, exactly like the runtime decodes them.
        val decoder = java.util.Base64.getDecoder()
        val chunks = references.map { (file, index) ->
            decoder.decode(constants.getValue("ResourcesData$file").getValue(index))
        }
        val payload = ByteArray(chunks.sumOf { it.size })
        var position = 0
        for (chunk in chunks) {
            chunk.copyInto(payload, position)
            position += chunk.size
        }
        assertContentEquals(compressedPayload, payload, "the generated constants do not rebuild the payload")

        val inflater = java.util.zip.Inflater()
        val decoded = ByteArray(plain.size)
        try {
            inflater.setInput(payload)
            var offset = 0
            while (offset < decoded.size) {
                val written = inflater.inflate(decoded, offset, decoded.size - offset)
                check(written > 0) { "inflater made no progress" }
                offset += written
            }
        } finally {
            inflater.end()
        }
        assertContentEquals(plain, decoded, "the payload does not decompress to the original resource")
    }

    private fun generate(resources: List<EmbeddedResource>): List<GeneratedSource> =
        ResourceCodeGenerator("com.example.resources", "Resources", chunkSize = 4, chunksPerSourceFile = 2).generate(resources)

    private fun resource(path: String, payload: ByteArray, compressed: Boolean = false): EmbeddedResource =
        EmbeddedResource(path = path, originalSize = payload.size, compressed = compressed, payload = payload)
}
