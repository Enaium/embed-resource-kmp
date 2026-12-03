package cn.enaium.resources.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/**
 * Embeds the files of a resources directory into the Kotlin sources of a Kotlin Multiplatform or Kotlin/JVM project.
 *
 * ```kotlin
 * plugins {
 *     kotlin("multiplatform")
 *     id("cn.enaium.embedresource")
 * }
 *
 * embedres {
 *     packageName.set("com.example.resources")
 * }
 * ```
 *
 * The plugin adds the matching `cn.enaium:embed-resource-runtime` dependency and wires the generated sources into
 * `commonMain` for multiplatform projects and into `main` for Kotlin/JVM projects, so a build script only has to pick
 * a package name.
 */
public class EmbedResourcePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val embedres = target.extensions.create("embedres", EmbedResourceExtension::class.java)

        val embedResources = target.tasks.register(EmbedResourcesTask.NAME, EmbedResourcesTask::class.java) { task ->
            task.group = "embed resource"
            task.description = "Compresses the resources below ${embedres.sourceDirectory.get().asFile} and embeds them into Kotlin sources."
            task.sourceDirectory.set(embedres.sourceDirectory)
            task.packageName.set(embedres.packageName)
            task.objectName.set(embedres.objectName)
            task.compressionEnabled.set(embedres.compression.enabled)
            task.compressionAlgorithm.set(embedres.compression.algorithm)
            task.compressionLevel.set(embedres.compression.level)
            task.accessorMode.set(embedres.accessors)
            task.cacheDecoded.set(embedres.cacheDecoded)
            task.chunkSize.set(embedres.chunkSize)
            task.chunksPerSourceFile.set(embedres.chunksPerSourceFile)
            task.zstdUnsupportedTargets.set(emptyList())
            task.outputDirectory.set(target.layout.buildDirectory.dir(GENERATED_DIRECTORY))
        }

        val generatedSources = embedResources.flatMap { task -> task.outputDirectory }

        target.pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
            val kotlin = target.extensions.getByType(KotlinMultiplatformExtension::class.java)
            embedResources.configure { task ->
                task.zstdUnsupportedTargets.set(target.provider { unsupportedZstdTargets(kotlin) })
            }
            kotlin.sourceSets.named("commonMain") { sourceSet ->
                sourceSet.kotlin.srcDir(generatedSources)
                sourceSet.dependencies { implementation(RUNTIME_DEPENDENCY) }
            }
        }

        target.pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
            // A multiplatform project applies the Kotlin/JVM plugin for its `jvm()` target as well, and generated
            // sources must then only be added to `commonMain`.
            if (target.extensions.findByType(KotlinMultiplatformExtension::class.java) == null) {
                target.extensions.getByType(KotlinJvmProjectExtension::class.java)
                    .sourceSets
                    .named("main") { sourceSet -> sourceSet.kotlin.srcDir(generatedSources) }
                target.dependencies.add("implementation", RUNTIME_DEPENDENCY)
            }
        }
    }

    /** Targets whose runtime has no zstd decoder, see [EmbedResourceCompression.algorithm]. */
    internal fun unsupportedZstdTargets(kotlin: KotlinMultiplatformExtension): List<String> =
        kotlin.targets
            .filter { kotlinTarget ->
                when (kotlinTarget.platformType) {
                    KotlinPlatformType.wasm -> kotlinTarget.name == "wasmWasi"
                    KotlinPlatformType.native -> kotlinTarget.name.startsWith("watchos") ||
                        kotlinTarget.name == "macosX64" ||
                        kotlinTarget.name == "tvosX64"
                    else -> false
                }
            }
            .map { kotlinTarget -> kotlinTarget.name }
            .sorted()

    public companion object {

        internal const val GENERATED_DIRECTORY: String = "generated/embed-resource/kotlin"

        /** Runtime the plugin adds to the project, so that no build script has to declare it. */
        internal const val RUNTIME_DEPENDENCY: String = "cn.enaium:embed-resource-runtime:$RUNTIME_VERSION"
    }
}
