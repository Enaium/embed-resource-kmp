package cn.enaium.example

import cn.enaium.example.resources.Resources

/**
 * A binary resource, read through the generated type-safe accessor.
 *
 * The accessor decodes on first use and, with the default `cacheDecoded`, keeps the bytes: reading the icon again
 * costs a copy instead of another zstd frame decode.
 */
public object Branding {

    /** `true` when the icon is part of the binary. */
    public val isEmbedded: Boolean get() = Resources.exists("images/logo.png")

    /** The icon bytes, for example to show them or to write them to disk. */
    public val logo: ByteArray get() = Resources.images.logo

    public val logoSize: Int get() = logo.size
}
