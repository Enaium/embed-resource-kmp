package cn.enaium.resources.compressor

/** Creates the [Compressor] of an [algorithm] at [level]. */
public object Compressors {

    public fun of(algorithm: CompressionAlgorithm, level: Int = algorithm.defaultLevel): Compressor =
        when (algorithm) {
            CompressionAlgorithm.ZLIB -> ZlibCompressor(level)
            CompressionAlgorithm.ZSTD -> ZstdCompressor(level)
        }
}
