pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

// The runtime is the artifact an Android compilation has to resolve.
includeBuild("../../embed-resource-runtime")

rootProject.name = "android-consumer"
