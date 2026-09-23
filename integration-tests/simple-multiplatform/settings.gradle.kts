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

// Builds the plugin and the runtime from this repository, so the sample consumes exactly the sources under review:
// the plugin is applied by id and adds the runtime dependency, which the second build substitutes.
includeBuild("../../embed-resource-gradle-plugin")
includeBuild("../../embed-resource-runtime")

rootProject.name = "simple-multiplatform"
