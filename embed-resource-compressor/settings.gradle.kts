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

    // One Kotlin version for every build of this repository.
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

// Standalone build: publishes as cn.enaium:embed-resource-compressor, and is included by the plugin build and by the
// repository's root build.
rootProject.name = "embed-resource-compressor"
