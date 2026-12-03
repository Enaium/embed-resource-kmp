import cn.enaium.resources.compressor.CompressionAlgorithm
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

    compression {
        // js and wasmJs decode zstd through an npm package that the host has to initialize, which a Node test run
        // does not do, so this sample keeps zlib and runs its tests unattended.
        algorithm.set(CompressionAlgorithm.ZLIB)
    }

    // Small chunks keep the fixture files small while still exercising several data files and chunks per resource;
    // the plugin defaults are covered by its own unit tests.
    chunkSize.set(4096)
    chunksPerSourceFile.set(2)
}
