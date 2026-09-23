package cn.enaium.resources

/**
 * Targets without a synchronous platform inflater - Kotlin/Native, Kotlin/JS and Kotlin/Wasm - decode with the pure
 * Kotlin implementation, which keeps the runtime free of platform libraries and identical on every platform.
 */
internal actual fun inflateZlib(data: ByteArray, size: Int): ByteArray = PureInflater.inflate(data, size)
