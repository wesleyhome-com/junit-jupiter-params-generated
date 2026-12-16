package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.provider.TestParameter
import java.time.format.DateTimeParseException

/** Names the source annotation and the parameter it's on, such as `@LocalDateSource on [date]`. */
internal fun Annotation.on(testParameter: TestParameter): String =
    "@${annotationClass.simpleName} on [${testParameter.name}]"

/** Parses each value, naming the source, the parameter, the value and the [pattern] if one doesn't parse. */
internal fun <T> Annotation.parseValues(
    testParameter: TestParameter,
    values: Array<String>,
    pattern: String?,
    parse: (String) -> T
): List<T> = values.map { value ->
    try {
        parse(value)
    } catch (e: DateTimeParseException) {
        val how = pattern?.let { "with \"$it\"" } ?: "as an ISO-8601 instant"
        throw IllegalArgumentException("${on(testParameter)}: cannot parse \"$value\" $how: ${e.message}", e)
    }
}
