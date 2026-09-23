package cn.enaium.resources.gradle

import java.nio.file.Files
import java.nio.file.Path

/** A file below the resources directory, with its resource path normalised to `/` separators. */
internal class ScannedResource(
    val path: String,
    val file: Path,
)

/** Lists the resources to embed. */
internal object ResourceScanner {

    /**
     * Returns every regular file below [root], sorted by resource path.
     *
     * Files or directories whose name starts with `.` are skipped: on every platform those hold tool state
     * (`.DS_Store`, `.gitkeep`, editor backups) rather than resources. Symlinks to files are followed, which is what
     * `Files.isRegularFile` reports, and the file content is what a build would otherwise read.
     */
    fun scan(root: Path): List<ScannedResource> {
        val resources = mutableListOf<ScannedResource>()
        Files.walk(root).use { paths ->
            for (path in paths) {
                if (!Files.isRegularFile(path)) continue
                val relative = root.relativize(path)
                val segments = mutableListOf<String>()
                var visible = true
                for (segment in relative) {
                    val name = segment.toString()
                    if (name.startsWith(".")) visible = false
                    segments += name
                }
                if (!visible) continue
                resources += ScannedResource(segments.joinToString("/"), path)
            }
        }
        resources.sortBy { it.path }
        for (index in 1 until resources.size) {
            check(resources[index].path != resources[index - 1].path) {
                "the resources directory contains more than one file for the resource path '${resources[index].path}'"
            }
        }
        return resources
    }
}
