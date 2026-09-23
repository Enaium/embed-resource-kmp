package cn.enaium.example

import cn.enaium.example.resources.Resources

/**
 * `config/app.properties` loaded from the embedded resources.
 *
 * Reading is cheap enough to happen on first use, but a `val` outside a function, or a lazy holder, caches the parse
 * for the lifetime of the process.
 */
public class AppConfig private constructor(private val entries: Map<String, String>) {

    public val name: String get() = value("name")

    public val version: String get() = value("version")

    public val maxCacheMegabytes: Int get() = value("maxCacheMb").toInt()

    public val greetingEnabled: Boolean get() = value("feature.greeting").toBoolean()

    private fun value(key: String): String = entries[key] ?: error("$CONFIG_PATH has no entry for '$key'")

    public companion object {

        private const val CONFIG_PATH = "config/app.properties"

        /** Loads the configuration, failing loudly when the resource is missing or malformed. */
        public fun load(): AppConfig {
            val text = Resources.readText(CONFIG_PATH)
            requireNotNull(text) { "$CONFIG_PATH is not embedded" }
            return AppConfig(parse(text))
        }

        private fun parse(text: String): Map<String, String> = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .associate { line ->
                val separator = line.indexOf('=')
                check(separator > 0) { "'$line' is not a key=value entry" }
                line.substring(0, separator).trim() to line.substring(separator + 1).trim()
            }
    }
}
