package cn.enaium.resources.gradle

import java.util.Base64

/** A generated Kotlin source file, named relative to the package directory. */
internal class GeneratedSource(
    val fileName: String,
    val content: String,
)

/**
 * Emits the facade object plus the data objects it refers to.
 *
 * Payload bytes become Base64 string constants rather than `byteArrayOf(...)` calls: a call with tens of thousands of
 * arguments is orders of magnitude slower to parse and compile, while a constant string may not hold more than 64 KiB
 * of modified UTF-8 in a class file. Payloads are therefore split into chunks of [chunkSize] bytes, and chunks are
 * grouped into source files holding [chunksPerSourceFile] constants each.
 */
internal class ResourceCodeGenerator(
    private val packageName: String,
    private val objectName: String,
    private val chunkSize: Int,
    private val chunksPerSourceFile: Int,
) {

    private val encoder: Base64.Encoder = Base64.getEncoder()

    fun generate(resources: List<EmbeddedResource>): List<GeneratedSource> {
        val chunks = mutableListOf<String>()
        val resourceChunks = resources.map { resource ->
            if (resource.payload.isEmpty()) {
                listOf("\"\"")
            } else {
                buildList {
                    var offset = 0
                    while (offset < resource.payload.size) {
                        val size = minOf(chunkSize, resource.payload.size - offset)
                        val index = chunks.size
                        chunks += encoder.encodeToString(resource.payload.copyOfRange(offset, offset + size))
                        add(reference(index))
                        offset += size
                    }
                }
            }
        }

        return buildList {
            chunks.chunked(chunksPerSourceFile).forEachIndexed { file, fileChunks ->
                add(GeneratedSource(dataFileName(file), dataObject(file, fileChunks)))
            }
            add(GeneratedSource("$objectName.kt", facade(resources, resourceChunks)))
        }
    }

    private fun reference(chunk: Int): String =
        "${dataObjectName(chunk / chunksPerSourceFile)}.c${chunk % chunksPerSourceFile}"

    private fun dataObjectName(file: Int): String = objectName + "Data" + file

    private fun dataFileName(file: Int): String = dataObjectName(file) + ".kt"

    private fun dataObject(file: Int, chunks: List<String>): String = buildString {
        appendLine(HEADER)
        appendLine()
        appendLine("package $packageName")
        appendLine()
        appendLine("internal object ${dataObjectName(file)} {")
        chunks.forEachIndexed { index, chunk ->
            appendLine("    internal const val c$index: String = \"$chunk\"")
        }
        appendLine("}")
    }

    private fun facade(resources: List<EmbeddedResource>, resourceChunks: List<List<String>>): String = buildString {
        appendLine(HEADER)
        appendLine()
        appendLine("package $packageName")
        appendLine()
        appendLine("import cn.enaium.resources.EmbeddedResource")
        appendLine()
        appendLine("/**")
        appendLine(" * Resources embedded in the binary by the `cn.enaium.embedresource` Gradle plugin.")
        appendLine(" *")
        appendLine(" * Paths are relative to the configured resources directory and always use `/` as separator.")
        appendLine(" */")
        appendLine("public object $objectName {")
        appendLine()
        appendLine("    /** Paths of all embedded resources, sorted in natural order. */")
        if (resources.isEmpty()) {
            appendLine("    public val paths: List<String> = emptyList()")
        } else {
            appendLine("    public val paths: List<String> = listOf(")
            for (resource in resources) {
                appendLine("        \"${escape(resource.path)}\",")
            }
            appendLine("    )")
        }
        appendLine()
        appendLine("    private val entries: Map<String, EmbeddedResource> =")
        if (resources.isEmpty()) {
            appendLine("        emptyMap()")
        } else {
            appendLine("        mapOf(")
            for ((index, resource) in resources.withIndex()) {
                val chunks = resourceChunks[index].joinToString(", ")
                appendLine(
                    "            \"${escape(resource.path)}\" to " +
                        "EmbeddedResource(${resource.compressed}, ${resource.originalSize}, $chunks),",
                )
            }
            appendLine("        )")
        }
        appendLine()
        appendLine("    /** Returns whether a resource is embedded at [path]. */")
        appendLine("    public fun exists(path: String): Boolean = entries.containsKey(path)")
        appendLine()
        appendLine("    /** Reads the bytes of the resource at [path], or `null` when nothing is embedded there. */")
        appendLine("    public fun readBytes(path: String): ByteArray? = entries[path]?.read()")
        appendLine()
        appendLine("    /** Reads the resource at [path] as an UTF-8 string, or `null` when nothing is embedded there. */")
        appendLine("    public fun readText(path: String): String? = entries[path]?.readText()")
        appendLine("}")
    }

    /** Escapes [value] so that it can be embedded in a Kotlin string literal. */
    private fun escape(value: String): String = buildString {
        for (char in value) {
            when (char) {
                '\\' -> append('\\').append('\\')
                '"' -> append('\\').append('"')
                '$' -> append('\\').append('$')
                '\n' -> append('\\').append('n')
                '\r' -> append('\\').append('r')
                '\t' -> append('\\').append('t')
                else -> if (char.code < 0x20) {
                    append('\\').append('u').append(char.code.toString(16).padStart(4, '0'))
                } else {
                    append(char)
                }
            }
        }
    }

    private companion object {
        const val HEADER: String = "// Generated by the cn.enaium.embedresource Gradle plugin, do not edit."
    }
}
