package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.CompressionAlgorithm
import java.util.Base64

/** A generated Kotlin source file, named relative to the package directory. */
internal class GeneratedSource(
    val fileName: String,
    val content: String,
)

/**
 * Emits the facade object, its type-safe accessors and the data objects they refer to.
 *
 * Payload bytes become Base64 string constants rather than `byteArrayOf(...)` calls: a call with tens of thousands of
 * arguments is orders of magnitude slower to parse and compile, while a constant string may not hold more than 64 KiB
 * of modified UTF-8 in a class file. Payloads are therefore split into chunks of [chunkSize] bytes, and chunks are
 * grouped into source files holding [chunksPerSourceFile] constants each.
 *
 * Resources with identical content share one payload, one [cn.enaium.resources.EmbeddedResource] and, when
 * [cacheDecoded] is on, one decoded cache entry.
 */
internal class ResourceCodeGenerator(
    private val packageName: String,
    private val objectName: String,
    private val chunkSize: Int,
    private val chunksPerSourceFile: Int,
    private val cacheDecoded: Boolean,
    private val accessorMode: AccessorMode,
) {

    private val encoder: Base64.Encoder = Base64.getEncoder()

    fun generate(resources: List<EmbeddedResource>): List<GeneratedSource> {
        val chunks = mutableListOf<String>()
        val unique = LinkedHashMap<String, UniquePayload>()
        val references = LinkedHashMap<String, String>()

        for (resource in resources) {
            val key = "${resource.algorithm.id}:${resource.originalSize}:${resource.hash}"
            val payload = unique.getOrPut(key) { UniquePayload(resource, "embedded" + unique.size) }
            references[resource.path] = payload.propertyName
        }

        for (payload in unique.values) {
            if (payload.resource.payload.isEmpty()) {
                payload.chunks += "\"\""
            } else {
                var offset = 0
                while (offset < payload.resource.payload.size) {
                    val size = minOf(chunkSize, payload.resource.payload.size - offset)
                    val index = chunks.size
                    chunks += encoder.encodeToString(payload.resource.payload.copyOfRange(offset, offset + size))
                    payload.chunks += reference(index)
                    offset += size
                }
            }
        }

        val sources = mutableListOf<GeneratedSource>()
        chunks.chunked(chunksPerSourceFile).forEachIndexed { file, fileChunks ->
            sources += GeneratedSource(dataFileName(file), dataObject(file, fileChunks))
        }
        sources += GeneratedSource("$objectName.kt", facade(resources, unique.values.toList(), references))
        return sources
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

    private fun facade(
        resources: List<EmbeddedResource>,
        payloads: List<UniquePayload>,
        references: Map<String, String>,
    ): String = buildString {
        appendLine(HEADER)
        appendLine()
        appendLine("package $packageName")
        appendLine()
        appendLine("import cn.enaium.resources.Compression")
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

        for (payload in payloads) {
            val payloadResource = payload.resource
            val algorithm = if (payloadResource.compressed) payloadResource.algorithm else CompressionAlgorithm.ZLIB
            val compression = if (payloadResource.compressed) algorithm.constant else "Compression.NONE"
            appendLine(
                "    private val ${payload.propertyName}: EmbeddedResource = " +
                    "EmbeddedResource($compression, ${payloadResource.originalSize}, $cacheDecoded, " +
                    payload.chunks.joinToString(", ") + ")",
            )
        }
        if (payloads.isNotEmpty()) appendLine()

        appendLine("    private val entries: Map<String, EmbeddedResource> =")
        if (resources.isEmpty()) {
            appendLine("        emptyMap()")
        } else {
            appendLine("        mapOf(")
            for (resource in resources) {
                appendLine("            \"${escape(resource.path)}\" to ${references.getValue(resource.path)},")
            }
            appendLine("        )")
        }
        appendLine()

        if (accessorMode != AccessorMode.NONE && resources.isNotEmpty()) {
            val root = accessorRoot(resources, references)
            appendAccessors(root, "    ", this)
            appendLine()
        }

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

    private fun accessorRoot(resources: List<EmbeddedResource>, references: Map<String, String>): AccessorNode {
        val root = AccessorNode("", "", "")
        for (resource in resources) {
            val names = accessorNames(resource.path)
            var node = root
            for (name in names) {
                node = node.children.getOrPut(name) { AccessorNode(identifier(name), name, node.childPath(name)) }
            }
            val existing = node.resource
            if (existing != null) {
                throw IllegalArgumentException(
                    "resources '${existing.path}' and '${resource.path}' both map to the accessor " +
                        "'${node.resourcePath()}' with embedres.accessors $accessorMode; rename one of them or " +
                        "choose another accessor mode",
                )
            }
            node.resource = resource
            node.reference = references.getValue(resource.path)
        }
        validateAccessors(root)
        return root
    }

    /** Rejects identifiers that sanitize to the same name and nodes that would be a property and an object at once. */
    private fun validateAccessors(node: AccessorNode) {
        val byIdentifier = node.children.values.groupBy { it.name }
        for ((identifier, nodes) in byIdentifier) {
            if (nodes.size > 1) {
                throw IllegalArgumentException(
                    "resources ${nodes.map { "'${it.resource?.path ?: "below '${it.path}'"}" }} all map to the " +
                        "accessor '$identifier' with embedres.accessors $accessorMode; rename one of them or choose " +
                        "another accessor mode",
                )
            }
        }
        for (child in node.children.values) {
            val resource = child.resource
            if (resource != null && child.children.isNotEmpty()) {
                throw IllegalArgumentException(
                    "the accessor '${child.resourcePath()}' would be both the resource '${resource.path}' and a " +
                        "directory with embedres.accessors $accessorMode; rename it or choose another accessor mode",
                )
            }
            validateAccessors(child)
        }
    }

    private fun accessorNames(path: String): List<String> {
        val segments = path.split('/')
        val fileName = segments.last()
        return when (accessorMode) {
            AccessorMode.NONE -> emptyList()
            AccessorMode.WITHOUT_EXTENSION -> {
                val separator = fileName.lastIndexOf('.')
                val stem = if (separator > 0) fileName.substring(0, separator) else fileName
                segments.dropLast(1) + stem
            }
            AccessorMode.WITH_EXTENSION -> {
                val parts = fileName.split('.')
                if (parts.any { it.isEmpty() }) {
                    throw IllegalArgumentException(
                        "resource '$path' has an empty name part, which embedres.accessors WITH_EXTENSION cannot " +
                            "express; rename it or choose another accessor mode",
                    )
                }
                segments.dropLast(1) + parts
            }
        }
    }

    private fun identifier(raw: String): String {
        val sanitized = raw.map { char ->
            when (char) {
                '.', '/', '\\', '[', ']', ':', '<', '>', '"', '`', '\n', '\r', '\t' -> '_'
                else -> char
            }
        }.joinToString("").ifEmpty { "_" }
        return if (PLAIN_IDENTIFIER.matches(sanitized) && sanitized !in KEYWORDS) {
            sanitized
        } else {
            "`$sanitized`"
        }
    }

    private fun appendAccessors(node: AccessorNode, indent: String, out: StringBuilder) {
        for (child in node.children.values) {
            val resource = child.resource
            if (resource != null) {
                out.appendLine("${indent}/** Reads `${resource.path}`. */")
                out.appendLine("${indent}public val ${child.name}: ByteArray get() = ${child.reference}.read()")
            } else {
                out.appendLine("${indent}/** Accessors for resources below `${child.path}/`. */")
                out.appendLine("${indent}public object ${child.name} {")
                appendAccessors(child, "$indent    ", out)
                out.appendLine("$indent}")
            }
            out.appendLine()
        }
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

    private class UniquePayload(val resource: EmbeddedResource, val propertyName: String) {
        val chunks = mutableListOf<String>()
    }

    private class AccessorNode(val name: String, val rawName: String, val path: String) {
        val children = LinkedHashMap<String, AccessorNode>()
        var resource: EmbeddedResource? = null
        var reference: String? = null

        fun childPath(rawName: String): String = if (path.isEmpty()) rawName else "$path/$rawName"

        /** Path of the resource, or of the directory for nodes that only contain resources. */
        fun resourcePath(): String = resource?.path ?: path
    }

    private val CompressionAlgorithm.constant: String
        get() = when (this) {
            CompressionAlgorithm.ZLIB -> "Compression.ZLIB"
            CompressionAlgorithm.ZSTD -> "Compression.ZSTD"
        }

    private companion object {
        const val HEADER: String = "// Generated by the cn.enaium.embedresource Gradle plugin, do not edit."

        val PLAIN_IDENTIFIER = Regex("[A-Za-z_][A-Za-z0-9_]*")

        val KEYWORDS = setOf(
            "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in", "interface", "is",
            "null", "object", "package", "return", "super", "this", "throw", "true", "try", "typealias", "typeof",
            "val", "var", "when", "while",
        )
    }
}
