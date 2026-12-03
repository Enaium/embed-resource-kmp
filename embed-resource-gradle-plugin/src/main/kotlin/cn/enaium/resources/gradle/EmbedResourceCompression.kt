package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.CompressionAlgorithm
import cn.enaium.resources.compressor.Compressors
import javax.inject.Inject
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property

/** Compression settings of [EmbedResourceExtension]. */
public abstract class EmbedResourceCompression @Inject constructor(objects: ObjectFactory) {

    /**
     * Whether compressible resources are compressed.
     *
     * Resources that would not get smaller are stored as they are either way, so disabling compression only trades
     * binary size for build time. Defaults to `true`.
     */
    public val enabled: Property<Boolean> = objects.property(Boolean::class.java).convention(true)

    /**
     * Compression format. Defaults to [CompressionAlgorithm.ZSTD].
     *
     * zstd is decoded by [cn.enaium.zstd:zstd-kmp](https://github.com/Enaium/zstd-kmp), which publishes JVM,
     * Android, Linux, Windows, macOS arm64, iOS, tvOS arm64/simulator, Kotlin/JS and Kotlin/Wasm (JS) artifacts; on
     * Kotlin/JS and Kotlin/Wasm the host has to load and initialize the `@enaium/zstd-kmp` npm package before the
     * application starts. macOS x64, tvOS x64, watchOS and Kotlin/Wasm (WASI) have no decoder: the build fails with a
     * hint to use [CompressionAlgorithm.ZLIB] when such a target is present.
     */
    public val algorithm: Property<CompressionAlgorithm> = objects.property(CompressionAlgorithm::class.java)
        .convention(CompressionAlgorithm.ZSTD)

    /**
     * Compression level, `0`..`9` for [CompressionAlgorithm.ZLIB] and `1`..`22` for [CompressionAlgorithm.ZSTD].
     *
     * Defaults to the default level of [algorithm], so switching the algorithm is enough to get its usual level.
     */
    public val level: Property<Int> = objects.property(Int::class.java)
        .convention(algorithm.map { it.defaultLevel })

    internal fun compressor(): cn.enaium.resources.compressor.Compressor? =
        if (enabled.get()) Compressors.of(algorithm.get(), level.get()) else null
}
