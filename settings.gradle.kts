pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "embed-resource"

// The example applies the plugin by id and depends on nothing else: the plugin adds the runtime dependency, which
// this composite substitutes with the runtime build below.
include(":example")

includeBuild("embed-resource-compressor")
includeBuild("embed-resource-gradle-plugin")
includeBuild("embed-resource-runtime")
