package com.syyily.app.domain.rules

/**
 * Minimal JSON reader and writer for rule export files. Kept in-house so the codec runs on plain
 * JVM unit tests without adding a dependency.
 *
 * Parsed values: [Map] with String keys, [List], [String], [Boolean], [Long], [Double], or null.
 */
internal object SimpleJson {
    // Deepest valid rule export: document (0), rules list (1), rule (2), and root condition (3). Each
    // condition group adds an object and a list (2 levels) for the 32 groups RuleValidator allows.
    // The leaf object sits at 3 + 2 * 32 = 67, and its scalar fields are one level deeper at 68.
    private const val MAX_DEPTH = 68

    fun write(value: Any?): String = StringBuilder().also { writeValue(value, it) }.toString()

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.readValue(0)
        parser.skipWhitespace()
        require(parser.isAtEnd()) { "Unexpected text after the JSON value." }
        return value
    }

    private fun writeValue(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is String -> writeString(value, out)
            is Boolean -> out.append(value)
            is Int, is Long -> out.append(value)
            is Map<*, *> -> {
                out.append('{')
                value.entries.forEachIndexed { index, (key, item) ->
                    if (index > 0) out.append(',')
                    val stringKey = key as? String
                        ?: throw IllegalArgumentException("JSON object keys must be strings.")
                    writeString(stringKey, out)
                    out.append(':')
                    writeValue(item, out)
                }
                out.append('}')
            }
            is List<*> -> {
                out.append('[')
                value.forEachIndexed { index, item ->
                    if (index > 0) out.append(',')
                    writeValue(item, out)
                }
                out.append(']')
            }
            else -> throw IllegalArgumentException("Cannot write ${value::class.simpleName} as JSON.")
        }
    }

    private fun writeString(value: String, out: StringBuilder) {
        out.append('"')
        value.forEach { char ->
            when (char) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (char < ' ') {
                    out.append("\\u%04x".format(char.code))
                } else {
                    out.append(char)
                }
            }
        }
        out.append('"')
    }

    private class Parser(private val text: String) {
        private var position = 0

        fun isAtEnd(): Boolean = position >= text.length

        fun skipWhitespace() {
            while (position < text.length && text[position].isWhitespace()) position++
        }

        fun readValue(depth: Int): Any? {
            require(depth <= MAX_DEPTH) { "The file is nested too deeply." }
            skipWhitespace()
            require(!isAtEnd()) { "The file ended unexpectedly." }
            return when (text[position]) {
                '{' -> readObject(depth)
                '[' -> readArray(depth)
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                else -> readNumber()
            }
        }

        private fun readObject(depth: Int): Map<String, Any?> {
            position++
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                position++
                return result
            }
            while (true) {
                skipWhitespace()
                require(peek() == '"') { "Expected a property name." }
                val key = readString()
                skipWhitespace()
                require(peek() == ':') { "Expected ':' after a property name." }
                position++
                result[key] = readValue(depth + 1)
                skipWhitespace()
                when (peek()) {
                    ',' -> position++
                    '}' -> {
                        position++
                        return result
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' in an object.")
                }
            }
        }

        private fun readArray(depth: Int): List<Any?> {
            position++
            val result = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                position++
                return result
            }
            while (true) {
                result += readValue(depth + 1)
                skipWhitespace()
                when (peek()) {
                    ',' -> position++
                    ']' -> {
                        position++
                        return result
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' in an array.")
                }
            }
        }

        private fun readString(): String {
            position++
            val builder = StringBuilder()
            while (true) {
                require(!isAtEnd()) { "A text value is not closed." }
                val char = text[position++]
                when (char) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        require(!isAtEnd()) { "A text value is not closed." }
                        when (val escaped = text[position++]) {
                            '"', '\\', '/' -> builder.append(escaped)
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                require(position + 4 <= text.length) { "Invalid unicode escape." }
                                val code = text.substring(position, position + 4).toIntOrNull(16)
                                requireNotNull(code) { "Invalid unicode escape." }
                                builder.append(code.toChar())
                                position += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$escaped'.")
                        }
                    }
                    else -> builder.append(char)
                }
            }
        }

        private fun readLiteral(literal: String, value: Any?): Any? {
            require(text.startsWith(literal, position)) { "Unexpected text in the file." }
            position += literal.length
            return value
        }

        private fun readNumber(): Any {
            val start = position
            while (position < text.length && text[position] in NUMBER_CHARS) position++
            val raw = text.substring(start, position)
            require(raw.isNotEmpty() && !raw.startsWith('+')) { "Unexpected character in the file." }
            return raw.toLongOrNull() ?: raw.toDoubleOrNull()?.takeIf(Double::isFinite)
                ?: throw IllegalArgumentException("Invalid number '$raw'.")
        }

        private fun peek(): Char {
            require(!isAtEnd()) { "The file ended unexpectedly." }
            return text[position]
        }

        private companion object {
            const val NUMBER_CHARS = "+-0123456789.eE"
        }
    }
}
