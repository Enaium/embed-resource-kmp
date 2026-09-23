package cn.enaium.resources

/**
 * A resource embedded in the compiled binary as Base64 encoded chunks, optionally zlib compressed.
 *
 * The `cn.enaium.embedresource` Gradle plugin generates the instances of this class together with a path based facade
 * (`Resources.readBytes(path)` by default), which is the API applications normally use. Decoding happens on first
 * access, so resources that are never read cost nothing but their constant pool entries.
 */
public class EmbeddedResource(
    /** `true` when the payload is a zlib stream, `false` when it holds the resource bytes as they are. */
    public val compressed: Boolean,
    /** Size of the decoded resource in bytes. */
    public val size: Int,
    private vararg val chunks: String,
) {

    /**
     * Decodes the payload and decompresses it when [compressed] is `true`.
     *
     * Every call decodes again, nothing is cached: the returned array belongs to the caller and can be mutated.
     *
     * @throws IllegalStateException when the embedded payload does not match the metadata generated with it.
     */
    public fun read(): ByteArray {
        val payload = Base64Codec.decode(chunks)
        val bytes = if (compressed) inflateZlib(payload, size) else payload
        if (bytes.size != size) invalidEmbeddedResource("expected $size bytes but decoded ${bytes.size}")
        return bytes
    }

    /** Reads the resource as an UTF-8 string, decoding and decompressing it when necessary. */
    public fun readText(): String = read().decodeToString()

    override fun toString(): String = "EmbeddedResource(size=$size, compressed=$compressed, chunks=${chunks.size})"
}
