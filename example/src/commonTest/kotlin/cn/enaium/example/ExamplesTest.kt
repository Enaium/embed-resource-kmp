package cn.enaium.example

import cn.enaium.example.resources.Resources
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs the example code on every target the project is built for. */
class ExamplesTest {

    @Test
    fun listsTheEmbeddedResources() {
        assertEquals(
            listOf(
                "config/app.properties",
                "i18n/en.txt",
                "i18n/zh.txt",
                "images/logo-copy.png",
                "images/logo.png",
                "text/about.txt",
            ),
            Examples.paths(),
        )
    }

    @Test
    fun readsResourcesThroughTypeSafeAccessors() {
        assertEquals(Resources.readText("text/about.txt"), Resources.text.about.decodeToString())
        assertEquals(Resources.readText("config/app.properties"), Resources.config.app.decodeToString())
        assertEquals(Resources.readText("i18n/en.txt"), Resources.i18n.en.decodeToString())
    }

    @Test
    fun identicalResourcesShareOnePayload() {
        assertContentEquals(Resources.images.logo, Resources.images.`logo-copy`)
        assertEquals(Resources.readBytes("images/logo.png")!!.size, Resources.readBytes("images/logo-copy.png")!!.size)
    }

    @Test
    fun loadsTheConfiguration() {
        val config = AppConfig.load()

        assertEquals("Embedded Resources Example", config.name)
        assertEquals("1.0.0", config.version)
        assertEquals(32, config.maxCacheMegabytes)
        assertTrue(config.greetingEnabled)
    }

    @Test
    fun discoversLocalesFromTheResourcePaths() {
        assertEquals(listOf("en", "zh"), Messages.locales)
    }

    @Test
    fun translatesAndFallsBackToEnglish() {
        assertEquals("Hello from an embedded resource!", Messages.greeting("en"))
        assertEquals("你好，来自内嵌资源！", Messages.greeting("zh"))
        assertEquals("Hello from an embedded resource!", Messages.greeting("de"))
        assertEquals("Hello from an embedded resource!", Messages.greeting("zh-CN"))
    }

    @Test
    fun readsBinaryResources() {
        assertTrue(Branding.isEmbedded)
        assertEquals(1500, Branding.logoSize)
        assertContentEquals(Resources.images.logo, Branding.logo)
    }

    @Test
    fun readsTextResources() {
        assertTrue(Examples.text("text/about.txt")!!.startsWith("This file is not packaged"))
    }

    @Test
    fun reportsMissingResourcesWithoutFailing() {
        assertFalse(Examples.exists("does/not/exist.txt"))
        assertNull(Examples.text("does/not/exist.txt"))
        assertNull(Examples.bytes("does/not/exist.txt"))
    }

    @Test
    fun summarizesEveryValueOnEveryPlatform() {
        val summary = Examples.summary()

        assertTrue(summary.contains("platform      : $platformName"))
        assertTrue(summary.contains("resources     : 6"))
        assertTrue(summary.contains("zh            : 你好，来自内嵌资源！"))
        assertTrue(summary.contains("missing       : null"))
    }
}
