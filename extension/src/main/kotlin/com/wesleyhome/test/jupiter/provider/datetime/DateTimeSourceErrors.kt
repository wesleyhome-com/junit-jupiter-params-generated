package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.provider.TestParameter
import java.time.format.DateTimeParseException
import kotlin.reflect.KProperty1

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

/**
 * Parses each value with the pattern in [patternArgument], naming that argument if the pattern is invalid.
 * A pattern no value is read with, as when they're all `MIN` or `MAX`, isn't refused.
 */
internal fun <A : Annotation, T> A.parseValues(
    testParameter: TestParameter,
    values: Array<String>,
    patternArgument: KProperty1<A, String>,
    parse: (value: String, pattern: String) -> T
): List<T> {
    val pattern = patternArgument.get(this)
    return parseValues(testParameter, values, pattern) { value ->
        namingInvalidPattern(testParameter, patternArgument.name, pattern) { parse(value, pattern) }
    }
}

/** Runs [read], naming the source, the parameter and [argumentName] if it finds [pattern] invalid. */
internal fun <T> Annotation.namingInvalidPattern(
    testParameter: TestParameter,
    argumentName: String,
    pattern: String,
    read: () -> T
): T =
    try {
        read()
    } catch (e: DateTimeParseException) {
        throw e
    } catch (e: RuntimeException) {
        // java.time refuses most invalid patterns with an IllegalArgumentException, but `ppHmm` with a ClassCastException.
        throw IllegalArgumentException("${on(testParameter)}: invalid $argumentName [$pattern]: ${e.message}", e)
    }
