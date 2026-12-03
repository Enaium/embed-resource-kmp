package cn.enaium.resources.compressor

/**
 * Compression formats the plugin can produce and the runtime can decode.
 */
public enum class CompressionAlgorithm(
    /** Identifier written into the generated sources, see `cn.enaium.resources.Compression`. */
    public val id: String,
    /** Level used when a build script does not pick one. */
    public val defaultLevel: Int,
    /** Levels the underlying library accepts. */
    public val levelRange: IntRange,
) {

    /** RFC 1950 zlib, decoded everywhere without a dependency and the fallback for targets zstd does not cover. */
    ZLIB("zlib", defaultLevel = 6, levelRange = 0..9),

    /** RFC 8878 Zstandard, decoded by `com.squareup.zstd:zstd-kmp` at runtime. */
    ZSTD("zstd", defaultLevel = 3, levelRange = 1..22),
    ;

    public companion object {

        /** Resolves an [id] written by a previous build, for example `zstd`. */
        public fun fromId(id: String): CompressionAlgorithm? = entries.firstOrNull { it.id == id }
    }
}
