package cn.enaium.resources.gradle

import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.ProjectLayout
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property

/**
 * Configuration of the `cn.enaium.embedresource` plugin.
 *
 * ```kotlin
 * embedres {
 *     sourceDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
 *     packageName.set("com.example.resources")
 *     objectName.set("Resources")
 *
 *     compression {
 *         enabled.set(true)
 *         level.set(9)
 *     }
 * }
 * ```
 */
public abstract class EmbedResourceExtension @Inject constructor(
    objects: ObjectFactory,
    layout: ProjectLayout,
) {

    /**
     * Directory holding the resources to embed. Every visible regular file below it becomes a resource, its path
     * relative to this directory, with `/` as separator. The build fails when the directory does not exist.
     *
     * Defaults to `src/commonMain/resources`.
     */
    public val sourceDirectory: DirectoryProperty =
        objects.directoryProperty().convention(layout.projectDirectory.dir(DEFAULT_SOURCE_DIRECTORY))

    /**
     * Package of the generated facade, for example `com.example.resources`. Mandatory.
     */
    public val packageName: Property<String> = objects.property(String::class.java)

    /**
     * Name of the generated facade object. Defaults to `Resources`.
     */
    public val objectName: Property<String> = objects.property(String::class.java).convention(DEFAULT_OBJECT_NAME)

    /** Compression settings. */
    public val compression: EmbedResourceCompression = objects.newInstance(EmbedResourceCompression::class.java)

    /**
     * Type-safe accessors to write next to the path based facade. Defaults to [AccessorMode.NONE].
     *
     * ```kotlin
     * embedres {
     *     accessors.set(AccessorMode.WITH_EXTENSION)   // Resources.images.logo.png
     * }
     * ```
     */
    public val accessors: Property<AccessorMode> = objects.property(AccessorMode::class.java)
        .convention(AccessorMode.NONE)

    /**
     * Whether the runtime keeps decoded resources in memory, so that later reads do not decode again.
     *
     * Resources with identical content share one decoded entry. Defaults to `true`.
     */
    public val cacheDecoded: Property<Boolean> = objects.property(Boolean::class.java).convention(true)

    /**
     * Configures [compression] from a build script:
     *
     * ```kotlin
     * embedres {
     *     compression {
     *         level.set(9)
     *     }
     * }
     * ```
     */
    public fun compression(action: Action<EmbedResourceCompression>) {
        action.execute(compression)
    }

    /**
     * Number of payload bytes stored in a single generated string constant.
     *
     * Payloads are chunked to stay well below the 64 KiB limit that the class file format puts on string constants.
     * Defaults to 16 KiB.
     */
    public val chunkSize: Property<Int> = objects.property(Int::class.java).convention(DEFAULT_CHUNK_SIZE)

    /**
     * Number of chunks stored in a single generated source file.
     *
     * Defaults to 32, which keeps every generated file below roughly 700 KiB of Base64 text.
     */
    public val chunksPerSourceFile: Property<Int> =
        objects.property(Int::class.java).convention(DEFAULT_CHUNKS_PER_SOURCE_FILE)

    public companion object {

        public const val DEFAULT_SOURCE_DIRECTORY: String = "src/commonMain/resources"
        public const val DEFAULT_OBJECT_NAME: String = "Resources"
        public const val DEFAULT_CHUNK_SIZE: Int = 16 * 1024
        public const val DEFAULT_CHUNKS_PER_SOURCE_FILE: Int = 32
    }
}
