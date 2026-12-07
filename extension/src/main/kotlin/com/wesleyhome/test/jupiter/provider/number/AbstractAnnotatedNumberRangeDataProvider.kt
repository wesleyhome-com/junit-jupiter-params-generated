package com.wesleyhome.test.jupiter.provider.number

import com.wesleyhome.test.jupiter.annotations.validation.number.NumberRangeValidator
import com.wesleyhome.test.jupiter.propertyValue
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.CountableParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

internal abstract class AbstractAnnotatedNumberRangeDataProvider<T : Number, A : Annotation> :
    AbstractAnnotatedParameterDataProvider<T, A>(), CountableParameterDataProvider<T> {

    final override fun createParameterOptionsData(testParameter: TestParameter): List<T?> {
        val range = rangeOf(testParameter)
        val values = range.values().map { convert(it) }
        return if (range.ascending) {
            values
        } else {
            values.reversed()
        }
    }

    final override fun countParameterOptions(testParameter: TestParameter): BigInteger =
        rangeOf(testParameter).size

    private fun rangeOf(testParameter: TestParameter): Range {
        val s = findAnnotation(testParameter)!!
        val min = convert(s.propertyValue("min"))
        val max = convert(s.propertyValue("max"))
        val increment = convert(s.propertyValue("increment"))
        val ascending = s.propertyValue<Boolean>("ascending")
        val errors = NumberRangeValidator.validate(min, max, increment)
        if (errors.isNotEmpty()) {
            throw IllegalArgumentException(errors.joinToString(", "))
        }
        return Range(min.exactly(), max.exactly(), increment.exactly(), ascending)
    }

    abstract fun convert(value: Number): T

    /**
     * Produces each value as `min + index * increment` rather than by repeatedly adding the
     * increment to a running total. Accumulating in [Double] drifts - a step of `0.1` reaches
     * `0.30000000000000004` and then never lands on `max` - and it silently truncates [Long]
     * values above 2^53. Stepping by index in [BigDecimal] does neither.
     */
    private class Range(
        private val min: BigDecimal,
        max: BigDecimal,
        private val increment: BigDecimal,
        val ascending: Boolean
    ) {
        val lastIndex: BigInteger = (max - min).divide(increment, 0, RoundingMode.FLOOR).toBigInteger()

        /**
         * The validator compares as doubles, so a min just above max can reach here: no values, not a
         * negative count.
         */
        val size: BigInteger = lastIndex.max(BigInteger.ONE.negate()) + BigInteger.ONE

        fun values(): List<BigDecimal> =
            (0..lastIndex.toLong()).map { index -> min + increment * BigDecimal.valueOf(index) }
    }
}

/**
 * The decimal this number reads as, rather than the binary [Double] it would widen to: `0.1f`
 * becomes `0.1`, and a [Long] beyond 2^53 keeps every digit.
 */
private fun Number.exactly(): BigDecimal = BigDecimal(this.toString())
