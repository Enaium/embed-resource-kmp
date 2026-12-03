package cn.enaium.resources.compressor

import com.github.luben.zstd.Zstd

/**
 * [Compressor] producing RFC 8878 (Zstandard) frames.
 *
 * Every platform the runtime decodes on is served by `com.squareup.zstd:zstd-kmp`; the build uses `zstd-jni`, which
 * produces the same frames.
 */
public class ZstdCompressor(
    /** zstd compression level, [minLevel] to [maxLevel]. */
    public val level: Int = CompressionAlgorithm.ZSTD.defaultLevel,
) : Compressor {

    init {
        require(level in MIN_LEVEL..MAX_LEVEL) {
            "zstd compression level must be between $MIN_LEVEL and $MAX_LEVEL but was $level"
        }
    }

    override fun compress(data: ByteArray): ByteArray = Zstd.compress(data, level)

    public companion object {

        public const val MIN_LEVEL: Int = 1
        public const val MAX_LEVEL: Int = 22
    }
}
