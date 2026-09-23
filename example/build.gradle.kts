import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest

plugins {
    kotlin("multiplatform")
    id("cn.enaium.embedresource")
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        // `./gradlew :example:jvmRun` runs the example on the JVM.
        mainRun {
            mainClass.set("cn.enaium.example.MainKt")
        }
    }

    js {
        nodejs()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
    }

    macosArm64()
    linuxX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

embedres {
    // Resources are read from src/commonMain/resources by default; only the package has to be chosen.
    // The plugin adds cn.enaium:embed-resource-runtime, which the repository's composite substitutes with the runtime
    // project: a project outside this repository depends on the plugin and the runtime from a repository instead.
    packageName.set("cn.enaium.example.resources")

    compression {
        enabled.set(true)
        level.set(9)
    }
}

// Only the host's native target can run its tests here; the others need their own machine or a device.
tasks.withType<KotlinNativeTest>().configureEach {
    if (name != "macosArm64Test") {
        enabled = false
    }
}
