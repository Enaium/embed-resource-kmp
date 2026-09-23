package cn.enaium.example

import java.nio.file.Files

/**
 * The JVM entry point of the example: `./gradlew runJvmExample`.
 *
 * It prints what [Examples.summary] derives from the embedded resources and writes the embedded icon to a temporary
 * file, because that is what an application does with the bytes: hand them to a decoder, a file or a network call.
 */
public fun main() {
    println(Examples.summary())

    val logo = Files.createTempFile("embedded-logo", ".png")
    Files.write(logo, Branding.logo)
    println("wrote ${Branding.logoSize} bytes to $logo")
}
