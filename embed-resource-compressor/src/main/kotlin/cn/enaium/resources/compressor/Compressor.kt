package cn.enaium.resources.compressor

/**
 * Compresses resource payloads before the Gradle plugin embeds them into generated Kotlin sources.
 *
 * The matching decompressor lives in the `embed-resource-runtime` artifact, which is the only code that runs on the
 * device: compression is a build time concern, decompression is a runtime concern.
 */
public interface Compressor {

    /** Returns [data] in a form the runtime is able to decode. */
    public fun compress(data: ByteArray): ByteArray
}
