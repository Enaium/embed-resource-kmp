package cn.enaium.resources.gradle

/**
 * Type-safe accessors the generator writes next to the path based facade.
 */
public enum class AccessorMode {

    /** No accessors, only `readBytes(path)`, `readText(path)`, `exists(path)` and `paths`. */
    NONE,

    /**
     * Accessors without the file extension, matching nested directories:
     *
     * ```kotlin
     * val icon: ByteArray = Resources.images.logo   // for images/logo.png
     * ```
     *
     * Two resources of the same directory whose names only differ by extension collide, and the build fails.
     */
    WITHOUT_EXTENSION,

    /**
     * Accessors with the file extension, so every path part becomes a nested object and the last one a property:
     *
     * ```kotlin
     * val icon: ByteArray = Resources.images.logo.png   // for images/logo.png
     * ```
     *
     * File names are split on `.`, so `config/app.min.json` becomes `Resources.config.app.min.json`.
     */
    WITH_EXTENSION,
}
