import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.maven.publish)
}

group = "cn.enaium"
version = "1.0.0"

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    js {
        nodejs()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmWasi {
        nodejs()
    }

    linuxX64()
    linuxArm64()
    mingwX64()

    macosX64()
    macosArm64()

    iosX64()
    iosArm64()
    iosSimulatorArm64()

    tvosX64()
    tvosArm64()
    tvosSimulatorArm64()

    watchosX64()
    watchosArm64()
    watchosSimulatorArm64()
    watchosDeviceArm64()

    applyDefaultHierarchyTemplate()

    sourceSets {
        val nonJvmMain by creating {
            dependsOn(commonMain.get())
        }
        nativeMain.get().dependsOn(nonJvmMain)
        jsMain.get().dependsOn(nonJvmMain)
        wasmJsMain.get().dependsOn(nonJvmMain)
        wasmWasiMain.get().dependsOn(nonJvmMain)

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Test binaries of the other native targets need their own machine, a booted simulator or a device: this build only
// runs the tests of the host target, every other target is compiled and linked in its own environment.
tasks.withType<KotlinNativeTest>().configureEach {
    if (name != "macosArm64Test") {
        enabled = false
    }
}

// ===== Publishing (com.vanniktech.maven.publish) =====
mavenPublishing {
    // Central Portal; credentials and signing keys come from ~/.gradle/gradle.properties
    // (mavenCentralUsername/Password, signing.*).
    publishToMavenCentral(true)
    signAllPublications()

    coordinates("cn.enaium", "embed-resource-runtime", project.version.toString())

    pom {
        name = "embed-resource-runtime"
        description = "Runtime that decodes resource payloads embedded by the cn.enaium.embedresource Gradle plugin, on every Kotlin target."
        url = "https://github.com/Enaium/embed-resource-kmp"
        licenses {
            license {
                name = "MIT License"
                url = "https://spdx.org/licenses/MIT.html"
            }
        }
        developers {
            developer {
                id = "enaium"
                name = "Enaium"
                url = "https://github.com/Enaium"
            }
        }
        scm {
            url = "https://github.com/Enaium/embed-resource-kmp"
            connection = "scm:git:git@github.com:Enaium/embed-resource-kmp.git"
            developerConnection = "scm:git:git@github.com:Enaium/embed-resource-kmp.git"
        }
    }
}
