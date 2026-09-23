package cn.enaium.resources.gradle

/** Validation of the DSL values that end up as Kotlin identifiers in the generated sources. */
internal object Names {

    private val IDENTIFIER = Regex("[A-Za-z_][A-Za-z0-9_]*")

    private val KEYWORDS = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in", "interface", "is", "null",
        "object", "package", "return", "super", "this", "throw", "true", "try", "typealias", "typeof", "val", "var",
        "when", "while",
    )

    fun packageName(value: String): String {
        require(value.isNotBlank()) { "embedres.packageName must be set, for example 'com.example.resources'" }
        val invalid = value.split('.').firstOrNull { !IDENTIFIER.matches(it) || it in KEYWORDS }
        require(invalid == null) {
            "embedres.packageName '$value' is not a valid Kotlin package name: '$invalid' is not an identifier"
        }
        return value
    }

    fun objectName(value: String): String {
        require(IDENTIFIER.matches(value) && value !in KEYWORDS) {
            "embedres.objectName '$value' is not a valid Kotlin identifier"
        }
        return value
    }
}
