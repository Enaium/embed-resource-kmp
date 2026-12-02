import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/*
 * The runtime publishes no `android` target: Android compilations consume its JVM artifact, because the Kotlin Gradle
 * plugin treats a `jvm` producer as compatible with an `androidJvm` consumer.
 *
 * This project pins that down without requiring the Android SDK: the configuration below asks for exactly the
 * attributes an Android compilation uses, and resolving it is what a real Android build would do.
 */

plugins {
    // Only applied to put the Kotlin Gradle plugin on the build script classpath.
    kotlin("jvm") version "2.4.10"
}

val androidJvmClasspath by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(KotlinPlatformType.attribute, KotlinPlatformType.androidJvm)
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
    }
}

dependencies {
    androidJvmClasspath("cn.enaium:embed-resource-runtime:1.0.1")
}

val verifyAndroidVariant by tasks.registering {
    description = "Fails unless an androidJvm consumer resolves the runtime's JVM artifact."
    val classpath = androidJvmClasspath
    val report = layout.buildDirectory.file("reports/android-variant.txt")
    inputs.files(classpath)
    outputs.file(report)
    doLast {
        val runtime = classpath.files.singleOrNull { file ->
            file.name.startsWith("embed-resource-runtime") && file.name.endsWith(".jar")
        }
        check(runtime != null) { "the runtime is not on ${classpath.files}" }
        check("-jvm-" in runtime.name) { "an Android consumer must get the JVM artifact but got ${runtime.name}" }
        report.get().asFile.apply { parentFile.mkdirs() }.writeText(runtime.path)
    }
}

tasks.named("check") {
    dependsOn(verifyAndroidVariant)
}
