package cn.enaium.resources

import java.util.zip.DataFormatException
import java.util.zip.Inflater

/** Uses the zlib that ships with the JDK, which Android exposes as well. */
internal actual fun inflateZlib(data: ByteArray, size: Int): ByteArray {
    val inflater = Inflater()
    try {
        inflater.setInput(data)
        val bytes = ByteArray(size)
        val scratch = ByteArray(1)
        var offset = 0

        // `inflate` cannot make progress without output space, so a zero sized resource is decoded into a scratch
        // byte and everything beyond the expected size is an error: the header and the Adler-32 trailer are verified
        // either way.
        while (!inflater.finished()) {
            val written = if (offset < size) {
                inflater.inflate(bytes, offset, size - offset)
            } else {
                if (inflater.inflate(scratch, 0, 1) != 0) invalidEmbeddedResource("expected $size bytes but the stream holds more")
                0
            }
            if (written == 0 && !inflater.finished() && (inflater.needsInput() || inflater.needsDictionary())) {
                invalidEmbeddedResource("expected $size bytes but the stream holds less")
            }
            offset += written
        }
        return bytes
    } catch (exception: DataFormatException) {
        invalidEmbeddedResource(exception.message ?: "malformed zlib stream")
    } finally {
        inflater.end()
    }
}
