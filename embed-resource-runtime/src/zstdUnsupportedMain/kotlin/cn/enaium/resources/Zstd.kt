package cn.enaium.resources

/**
 * zstd has no decoder on this target.
 *
 * The plugin rejects zstd payloads for projects with macOS x64, tvOS x64, watchOS or Kotlin/Wasm (WASI) targets, so
 * this is only reachable when a resource generated for other targets is shared with this one by hand.
 */
internal actual fun inflateZstd(data: ByteArray, size: Int): ByteArray =
    invalidEmbeddedResource("zstd resources are not supported on this target, use compression.algorithm ZLIB instead")
