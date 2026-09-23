package cn.enaium.sample

/**
 * SHA-256 of every fixture file, computed from the files themselves with CPython's `hashlib`, independently of the
 * plugin and of the runtime.
 *
 * A resource travels through scanning, zlib compression, chunking, Base64 encoding, source generation, decoding and
 * inflation before it is read here: comparing its digest on every platform is what makes all of those steps
 * observable.
 */
internal val RESOURCE_HASHES: Map<String, String> = mapOf(
    "bin/blob.bin" to "97e4b5450598b8698cac9a75a4bf9354638f3c8c8bc31eb6c947721c8fba55d8",
    "data/config.json" to "c1ff9851bd3c660fb069b57aa98076b902a1ae92dccb03f1e430e79038f95f07",
    "data/notes.txt" to "f600dfd921f106667efd0270bc4a14f1efaa8ced851533ad085005fa541ad0ce",
    "empty.txt" to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    "images/logo.png" to "2f539b7b705024a48e46a61e7af2144e51e541344eb8ce130b04d4bdf8db2d7c",
    "unicode/价格\$usd.json" to "53aef92ce809a7285898b13158edc7092a04fb10d878a8cae7dd3823506dde43",
)

/** Fixtures that the scanner must skip, hidden by name or by a hidden parent directory. */
internal val SKIPPED_FILES: Map<String, String> = mapOf(
    ".hidden/secret.txt" to "60a302a199945a85192b5c082254bae077c31eb5bd489e93f7685dd56c38e424",
    "data/.gitkeep" to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
)
