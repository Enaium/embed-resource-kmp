import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.maven.publish)
}

group = "cn.enaium"
version = "1.1.1"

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
    implementation("com.github.luben:zstd-jni:1.6.0-1")

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// ===== Publishing (com.vanniktech.maven.publish) =====
mavenPublishing {
    // Central Portal; credentials and signing keys come from ~/.gradle/gradle.properties
    // (mavenCentralUsername/Password, signing.*).
    publishToMavenCentral(true)
    signAllPublications()

    coordinates("cn.enaium", "embed-resource-compressor", project.version.toString())

    pom {
        name = "embed-resource-compressor"
        description = "zlib and zstd compression of resource payloads, used at build time by the cn.enaium.embedresource Gradle plugin."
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
