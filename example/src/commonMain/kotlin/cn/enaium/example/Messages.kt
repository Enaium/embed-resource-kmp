package cn.enaium.example

import cn.enaium.example.resources.Resources

/**
 * Translations stored as one file per locale.
 *
 * The available locales come from the resource paths, so adding `i18n/de.txt` to the resources directory is all it
 * takes to support German: no registry, no build script change.
 */
public object Messages {

    private const val DIRECTORY = "i18n/"
    private const val FALLBACK_LOCALE = "en"

    /** Locales found in the embedded resources, sorted, for example `[en, zh]`. */
    public val locales: List<String> = Resources.paths
        .filter { it.startsWith(DIRECTORY) && it.endsWith(".txt") }
        .map { it.removePrefix(DIRECTORY).removeSuffix(".txt") }

    /** The `greeting` of [locale], falling back to [FALLBACK_LOCALE] when the locale is not embedded. */
    public fun greeting(locale: String): String = entry(locale, "greeting")

    /** A single `key=value` entry of [locale]. */
    public fun entry(locale: String, key: String): String {
        val text = Resources.readText("$DIRECTORY$locale.txt") ?: Resources.readText("$DIRECTORY$FALLBACK_LOCALE.txt")
        requireNotNull(text) { "no translations are embedded" }
        return text.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=')
            ?.trim()
            ?: error("$locale has no '$key' entry")
    }
}
