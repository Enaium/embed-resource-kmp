# embed-resource

A Gradle plugin that embeds files into Kotlin sources, so an application ships its resources with the code instead of
reading them from a file system, a classpath or a platform bundle.

Resources are compressed at build time - zstd by default, zlib where zstd is not available - and decoded on the device
by a small Kotlin Multiplatform runtime. Identical files are embedded once, decoded bytes are cached, and the generated
code lives in `commonMain`, so the same call works on every target of a project: JVM, Android, Kotlin/Native (Apple,
Linux, Windows), Kotlin/JS and Kotlin/Wasm.

```kotlin
import cn.enaium.resources.gradle.AccessorMode

plugins {
    kotlin("multiplatform")
    id("cn.enaium.embedresource") version "1.1.1"
}

embedres {
    packageName.set("com.example.resources")
    accessors.set(AccessorMode.WITHOUT_EXTENSION)   // Resources.images.logo
}
```

The plugin adds the matching `cn.enaium:embed-resource-runtime` dependency (the version of the plugin itself) to
`commonMain` of a multiplatform project or to `implementation` of a Kotlin/JVM project, and wires the generated
sources, so no build script has to declare either.

```kotlin
// Anything below src/commonMain/resources is embedded, with `/` separated paths relative to that directory.
val icon: ByteArray = Resources.images.logo          // generated accessor for images/logo.png
val config = Resources.readText("config/app.properties")
val icon = Resources.readBytes("images/logo.png")

if (Resources.exists("i18n/de.txt")) {
    val german = Resources.readText("i18n/de.txt")
}

Resources.paths.forEach(::println)
```

## Status

Published: **1.1.1**, which adds zstd decoding on macOS x64 to the 1.1.0 features: resource deduplication,
decoded-resource caching, type-safe accessors and zstd compression.

* Gradle Plugin Portal: `id("cn.enaium.embedresource") version "1.1.1"`
* Maven Central: `cn.enaium:embed-resource-gradle-plugin`, `cn.enaium:embed-resource-runtime` and
  `cn.enaium:embed-resource-compressor`

The samples in this repository build the plugin and the runtime from source through Gradle composite builds, so they
always exercise the code under review rather than the released artifacts.

## How it works

```
resources/                    build time                           run time
├── config/app.properties     scan, hash, deduplicate              lookup path, cache
├── i18n/en.txt          ───► zstd compress, keep the smaller ───► Base64 decode
└── images/logo.png           Base64 into Kotlin string constants   inflate (if compressed)
                              generate facade, accessors, data     size and checksum verified
```

* **Compression is per file and optional.** A payload is stored as it is whenever the compressor does not make it
  smaller, so PNG, JPEG or ZIP files never pay for a frame they cannot win back. zstd is the default; zlib is the
  alternative and the only option on targets zstd does not cover. `compression { enabled.set(false) }` turns
  compression off entirely.
* **Identical content is embedded once.** Resources are hashed with SHA-256 and files with the same bytes share one
  payload, one `EmbeddedResource` and one decoded cache entry.
* **Payloads become Base64 string constants, not `byteArrayOf(...)`.** A `byteArrayOf` call with tens of thousands of
  arguments is orders of magnitude slower to parse and compile, and a class file cannot hold a string constant larger
  than 64 KiB. Payloads are therefore split into chunks (16 KiB by default) and chunks are grouped into source files
  (32 per file by default).
* **Decoding happens on first read and is cached.** `readBytes` and `readText` decode on first use and keep the bytes
  when `cacheDecoded` is on (the default), so later reads cost a copy instead of another frame decode. Every read hands
  out a fresh array, so mutating it never corrupts the cache. Corrupt or truncated data fails with
  `IllegalStateException` instead of returning wrong bytes: the decoded size and the frame checksum are verified.
* **The plugin declares the runtime.** The runtime artifact is versioned together with the plugin, so the plugin adds
  it to the project itself; declaring a newer version explicitly is enough to override it.
