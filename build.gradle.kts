plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    base
}

subprojects {
    group = "cn.enaium"
    version = "1.0.1"
}

// Tasks of included builds are not part of a plain `build`, so all of them are wired into `check`. (`clean` is not
// wired: a destroyer task of one build and the verification tasks of another cannot be scheduled together.)
tasks.named("check") {
    dependsOn(
        gradle.includedBuild("embed-resource-compressor").task(":check"),
        gradle.includedBuild("embed-resource-gradle-plugin").task(":check"),
        gradle.includedBuild("embed-resource-runtime").task(":check"),
    )
}
