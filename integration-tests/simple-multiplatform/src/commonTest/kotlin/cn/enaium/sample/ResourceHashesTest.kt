package cn.enaium.sample

import cn.enaium.sample.resources.Resources
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Known answers of the test-only SHA-256 used to verify embedded resources, including the block and padding
 * boundaries that a naive implementation gets wrong.
 */
class Sha256Test {

    @Test
    fun matchesKnownDigests() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.hex(ByteArray(0)),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.hex("abc".encodeToByteArray()),
        )
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            Sha256.hex("hello".encodeToByteArray()),
        )
        assertEquals(
            "9f4390f8d30c2dd92ec9f095b65e2b9ae9b0a925a5258e241c9f1e910f734318",
            Sha256.hex("a".repeat(55).encodeToByteArray()),
        )
        assertEquals(
            "b35439a4ac6f0948b6d6f9e3c6af0f5f590ce20f1bde7090ef7970686ec6738a",
            Sha256.hex("a".repeat(56).encodeToByteArray()),
        )
        assertEquals(
            "41edece42d63e8d9bf515a9ba6932e1c20cbc9f5a5d134645adb5db1b9737ea3",
            Sha256.hex("a".repeat(1000).encodeToByteArray()),
        )
        assertEquals(
            "07c52c58fd8f41bfce76324cae8baf37967ff91f7a6473162e56f3c32c206d45",
            Sha256.hex("资源随代码发布 🚀".encodeToByteArray()),
        )
    }
}

/**
 * Verifies every embedded resource against the digest of the file it was generated from.
 */
class ResourceHashesTest {

    @Test
    fun matchesTheDigestsOfTheSourceFiles() {
        for ((path, digest) in RESOURCE_HASHES) {
            val bytes = Resources.readBytes(path)
            checkNotNull(bytes) { "$path is not embedded" }
            assertEquals(digest, Sha256.hex(bytes), path)
        }
    }

    @Test
    fun embedsExactlyTheVisibleFiles() {
        assertEquals(RESOURCE_HASHES.keys.sorted(), Resources.paths)
    }
}
