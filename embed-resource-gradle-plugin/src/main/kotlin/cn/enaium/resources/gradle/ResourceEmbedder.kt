package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.CompressionAlgorithm
import java.nio.file.Files
import java.security.MessageDigest

/** A resource that is read, hashed, compressed when that helps, and ready to be embedded. */
internal class EmbeddedResource(
    val path: String,
    val originalSize: Int,
    /** SHA-256 of the original bytes, the key of the deduplication. */
    val hash: String,
    /** Algorithm the payload was produced with; [CompressionAlgorithm.ZLIB] when compression is disabled. */
    val algorithm: CompressionAlgorithm,
    /** `true` when [payload] is the compressed form, `false` when it holds the resource bytes as they are. */
    val compressed: Boolean,
    val payload: ByteArray,
)

/** Turns scanned files into payloads. */
internal class ResourceEmbedder(private val compressor: cn.enaium.resources.compressor.Compressor?, private val algorithm: CompressionAlgorithm) {

    /**
     * Reads every resource, hashes it and keeps the compressed payload only when it is actually smaller.
     *
     * Formats that are already compressed - PNG, JPEG, ZIP, most audio codecs - would only pay for the frame header,
     * so their bytes are stored as they are. The hash lets the generator embed identical files only once.
     */
    fun embed(resources: List<ScannedResource>): List<EmbeddedResource> = resources.map { resource ->
        val bytes = Files.readAllBytes(resource.file)
        val compressed = compressor?.compress(bytes)?.takeIf { it.size < bytes.size }
        EmbeddedResource(
            path = resource.path,
            originalSize = bytes.size,
            hash = sha256(bytes),
            algorithm = if (compressed == null) CompressionAlgorithm.ZLIB else algorithm,
            compressed = compressed != null,
            payload = compressed ?: bytes,
        )
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
    }
}
