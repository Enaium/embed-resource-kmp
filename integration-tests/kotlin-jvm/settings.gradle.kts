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

// The plugin is applied by id and adds the runtime dependency, which the second build substitutes.
includeBuild("../../embed-resource-gradle-plugin")
includeBuild("../../embed-resource-runtime")

rootProject.name = "kotlin-jvm"
