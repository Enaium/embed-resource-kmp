package cn.enaium.resources

/**
 * A resource embedded in the compiled binary as Base64 encoded chunks, optionally compressed.
 *
 * The `cn.enaium.embedresource` Gradle plugin generates the instances of this class together with a path based facade
 * (`Resources.readBytes(path)` by default), which is the API applications normally use. Decoding happens on first
 * access, so resources that are never read cost nothing but their constant pool entries.
 */
public class EmbeddedResource(
    /** How the payload is stored, see [Compression]. */
    public val algorithm: Compression,
    /** Size of the decoded resource in bytes. */
    public val size: Int,
    /** Whether the decoded bytes are kept, so that later reads do not decode again. */
    public val cacheDecoded: Boolean,
    private vararg val chunks: String,
) {

    private var decoded: ByteArray? = null

    /**
     * Decodes the payload and decompresses it according to [algorithm].
     *
     * Reads are not synchronized: concurrent first reads may decode twice and produce identical bytes. The returned
     * array always belongs to the caller, so mutating it never corrupts the cache.
     *
     * @throws IllegalStateException when the embedded payload does not match the metadata generated with it.
     */
    public fun read(): ByteArray {
        if (!cacheDecoded) {
            return decode()
        }
        val cached = decoded
        if (cached != null) {
            return cached.copyOf()
        }
        val bytes = decode()
        decoded = bytes
        return bytes.copyOf()
    }

    /** Reads the resource as an UTF-8 string, decoding and decompressing it when necessary. */
    public fun readText(): String = read().decodeToString()

    private fun decode(): ByteArray {
        val payload = Base64Codec.decode(chunks)
        val bytes = when (algorithm) {
            Compression.NONE -> payload
            Compression.ZLIB -> inflateZlib(payload, size)
            Compression.ZSTD -> inflateZstd(payload, size)
        }
        if (bytes.size != size) invalidEmbeddedResource("expected $size bytes but decoded ${bytes.size}")
        return bytes
    }

    override fun toString(): String =
        "EmbeddedResource(algorithm=$algorithm, size=$size, cacheDecoded=$cacheDecoded, chunks=${chunks.size})"
}
