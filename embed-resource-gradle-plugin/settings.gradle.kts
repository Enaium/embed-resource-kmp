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

    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

// The compressor is a build of its own, so this build works standalone as well as inside the repository's composite.
includeBuild("../embed-resource-compressor")

// Standalone build: publishes as cn.enaium:embed-resource-gradle-plugin with the plugin id cn.enaium.embedresource.
rootProject.name = "embed-resource-gradle-plugin"
