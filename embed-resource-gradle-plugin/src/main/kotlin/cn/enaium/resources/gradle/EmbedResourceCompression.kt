package cn.enaium.resources.gradle

import cn.enaium.resources.compressor.ZlibCompressor
import javax.inject.Inject
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property

/** Compression settings of [EmbedResourceExtension]. */
public abstract class EmbedResourceCompression @Inject constructor(objects: ObjectFactory) {

    /**
     * Whether compressible resources are zlib compressed.
     *
     * Resources that would not get smaller are stored as they are either way, so disabling compression only trades
     * binary size for build time. Defaults to `true`.
     */
    public val enabled: Property<Boolean> = objects.property(Boolean::class.java).convention(true)

    /**
     * zlib level, `0` (store) to `9` (best). Defaults to [ZlibCompressor.DEFAULT_LEVEL].
     */
    public val level: Property<Int> = objects.property(Int::class.java).convention(ZlibCompressor.DEFAULT_LEVEL)
}
