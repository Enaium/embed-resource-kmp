import cn.enaium.resources.gradle.AccessorMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.10"
    id("cn.enaium.embedresource")
}

kotlin {
    compilerOptions {
        // cn.enaium.zstd:zstd-kmp publishes its JNI artifacts for Java 21, so a consumer that pins the Java runtime
        // version has to pin 21 or newer.
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    testImplementation(kotlin("test"))
}

embedres {
    // A Kotlin/JVM project keeps its resources where the Java conventions expect them: the plugin adds the generated
    // sources to `main` instead of `commonMain`.
    sourceDirectory.set(layout.projectDirectory.dir("src/main/resources"))
    packageName.set("cn.enaium.sample.jvm.resources")

    // Resources.messages.hello.txt reads messages/hello.txt.
    accessors.set(AccessorMode.WITH_EXTENSION)
}

tasks.test {
    useJUnitPlatform()
}
