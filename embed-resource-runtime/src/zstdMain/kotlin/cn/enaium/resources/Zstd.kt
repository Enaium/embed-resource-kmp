package cn.enaium.resources

import cn.enaium.zstd.Zstd
import cn.enaium.zstd.ZstdException

/**
 * Decodes through [cn.enaium.zstd:zstd-kmp](https://github.com/Enaium/zstd-kmp).
 *
 * On Kotlin/JS and Kotlin/Wasm the library drives an Emscripten build of zstd through the `@enaium/zstd-kmp` npm
 * package, which the host has to load and initialize with `initZstdKmp()` before the application starts. A missing
 * initialization surfaces as a JavaScript `ReferenceError`, which is reported here with that hint.
 */
internal actual fun inflateZstd(data: ByteArray, size: Int): ByteArray {
    try {
        val bytes = Zstd.decompress(data, size)
        if (bytes.size != size) invalidEmbeddedResource("expected $size bytes but the frame holds ${bytes.size}")
        return bytes
    } catch (error: ZstdException) {
        invalidEmbeddedResource(error.message ?: "malformed zstd frame")
    } catch (error: Throwable) {
        invalidEmbeddedResource(
            "${error.message ?: error::class.simpleName}: zstd on Kotlin/JS and Kotlin/Wasm needs the " +
                "@enaium/zstd-kmp npm package initialized with initZstdKmp() before the application starts",
        )
    }
}
