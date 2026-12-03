package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.CompressionAlgorithm
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Reads the resources of [sourceDirectory], compresses every payload that gets smaller, and writes the generated
 * Kotlin sources into [outputDirectory].
 *
 * The task is cacheable and its inputs and outputs are fully declared, so it takes part in up-to-date checks, the
 * build cache and parallel builds.
 */
@CacheableTask
public abstract class EmbedResourcesTask : DefaultTask() {

    /** Directory holding the resources; Gradle fails the task when it does not exist. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val sourceDirectory: DirectoryProperty

    /** Package of the generated facade, see [EmbedResourceExtension.packageName]. */
    @get:Input
    @get:Optional
    public abstract val packageName: Property<String>

    /** Name of the generated facade object. */
    @get:Input
    public abstract val objectName: Property<String>

    /** Whether compressible payloads are compressed. */
    @get:Input
    public abstract val compressionEnabled: Property<Boolean>

    /** Compression format, see [EmbedResourceCompression.algorithm]. */
    @get:Input
    public abstract val compressionAlgorithm: Property<CompressionAlgorithm>

    /** Compression level of [compressionAlgorithm]. */
    @get:Input
    public abstract val compressionLevel: Property<Int>

    /** Type-safe accessors to generate, see [EmbedResourceExtension.accessors]. */
    @get:Input
    public abstract val accessorMode: Property<AccessorMode>

    /** Whether the runtime keeps decoded resources in memory. */
    @get:Input
    public abstract val cacheDecoded: Property<Boolean>

    /**
     * Targets of the project that cannot decode zstd, see [EmbedResourceCompression.algorithm].
     *
     * The plugin fills this in from the Kotlin Multiplatform targets so that a zstd build fails here instead of at
     * the first read on the device.
     */
    @get:Input
    public abstract val zstdUnsupportedTargets: ListProperty<String>

    /** Payload bytes per generated string constant. */
    @get:Input
    public abstract val chunkSize: Property<Int>

    /** Chunks per generated source file. */
    @get:Input
    public abstract val chunksPerSourceFile: Property<Int>

    /** Directory the generated sources are written to. */
    @get:OutputDirectory
    public abstract val outputDirectory: DirectoryProperty

    @TaskAction
    public fun embed() {
        val packageName = Names.packageName(this.packageName.orNull.orEmpty())
        val objectName = Names.objectName(this.objectName.get())
        val chunkSize = this.chunkSize.get()
        val chunksPerSourceFile = this.chunksPerSourceFile.get()
        val algorithm = compressionAlgorithm.get()
        val compressionLevel = this.compressionLevel.get()
        require(chunkSize in MIN_CHUNK_SIZE..MAX_CHUNK_SIZE) {
            "embedres.chunkSize must be between $MIN_CHUNK_SIZE and $MAX_CHUNK_SIZE but was $chunkSize"
        }
        require(chunksPerSourceFile > 0) {
            "embedres.chunksPerSourceFile must be positive but was $chunksPerSourceFile"
        }
        require(compressionLevel in algorithm.levelRange) {
            "embedres.compression.level must be between ${algorithm.levelRange.first} and " +
                "${algorithm.levelRange.last} for ${algorithm.id} but was $compressionLevel"
        }
        val unsupportedTargets = zstdUnsupportedTargets.get()
        if (algorithm == CompressionAlgorithm.ZSTD && unsupportedTargets.isNotEmpty()) {
            throw GradleException(
                "embedres.compression.algorithm is ${algorithm.id}, which has no decoder on " +
                    "${unsupportedTargets.joinToString()}; set embedres.compression.algorithm to " +
                    "${CompressionAlgorithm.ZLIB.id} or remove those targets",
            )
        }

        // Resources that disappeared, or whose path changed, must not survive in the generated sources.
        val output = outputDirectory.get().asFile
        output.deleteRecursively()

        val resourcesDirectory = sourceDirectory.get().asFile
        val compression = compressionEnabled.get()
        val compressor = if (compression) cn.enaium.resources.compressor.Compressors.of(algorithm, compressionLevel) else null
        val embedded = ResourceEmbedder(compressor, algorithm).embed(ResourceScanner.scan(resourcesDirectory.toPath()))
        val sources = ResourceCodeGenerator(
            packageName = packageName,
            objectName = objectName,
            chunkSize = chunkSize,
            chunksPerSourceFile = chunksPerSourceFile,
            cacheDecoded = cacheDecoded.get(),
            accessorMode = accessorMode.get(),
        ).generate(embedded)

        val packageDirectory = output.toPath().resolve(packageName.replace('.', '/'))
        Files.createDirectories(packageDirectory)
        for (source in sources) {
            Files.writeString(packageDirectory.resolve(source.fileName), source.content, StandardCharsets.UTF_8)
        }

        val originalBytes = embedded.sumOf { it.originalSize }
        val payloadBytes = embedded.distinctBy { "${it.algorithm.id}:${it.originalSize}:${it.hash}" }.sumOf { it.payload.size }
        logger.info(
            "embedres: embedded {} resource(s) as {} unique payload(s), {} bytes for {} bytes of resources ({}), " +
                "accessors {}, cache {}",
            embedded.size,
            embedded.distinctBy { it.hash }.size,
            payloadBytes,
            originalBytes,
            algorithm.id,
            accessorMode.get(),
            cacheDecoded.get(),
        )
    }

    public companion object {

        internal const val NAME: String = "embedResources"

        private const val MIN_CHUNK_SIZE: Int = 1

        /** Base64 of 32 KiB of payload is 44 KiB, still below the 64 KiB limit on class file string constants. */
        private const val MAX_CHUNK_SIZE: Int = 32 * 1024
    }
}
