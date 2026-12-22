package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.annotations.validation.datetime.DateTimeRangeValidator
import com.wesleyhome.test.jupiter.formatter
import com.wesleyhome.test.jupiter.propertyValue
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.CountableParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import java.math.BigInteger

internal abstract class AbstractAnnotatedDateTimeRangeDataProvider<T : Comparable<T>, A : Annotation> :
    AbstractAnnotatedParameterDataProvider<T, A>(), CountableParameterDataProvider<T> {

    /** Null for a type that is parsed without a format, such as an ISO-8601 instant. */
    open val formatPropertyName: String? = null

    final override fun createParameterOptionsData(testParameter: TestParameter): List<T?> {
        val range = rangeOf(testParameter)
        val values = toList(range.min, range.max, range.increment)
        return if (range.ascending) {
            values
        } else {
            values.reversed()
        }
    }

    final override fun countParameterOptions(testParameter: TestParameter): BigInteger? {
        val range = rangeOf(testParameter)
        return count(range.min, range.max, range.increment)
    }

    private fun rangeOf(testParameter: TestParameter): Range<T> {
        val annotation = findAnnotation(testParameter)!!
        val format = formatPropertyName?.let { argumentName ->
            val pattern = annotation.propertyValue<String>(argumentName)
            annotation.namingInvalidPattern(testParameter, argumentName, pattern) { pattern.also { it.formatter() } }
        }
        val parse = { value: String -> convert(value, format.orEmpty()) }
        val minString = annotation.propertyValue<String>("min")
        val maxString = annotation.propertyValue<String>("max")
        val increment = annotation.propertyValue<String>("increment")
        DateTimeRangeValidator.validate(minString, maxString, increment, format, parse).apply {
            if (isNotEmpty()) {
                throw IllegalArgumentException("${annotation.on(testParameter)}: ${joinToString(", ")}")
            }
        }
        return Range(parse(minString), parse(maxString), increment, annotation.propertyValue("ascending"))
    }

    abstract fun toList(min: T, max: T, increment: String): List<T>

    /** How many values [toList] gives, or null when only creating them can tell. */
    abstract fun count(min: T, max: T, increment: String): BigInteger?

    /** [format] is empty when [formatPropertyName] is null. */
    abstract fun convert(value: String, format: String): T

    private class Range<T>(val min: T, val max: T, val increment: String, val ascending: Boolean)
}
