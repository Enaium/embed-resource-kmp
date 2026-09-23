import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.10"
    id("cn.enaium.embedresource")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    testImplementation(kotlin("test"))
}

embedres {
    // A Kotlin/JVM project keeps its resources where the Java conventions expect them: the plugin adds the generated
    // sources to `main` instead of `commonMain`.
    sourceDirectory.set(layout.projectDirectory.dir("src/main/resources"))
    packageName.set("cn.enaium.sample.jvm.resources")
}

tasks.test {
    useJUnitPlatform()
}
