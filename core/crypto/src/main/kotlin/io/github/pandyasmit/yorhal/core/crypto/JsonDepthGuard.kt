package io.github.pandyasmit.yorhal.core.crypto

/**
 * Streaming JSON nesting-depth guard run before `org.json` parsing
 * to reject deeply nested payloads that could trigger a StackOverflowError.
 */
object JsonDepthGuard {
    const val DEFAULT_MAX_DEPTH = 32

    fun check(raw: String, maxDepth: Int = DEFAULT_MAX_DEPTH) {
        require(maxDepth > 0) { "maxDepth must be positive" }
        var depth = 0
        var inString = false
        var escaped = false

        for (i in raw.indices) {
            val ch = raw[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{', '[' -> {
                        depth += 1
                        if (depth > maxDepth) {
                            throw IllegalArgumentException("JSON nesting exceeds safe limit of $maxDepth.")
                        }
                    }
                    '}', ']' -> {
                        if (depth > 0) depth -= 1
                    }
                }
            }
        }
    }
}
