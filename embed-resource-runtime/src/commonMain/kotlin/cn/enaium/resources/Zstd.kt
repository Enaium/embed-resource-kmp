package cn.enaium.resources

/**
 * Decompresses an RFC 8878 Zstandard frame of exactly [size] bytes.
 *
 * `com.squareup.zstd:zstd-kmp` provides the decoder on the JVM, Android, Apple platforms (except watchOS), Linux and
 * Windows. Targets it does not cover - Kotlin/JS, Kotlin/Wasm and watchOS - report a clear error when a zstd resource
 * is read; the plugin refuses to build zstd payloads for a project with such targets.
 */
internal expect fun inflateZstd(data: ByteArray, size: Int): ByteArray
