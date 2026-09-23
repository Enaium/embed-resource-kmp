package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.Compressor
import java.nio.file.Files

/** A resource that is read, compressed when that helps, and ready to be embedded. */
internal class EmbeddedResource(
    val path: String,
    val originalSize: Int,
    val compressed: Boolean,
    val payload: ByteArray,
)

/** Turns scanned files into payloads. */
internal class ResourceEmbedder(private val compressor: Compressor?) {

    /**
     * Reads every resource and keeps the compressed payload only when it is actually smaller.
     *
     * Formats that are already compressed - PNG, JPEG, ZIP, most audio codecs - would only pay for the zlib wrapper
     * and its checksum, so their bytes are stored as they are.
     */
    fun embed(resources: List<ScannedResource>): List<EmbeddedResource> = resources.map { resource ->
        val bytes = Files.readAllBytes(resource.file)
        val compressed = compressor?.compress(bytes)?.takeIf { it.size < bytes.size }
        EmbeddedResource(
            path = resource.path,
            originalSize = bytes.size,
            compressed = compressed != null,
            payload = compressed ?: bytes,
        )
    }
}
