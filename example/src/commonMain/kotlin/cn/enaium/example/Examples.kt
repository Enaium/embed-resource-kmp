package cn.enaium.example

import cn.enaium.example.resources.Resources

/**
 * The whole API of the generated facade, one function per use case.
 *
 * The plugin writes the facade into the configured package (`cn.enaium.example.resources` here) under the configured
 * name (`Resources` by default, `embedres { objectName.set("AppResources") }` renames it). It is generated into
 * `commonMain`, so the same calls work on every target of the project.
 */
public object Examples {

    /** `paths` lists every embedded resource: `/` separated, relative to the resources directory, sorted. */
    public fun paths(): List<String> = Resources.paths

    /** `exists` answers without throwing and without decoding anything. */
    public fun exists(path: String): Boolean = Resources.exists(path)

    /** `readText` decodes an UTF-8 resource, or returns `null` when nothing is embedded at [path]. */
    public fun text(path: String): String? = Resources.readText(path)

    /** `readBytes` returns the resource bytes, or `null` when nothing is embedded at [path]. */
    public fun bytes(path: String): ByteArray? = Resources.readBytes(path)

    /** Everything the example derives from its embedded resources. */
    public fun summary(): String {
        val config = AppConfig.load()
        return buildString {
            appendLine("platform      : $platformName")
            appendLine("resources     : ${paths().size}")
            for (path in paths()) {
                appendLine("                ${path.padEnd(22)} ${bytes(path)?.size} bytes")
            }
            appendLine("app           : ${config.name} ${config.version}")
            appendLine("greeting flag : ${config.greetingEnabled}")
            appendLine("cache limit   : ${config.maxCacheMegabytes} MB")
            appendLine("locales       : ${Messages.locales.joinToString()}")
            appendLine("en            : ${Messages.greeting("en")}")
            appendLine("zh            : ${Messages.greeting("zh")}")
            appendLine("de (fallback) : ${Messages.greeting("de")}")
            appendLine("logo          : ${Branding.logoSize} bytes, first byte 0x${hex(Branding.logo.first())}")
            appendLine("missing       : ${text("does/not/exist.txt")}")
        }
    }

    private fun hex(byte: Byte): String = (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
}
