package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.CompressionAlgorithm
import cn.enaium.resources.compressor.ZlibCompressor
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ResourceCodeGeneratorTest {

    @Test
    fun writesFacadeAndDataObject() {
        val sources = generate(listOf(resource("data/config.json", "abc".encodeToByteArray())))

        assertEquals(listOf("ResourcesData0.kt", "Resources.kt"), sources.map { it.fileName })
        val data = sources.first().content
        assertContains(data, "package com.example.resources")
        assertContains(data, "internal object ResourcesData0 {")
        assertContains(data, "internal const val c0: String = \"YWJj\"")

        val facade = sources.last().content
        assertContains(facade, "import cn.enaium.resources.Compression")
        assertContains(facade, "public object Resources {")
        assertContains(facade, "public val paths: List<String> = listOf(")
        assertContains(facade, "\"data/config.json\",")
        assertContains(facade, "private val embedded0: EmbeddedResource = EmbeddedResource(Compression.NONE, 3, true, ResourcesData0.c0)")
        assertContains(facade, "\"data/config.json\" to embedded0,")
    }

    @Test
    fun marksCompressedPayloadsWithTheirAlgorithm() {
        for (algorithm in listOf(CompressionAlgorithm.ZLIB, CompressionAlgorithm.ZSTD)) {
            val sources = generate(listOf(resource("data.json", "abc".encodeToByteArray(), algorithm = algorithm, compressed = true)))

            assertContains(
                sources.last().content,
                "private val embedded0: EmbeddedResource = " +
                    "EmbeddedResource(Compression.${algorithm.name}, 3, true, ResourcesData0.c0)",
            )
        }
    }

    @Test
    fun splitsPayloadsIntoChunksAndFiles() {
        val sources = generate(listOf(resource("blob.bin", ByteArray(10) { it.toByte() })))

        assertEquals(listOf("ResourcesData0.kt", "ResourcesData1.kt", "Resources.kt"), sources.map { it.fileName })
        assertContains(sources[0].content, "internal const val c0: String = \"AAECAw==\"")
        assertContains(sources[0].content, "internal const val c1: String = \"BAUGBw==\"")
        assertContains(sources[1].content, "internal const val c0: String = \"CAk=\"")
        assertContains(sources.last().content, "private val embedded0: EmbeddedResource = EmbeddedResource(Compression.NONE, 10, true, ResourcesData0.c0, ResourcesData0.c1, ResourcesData1.c0)")
    }

    @Test
    fun embedsIdenticalContentOnlyOnce() {
        val content = "same bytes".encodeToByteArray()
        val sources = generate(
            listOf(
                resource("data/a.json", content, compressed = true),
                resource("data/b.json", content, compressed = true),
                resource("data/c.json", "different".encodeToByteArray()),
            ),
        )

        val facade = sources.last().content
        assertEquals(1, Regex("private val embedded0:").findAll(facade).count())
        assertEquals(1, Regex("private val embedded1:").findAll(facade).count())
        assertEquals(0, Regex("private val embedded2:").findAll(facade).count())
        assertContains(facade, "\"data/a.json\" to embedded0,")
        assertContains(facade, "\"data/b.json\" to embedded0,")
        assertContains(facade, "\"data/c.json\" to embedded1,")
        // One payload for the two identical resources (three chunks of four bytes), one for the third (three more).
        assertEquals(6, sources.filter { it.fileName.startsWith("ResourcesData") }.sumOf { source ->
            Regex("internal const val c\\d+: String").findAll(source.content).count()
        })
    }

    @Test
    fun generatesAccessorsWithoutExtension() {
        val sources = generate(
            listOf(
                resource("images/logo.png", "png".encodeToByteArray()),
                resource("images/hero-banner.jpg", "jpg".encodeToByteArray()),
                resource("data/config.json", "json".encodeToByteArray()),
                resource("readme.txt", "txt".encodeToByteArray()),
            ),
            mode = AccessorMode.WITHOUT_EXTENSION,
        )

        val facade = sources.last().content
        assertContains(facade, "public object images {")
        assertContains(facade, "public val logo: ByteArray get() = embedded0.read()")
        assertContains(facade, "public val `hero-banner`: ByteArray get() = embedded1.read()")
        assertContains(facade, "public object data {")
        assertContains(facade, "public val config: ByteArray get() = embedded2.read()")
        assertContains(facade, "public val readme: ByteArray get() = embedded3.read()")
        assertContains(facade, "/** Reads `images/logo.png`. */")
    }

    @Test
    fun generatesAccessorsWithExtension() {
        val sources = generate(
            listOf(
                resource("images/logo.png", "png".encodeToByteArray()),
                resource("config/app.min.json", "json".encodeToByteArray()),
                resource("LICENSE", "license".encodeToByteArray()),
            ),
            mode = AccessorMode.WITH_EXTENSION,
        )

        val facade = sources.last().content
        assertContains(facade, "public object images {")
        assertContains(facade, "public object logo {")
        assertContains(facade, "public val png: ByteArray get() = embedded0.read()")
        assertContains(facade, "public object config {")
        assertContains(facade, "public object app {")
        assertContains(facade, "public object min {")
        assertContains(facade, "public val json: ByteArray get() = embedded1.read()")
        assertContains(facade, "public val LICENSE: ByteArray get() = embedded2.read()")
    }

    @Test
    fun rejectsAccessorsThatWouldCollide() {
        val failure = assertFailsWith<IllegalArgumentException> {
            generate(
                listOf(
                    resource("images/logo.png", "png".encodeToByteArray()),
                    resource("images/logo.jpg", "jpg".encodeToByteArray()),
                ),
                mode = AccessorMode.WITHOUT_EXTENSION,
            )
        }
        assertContains(failure.message.orEmpty(), "images/logo.png")
        assertContains(failure.message.orEmpty(), "images/logo.jpg")
    }

    @Test
    fun rejectsAccessorsThatWouldBeAPropertyAndAnObject() {
        val failure = assertFailsWith<IllegalArgumentException> {
            generate(
                listOf(
                    resource("images.png", "png".encodeToByteArray()),
                    resource("images/logo.png", "logo".encodeToByteArray()),
                ),
                mode = AccessorMode.WITHOUT_EXTENSION,
            )
        }
        assertContains(failure.message.orEmpty(), "images")
    }

    @Test
    fun writesTheFacadeWithoutResources() {
        val sources = generate(emptyList(), mode = AccessorMode.WITH_EXTENSION)

        assertEquals(listOf("Resources.kt"), sources.map { it.fileName })
        assertContains(sources.single().content, "public val paths: List<String> = emptyList()")
        assertContains(sources.single().content, "emptyMap()")
    }

    @Test
    fun embedsEmptyPayloadsWithoutChunks() {
        val sources = generate(listOf(resource("empty.txt", ByteArray(0))))

        assertEquals(listOf("Resources.kt"), sources.map { it.fileName })
        assertContains(sources.single().content, "private val embedded0: EmbeddedResource = EmbeddedResource(Compression.NONE, 0, true, \"\")")
        assertContains(sources.single().content, "\"empty.txt\" to embedded0,")
    }

    @Test
    fun respectsTheConfiguredObjectName() {
        val generator = ResourceCodeGenerator("com.example", "AppResources", 4, 2, cacheDecoded = true, accessorMode = AccessorMode.NONE)

        val sources = generator.generate(listOf(resource("a.txt", "abcdef".encodeToByteArray())))

        assertEquals(listOf("AppResourcesData0.kt", "AppResources.kt"), sources.map { it.fileName })
        assertContains(sources.last().content, "public object AppResources {")
        assertContains(sources.last().content, "private val embedded0: EmbeddedResource = EmbeddedResource(Compression.NONE, 6, true, AppResourcesData0.c0, AppResourcesData0.c1)")
    }

    @Test
    fun writesTheConfiguredCacheFlag() {
        val sources = generate(listOf(resource("a.txt", "abc".encodeToByteArray())), cacheDecoded = false)

        assertContains(sources.last().content, "EmbeddedResource(Compression.NONE, 3, false, ResourcesData0.c0)")
    }

    @Test
    fun escapesPathsThatNeedIt() {
        val path = "weird/quote\"dollar\$back\\slash\u0001.txt"

        val sources = generate(listOf(resource(path, "abc".encodeToByteArray())))

        assertContains(sources.last().content, "        \"weird/quote\\\"dollar\\\$back\\\\slash\\u0001.txt\",")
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

        val compressedPayload = ZlibCompressor(6).compress(plain)
        val resource = EmbeddedResource(
            path = "data/large.bin",
            originalSize = plain.size,
            hash = "hash",
            algorithm = CompressionAlgorithm.ZLIB,
            compressed = true,
            payload = compressedPayload,
        )
        val sources = ResourceCodeGenerator("com.example.resources", "Resources", 16 * 1024, 32, cacheDecoded = true, accessorMode = AccessorMode.NONE)
            .generate(listOf(resource))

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

        // Chunks are base64 encoded one by one, exactly like the runtime decodes them.
        val decoder = Base64.getDecoder()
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

    private fun generate(
        resources: List<EmbeddedResource>,
        mode: AccessorMode = AccessorMode.NONE,
        cacheDecoded: Boolean = true,
    ): List<GeneratedSource> =
        ResourceCodeGenerator("com.example.resources", "Resources", 4, 2, cacheDecoded, mode).generate(resources)

    private fun resource(
        path: String,
        payload: ByteArray,
        algorithm: CompressionAlgorithm = CompressionAlgorithm.ZLIB,
        compressed: Boolean = false,
    ): EmbeddedResource = EmbeddedResource(
        path = path,
        originalSize = payload.size,
        hash = payload.fold(0) { hash, byte -> hash * 31 + byte }.toString(),
        algorithm = algorithm,
        compressed = compressed,
        payload = payload,
    )
}
