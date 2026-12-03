import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.maven.publish)
}

group = "cn.enaium"
version = "1.1.1"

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

        // cn.enaium.zstd:zstd-kmp publishes jvm, android, linux, mingw, macosArm64/macosX64,
        // iosArm64/iosX64/iosSimulatorArm64, tvosArm64/tvosSimulatorArm64, js and wasmJs variants, so the dependency
        // lives in a source set that only those targets depend on.
        val zstdMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs.zstd.kmp)
            }
        }
        jvmMain.get().dependsOn(zstdMain)
        linuxMain.get().dependsOn(zstdMain)
        mingwMain.get().dependsOn(zstdMain)
        macosArm64Main.get().dependsOn(zstdMain)
        macosX64Main.get().dependsOn(zstdMain)
        iosMain.get().dependsOn(zstdMain)
        tvosArm64Main.get().dependsOn(zstdMain)
        tvosSimulatorArm64Main.get().dependsOn(zstdMain)
        jsMain.get().dependsOn(zstdMain)
        wasmJsMain.get().dependsOn(zstdMain)

        // The remaining targets report a clear error instead of failing dependency resolution.
        val zstdUnsupportedMain by creating {
            dependsOn(commonMain.get())
        }
        tvosX64Main.get().dependsOn(zstdUnsupportedMain)
        watchosMain.get().dependsOn(zstdUnsupportedMain)
        wasmWasiMain.get().dependsOn(zstdUnsupportedMain)

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        // zstd round trips only exist on the targets that have a decoder.
        val zstdTest by creating {
            dependsOn(commonTest.get())
        }
        jvmTest.get().dependsOn(zstdTest)
        macosArm64Test.get().dependsOn(zstdTest)
        macosX64Test.get().dependsOn(zstdTest)
    }
}

// Test binaries of the other native targets need their own machine, a booted simulator or a device: this build runs
// the tests of the host target and of macosX64 (through Rosetta on Apple Silicon), every other target is compiled and
// linked in its own environment.
tasks.withType<KotlinNativeTest>().configureEach {
    when (name) {
        "macosArm64Test", "macosX64Test" -> enabled = true
        else -> enabled = false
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