* **The runtime needs one dependency.** zstd is decoded by
  [cn.enaium.zstd:zstd-kmp](https://github.com/Enaium/zstd-kmp), which publishes JVM, Android, Linux, Windows,
  macOS arm64/x64, iOS, tvOS arm64/simulator, Kotlin/JS and Kotlin/Wasm artifacts. zlib uses `java.util.zip.Inflater` on
  the JVM and a pure Kotlin inflater (`puff`-style, RFC 1950/1951) everywhere else.

## DSL

Everything is configured through the `embedres` extension:

| Property | Default | Meaning |
|---|---|---|
| `sourceDirectory` | `src/commonMain/resources` | Directory that is scanned. The build fails when it does not exist. |
| `packageName` | *required* | Package of the generated facade. |
| `objectName` | `Resources` | Name of the generated facade object. |
| `compression.enabled` | `true` | Whether compressible payloads are compressed. |
| `compression.algorithm` | `ZSTD` | `ZSTD` or `ZLIB`; zstd needs targets `zstd-kmp` supports, the build fails otherwise. |
| `compression.level` | algorithm default | `1`..`22` for zstd (`3`), `0`..`9` for zlib (`6`). |
| `accessors` | `NONE` | `NONE`, `WITHOUT_EXTENSION` (`Resources.images.logo`) or `WITH_EXTENSION` (`Resources.images.logo.png`). |
| `cacheDecoded` | `true` | Whether the runtime keeps decoded resources in memory. |
| `chunkSize` | `16384` | Payload bytes per generated string constant, `1` to `32768`. |
| `chunksPerSourceFile` | `32` | Chunks per generated data source file. |

Scanning rules: every regular file below `sourceDirectory` is embedded; files or directories whose name starts with `.`
are skipped; resource paths always use `/` as separator and are sorted in natural order.

## Generated code

```
build/generated/embed-resource/kotlin/com/example/resources/
├── Resources.kt        the facade
└── ResourcesData0.kt   internal Base64 payload constants, one object per group of chunks
```

The facade is added to `commonMain` of a Kotlin Multiplatform project and to `main` of a Kotlin/JVM project, so no
source set wiring is needed:

| Member | Behaviour |
|---|---|
| `paths: List<String>` | Every embedded resource, sorted. |
| `exists(path: String): Boolean` | Never throws, never decodes. |
| `readBytes(path: String): ByteArray?` | `null` when nothing is embedded at `path`. |
| `readText(path: String): String?` | Same, decoded as UTF-8. |

With `accessors` enabled, every directory becomes a nested object and every resource a `ByteArray` property:

```kotlin
val logo: ByteArray = Resources.images.logo            // WITHOUT_EXTENSION, from images/logo.png
val icon: ByteArray = Resources.images.logo.png        // WITH_EXTENSION, same resource
```

`WITH_EXTENSION` splits file names on `.`, so `config/app.min.json` is `Resources.config.app.min.json`. Accessors that
would collide - `logo.png` and `logo.jpg` without the extension - fail the build with a message naming both files.

## Platform support

| Target | zlib | zstd | Tested here |
|---|---|---|---|
| JVM, Android | `java.util.zip.Inflater` | `zstd-kmp` | `jvmTest` |
| macOS arm64/x64, iOS, tvOS arm64/simulator | pure Kotlin inflater | `zstd-kmp` | `macosArm64Test` + `macosX64Test`, the others compiled |
| Linux x64 / arm64, Windows x64 | pure Kotlin inflater | `zstd-kmp` | compiled here, tested on their own hosts |
| Kotlin/JS, Kotlin/Wasm (JS) | pure Kotlin inflater | `zstd-kmp`, npm init required | compiled here, tests run without zstd |
| tvOS x64, watchOS, Kotlin/Wasm (WASI) | pure Kotlin inflater | - | compiled only |

On Kotlin/JS and Kotlin/Wasm `zstd-kmp` drives an Emscripten build of zstd through its npm package. The host has to
load that package and initialize it before the application starts:

```html
<script type="module">
    import { initZstdKmp } from '@enaium/zstd-kmp';
    await initZstdKmp();
    await import('./my-kotlin-app.mjs');
</script>
```

The JVM artifacts of `zstd-kmp` are compiled for Java 21, so JVM consumers that pin the Java runtime version have to
pin 21 or newer.

tvOS x64, watchOS and Kotlin/Wasm (WASI) have no zstd decoder yet, because
[cn.enaium.zstd:zstd-kmp](https://github.com/Enaium/zstd-kmp) publishes no artifacts for them: the plugin fails the
build with a hint to use `compression.algorithm ZLIB` when a project with such a target asks for zstd.

Android has no target of its own: an `androidJvm` compilation consumes the JVM artifact, which is what
`integration-tests/android-consumer` asserts. Test tasks of native targets other than the host's and `macosX64` are
disabled in this repository; they need their own machine, a booted simulator or a device. `macosX64` runs through
Rosetta on Apple Silicon.

## Repository layout

```
embed-resource-compressor/      zlib compression, used at build time only
embed-resource-gradle-plugin/   the plugin: DSL, scanning, code generation, source set and dependency wiring
embed-resource-runtime/         the Kotlin Multiplatform runtime that decodes embedded payloads
example/                        Kotlin Multiplatform sample with usage examples
integration-tests/
├── simple-multiplatform/       multiplatform consumer, hash verification on every target
├── kotlin-jvm/                 plain Kotlin/JVM consumer
└── android-consumer/           asserts that an androidJvm compilation resolves the JVM artifact
```

The three modules are builds of their own, included by the root build: they publish separately, build standalone, and
`example` — the only subproject — applies the plugin by id exactly like a published plugin would.

## Building

Requires JDK 17 or newer; the Gradle wrapper is the only other prerequisite.

```bash
./gradlew build                       # compressor, plugin, runtime and example
./gradlew :example:jvmRun             # runs the example on the JVM
./gradlew :example:check              # runs the example's tests on jvm, macosArm64, jsNode, wasmJsNode

cd embed-resource-gradle-plugin && ../gradlew build   # every module is also a standalone build
cd integration-tests/simple-multiplatform && ../../gradlew check
cd integration-tests/kotlin-jvm && ../../gradlew check
cd integration-tests/android-consumer && ../../gradlew check
```

`embedResources` is a cacheable task with fully declared inputs and outputs, so up-to-date checks, the configuration
cache and the build cache all work:

```bash
./gradlew --configuration-cache jvmTest   # reuses the cached configuration on the second run
./gradlew --build-cache clean jvmTest     # :embedResources and :compileKotlinJvm come FROM-CACHE
```

## Releasing

Each module publishes with [com.vanniktech.maven.publish](https://github.com/vanniktech/gradle-maven-publish-plugin)
to the Central Portal, and the plugin additionally publishes to the Gradle Plugin Portal:

```bash
cd embed-resource-compressor && ../gradlew publishToMavenCentral
cd embed-resource-runtime && ../gradlew publishToMavenCentral
cd embed-resource-gradle-plugin && ../gradlew publishToMavenCentral publishPlugins
```

The order matters: the plugin's POM depends on the compressor, and the Plugin Portal resolves the plugin's
dependencies from Maven Central.

Credentials and signing keys live in `~/.gradle/gradle.properties`: `mavenCentralUsername`/`mavenCentralPassword` for
the Central Portal, `signing.keyId`/`signing.password`/`signing.secretKeyRingFile` for the signatures, and
`gradle.publish.key`/`gradle.publish.secret` for the Gradle Plugin Portal. The plugin declares its
`configurationCache` compatibility through `org.gradle.plugin.compatibility`.

## Not implemented yet

* A platform `zlib` fast path for Kotlin/Native (the pure Kotlin inflater is used instead).
* zstd on tvOS x64, watchOS and Kotlin/Wasm (WASI), which `cn.enaium.zstd:zstd-kmp` publishes no artifacts for;
  those targets fall back to zlib.

## License

MIT, see [LICENSE](LICENSE).
