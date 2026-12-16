package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.annotations.validation.datetime.TruncateChronoUnit
import com.wesleyhome.test.jupiter.propertyValue
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.CountableParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.temporalAmount
import java.math.BigInteger
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAmount
import kotlin.random.Random
import kotlin.random.nextLong

internal abstract class AbstractAnnotatedRandomDateTimeDataProvider<T : Comparable<T>, A : Annotation>
    : AbstractAnnotatedParameterDataProvider<T, A>(), CountableParameterDataProvider<T> {

    open val formatPropertyName: String = ""

    final override fun countParameterOptions(testParameter: TestParameter): BigInteger =
        validatedSize(findAnnotation(testParameter)!!, testParameter).toBigInteger()

    final override fun createParameterOptionsData(testParameter: TestParameter): List<T?> {
        val annotation = findAnnotation(testParameter)!!
        val size = validatedSize(annotation, testParameter)
        val minString = annotation.propertyValue<String>("min")
        val maxString = annotation.propertyValue<String>("max")
        val useOffset = annotation.propertyValue<Boolean>("useOffset")
        val truncateTo = annotation.propertyValue<TruncateChronoUnit>("truncateTo")
        val format = getFormatString(annotation)
        val truncationUnit = if (useOffset) truncateTo.chronoUnit else ChronoUnit.MILLIS
        val now: T = now(testParameter.clock, truncationUnit)
        var min: T = if (useOffset) {
            addOffset(now, minString.temporalAmount())
        } else {
            convert(minString, format)
        }
        var max = if (useOffset) {
            addOffset(now, maxString.temporalAmount())
        } else {
            convert(maxString, format)
        }
        if (min > max) {
            val temp = min
            min = max
            max = temp
        }
        val range = longRange(min..max)
        val random = Random(annotation.propertyValue<Long>("seed"))
        return (1..size)
            .map { random.nextLong(range) }
            .map { it -> convert(it) }
            .toList()
    }

    private fun validatedSize(annotation: A, testParameter: TestParameter): Int {
        val size = annotation.propertyValue<Int>("size")
        val errors = validate(
            testParameter.name,
            annotation.propertyValue("min"),
            annotation.propertyValue("max"),
            size,
            annotation.propertyValue("useOffset")
        )
        if (errors.isNotEmpty()) {
            throw IllegalArgumentException(errors.joinToString("\n"))
        }
        return size
    }

    abstract fun validate(
        parameterName: String,
        minString: String,
        maxString: String,
        size: Int,
        useOffset: Boolean
    ): List<String>

    open fun getFormatString(annotation: A): String = annotation.propertyValue<String>(formatPropertyName)

    abstract fun longRange(range: ClosedRange<T>): LongRange

    abstract fun now(clock: Clock, truncationUnit: ChronoUnit): T

    abstract fun addOffset(value: T, offset: TemporalAmount): T

    abstract fun convert(value: String, format: String): T

    abstract fun convert(longValue: Long): T

}
