package cn.enaium.resources.gradle

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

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

    private fun generate(resources: List<EmbeddedResource>): List<GeneratedSource> =
        ResourceCodeGenerator("com.example.resources", "Resources", chunkSize = 4, chunksPerSourceFile = 2).generate(resources)

    private fun resource(path: String, payload: ByteArray, compressed: Boolean = false): EmbeddedResource =
        EmbeddedResource(path = path, originalSize = payload.size, compressed = compressed, payload = payload)
}
