import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    kotlin("multiplatform") version "2.4.10"
    id("cn.enaium.embedresource")
}

kotlin {
    jvm()
    macosArm64()
    js {
        nodejs()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

embedres {
    packageName.set("cn.enaium.sample.resources")

    // Small chunks keep the fixture files small while still exercising several data files and chunks per resource;
    // the plugin defaults are covered by its own unit tests.
    chunkSize.set(4096)
    chunksPerSourceFile.set(2)
}
