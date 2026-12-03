package cn.enaium.resources

/** How the payload of an [EmbeddedResource] is stored. */
public enum class Compression {

    /** The payload holds the resource bytes as they are. */
    NONE,

    /** RFC 1950 zlib stream. */
    ZLIB,

    /** RFC 8878 Zstandard frame. */
    ZSTD,
}
