package com.wesleyhome.test.jupiter.generator

internal class InvocationDisplayNameFormatter private constructor(
    private val segments: List<Segment>
) {

    /**
     * JUnit fails the whole method on a blank display name, and drops every later invocation without
     * reporting it, so a name that comes out blank becomes `[index]` instead.
     */
    fun format(invocationIndex: Int, values: Array<Any?>): String {
        val target = StringBuilder()
        for (segment in segments) {
            segment.appendTo(target, invocationIndex, values)
        }
        var length = target.length
        while (length > 0 && target[length - 1].isWhitespace()) {
            length--
        }
        if (length == 0) {
            return "[$invocationIndex]"
        }
        target.setLength(length)
        return target.toString()
    }

    private fun interface Segment {
        fun appendTo(target: StringBuilder, invocationIndex: Int, values: Array<Any?>)
    }

    companion object {
        private val PLACEHOLDER = Regex("""\{(\w+)}""")

        /**
         * `{0}`, `{1}` and so on count generated slots rather than method parameter positions.
         * Resolving that here holds only while the slot count is fixed for a template.
         */
        fun compile(
            pattern: String,
            methodDisplayName: String,
            layout: GeneratedParameterLayout
        ): InvocationDisplayNameFormatter {
            val segments = mutableListOf<Segment>()
            var cursor = 0
            for (match in PLACEHOLDER.findAll(pattern)) {
                if (match.range.first > cursor) {
                    segments += literal(pattern.substring(cursor, match.range.first))
                }
                segments += segmentFor(match.groupValues[1], match.value, methodDisplayName, layout)
                cursor = match.range.last + 1
            }
            if (cursor < pattern.length) {
                segments += literal(pattern.substring(cursor))
            }
            return InvocationDisplayNameFormatter(segments)
        }

        /** [values] as `{argumentsWithNames}` shows them. */
        fun argumentsWithNames(values: Array<Any?>, layout: GeneratedParameterLayout): String =
            StringBuilder().also { appendValues(it, values, layout, true) }.toString()

        private fun literal(text: String) = Segment { target, _, _ -> target.append(text) }

        private fun segmentFor(
            key: String,
            raw: String,
            methodDisplayName: String,
            layout: GeneratedParameterLayout
        ): Segment = when (key) {
            "index" -> Segment { target, invocationIndex, _ -> target.append(invocationIndex) }
            "displayName" -> Segment { target, _, _ -> target.append(methodDisplayName) }
            "arguments" -> Segment { target, _, values -> appendValues(target, values, layout, false) }
            "argumentsWithNames" -> Segment { target, _, values -> appendValues(target, values, layout, true) }
            else -> {
                val position = key.toIntOrNull()
                if (position != null && position in 0 until layout.size) {
                    Segment { target, _, values -> target.append(values[position].display()) }
                } else {
                    literal(raw)
                }
            }
        }

        private fun appendValues(
            target: StringBuilder,
            values: Array<Any?>,
            layout: GeneratedParameterLayout,
            withNames: Boolean
        ) {
            for (i in values.indices) {
                if (i > 0) {
                    target.append(", ")
                }
                if (withNames) {
                    target.append(layout.nameOf(i)).append('=')
                }
                target.append(values[i].display())
            }
        }
    }
}

/**
 * A generated value as `@ParameterizedTest` shows an argument, so the two kinds of test read
 * alike. A Java `toString()` can return null despite its Kotlin signature.
 */
internal fun Any?.display(): String = if (this == null) "null" else try {
    when (this) {
        is Array<*> -> contentDeepToString()
        is IntArray -> contentToString()
        is LongArray -> contentToString()
        is ByteArray -> contentToString()
        is ShortArray -> contentToString()
        is CharArray -> contentToString()
        is BooleanArray -> contentToString()
        is FloatArray -> contentToString()
        is DoubleArray -> contentToString()
        else -> {
            val text: String? = toString()
            text ?: "null"
        }
    }
} catch (e: Throwable) {
    // JUnit's StringUtils.nullSafeToString rethrows only what can't be recovered from.
    if (e is OutOfMemoryError) throw e
    "${javaClass.name}@${Integer.toHexString(System.identityHashCode(this))}"
}
