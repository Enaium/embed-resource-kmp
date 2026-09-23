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

// Standalone build: publishes as cn.enaium:embed-resource-runtime, which is the artifact the plugin adds to consuming
// builds and which the repository's root build substitutes with this project.
rootProject.name = "embed-resource-runtime"
