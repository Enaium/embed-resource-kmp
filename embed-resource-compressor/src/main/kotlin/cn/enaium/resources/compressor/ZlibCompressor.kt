package cn.enaium.resources.compressor

import java.util.zip.Deflater

/**
 * [Compressor] producing RFC 1950 (zlib) streams, the format for which every platform has a decoder: `Inflater` on
 * the JVM and Android, `zlib` in Kotlin/Native's platform libraries, and the pure Kotlin decoder of the runtime
 * everywhere else.
 */
public class ZlibCompressor(
    /** zlib compression level, [MIN_LEVEL] (store) to [MAX_LEVEL] (best). */
    public val level: Int = DEFAULT_LEVEL,
) : Compressor {

    init {
        require(level in MIN_LEVEL..MAX_LEVEL) {
            "zlib compression level must be between $MIN_LEVEL and $MAX_LEVEL but was $level"
        }
    }

    override fun compress(data: ByteArray): ByteArray {
        // `nowrap = false` keeps the RFC 1950 header and Adler-32 trailer that the runtime decoders expect.
        val deflater = Deflater(level)
        try {
            deflater.setInput(data)
            deflater.finish()

            var buffer = ByteArray(initialCapacity(data.size))
            var size = 0
            while (!deflater.finished()) {
                if (size == buffer.size) {
                    buffer = buffer.copyOf(buffer.size * 2)
                    continue
                }
                val written = deflater.deflate(buffer, size, buffer.size - size)
                if (written == 0) {
                    // Output space is available and the input is complete, so zlib never stalls here.
                    error("zlib deflater made no progress while $size of ${buffer.size} bytes are buffered")
                }
                size += written
            }
            return buffer.copyOf(size)
        } finally {
            deflater.end()
        }
    }

    public companion object {

        public const val MIN_LEVEL: Int = 0
        public const val MAX_LEVEL: Int = 9

        /** zlib's own default level. */
        public const val DEFAULT_LEVEL: Int = 6

        private fun initialCapacity(size: Int): Int = (size + (size shr 2) + 64).coerceAtLeast(64)
    }
}
