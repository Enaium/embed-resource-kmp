package cn.enaium.example

import cn.enaium.example.resources.Resources

/**
 * A binary resource, read with `readBytes`.
 *
 * `readBytes` decodes and decompresses on every call and hands out a fresh array, so the caller owns the result and
 * can hand it to a decoder, a file or a network call without touching the embedded data.
 */
public object Branding {

    private const val LOGO_PATH = "images/logo.png"

    /** `true` when the icon is part of the binary. */
    public val isEmbedded: Boolean get() = Resources.exists(LOGO_PATH)

    /** The icon bytes, for example to show them or to write them to disk. */
    public val logo: ByteArray get() = requireNotNull(Resources.readBytes(LOGO_PATH)) { "$LOGO_PATH is not embedded" }

    public val logoSize: Int get() = logo.size
}
