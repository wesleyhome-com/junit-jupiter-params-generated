package com.wesleyhome.test.jupiter.provider.number

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.number.DoubleRangeSource
import com.wesleyhome.test.jupiter.annotations.number.FloatRangeSource
import com.wesleyhome.test.jupiter.annotations.number.LongRangeSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test

/** What a user sees for a numeric range whose bounds or increment can't make a range. */
class NumberRangeValidationTest {

    @Test
    fun testInfiniteMax() {
        assertThat(failure("infiniteMax")).hasMessage("Max value [Infinity] must be a finite number")
    }

    @Test
    fun testNegativeInfiniteMin() {
        assertThat(failure("negativeInfiniteMin")).hasMessage("Min value [-Infinity] must be a finite number")
    }

    @Test
    fun testNaNMax() {
        assertThat(failure("nanMax")).hasMessage("Max value [NaN] must be a finite number")
    }

    /** NaN isn't greater than anything, so saying it is sent users looking at the wrong bound. */
    @Test
    fun testNaNMinIsNotReportedAsGreaterThanMax() {
        assertThat(failure("nanMin")).hasMessage("Min value [NaN] must be a finite number")
    }

    @Test
    fun testNaNIncrement() {
        assertThat(failure("nanIncrement")).hasMessage("Increment [NaN] must be a finite number")
    }

    @Test
    fun testInfiniteIncrement() {
        assertThat(failure("infiniteIncrement")).hasMessage("Increment [Infinity] must be a finite number")
    }

    @Test
    fun testNegativeInfiniteIncrement() {
        assertThat(failure("negativeInfiniteIncrement")).hasMessage("Increment [-Infinity] must be a finite number")
    }

    @Test
    fun testEveryNonFiniteArgumentIsNamed() {
        assertThat(failure("nothingFinite")).hasMessage(
            "Increment [NaN] must be a finite number, Min value [Infinity] must be a finite number, " +
                "Max value [-Infinity] must be a finite number"
        )
    }

    @Test
    fun testNonFiniteFloats() {
        assertThat(failure("infiniteFloatMax")).hasMessage("Max value [Infinity] must be a finite number")
        assertThat(failure("nanFloatIncrement")).hasMessage("Increment [NaN] must be a finite number")
    }

    /** Both bounds widen to the same `Double`, 2^63, so comparing them as doubles found them equal. */
    @Test
    fun testLongMinAboveMaxPastTheMantissa() {
        assertThat(failure("longMinOneAboveMax"))
            .hasMessage("Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]")
        assertThat(failure("longMinFiveHundredAboveMax"))
            .hasMessage("Min value [9223372036854775807] cannot be greater than max value [9223372036854775307]")
    }

    /** These ran with only the null, or only the other source's values, and passed. */
    @Test
    fun testLongMinAboveMaxPastTheMantissaFailsBesideOtherValues() {
        assertThat(failure("nullableLongMinAboveMax"))
            .hasMessage("Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]")
        assertThat(failure("longMinAboveMaxBesideAnotherSource"))
            .hasMessage("Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]")
    }

    @Test
    fun testLongBoundsEqualPastTheMantissa() {
        assertThat(invocationNames(Fixture::class.java, "longBoundsEqual")).isEqualTo(listOf("9223372036854775807"))
    }

    /** `Double.compareTo` puts `0.0` above `-0.0`, which refused this range, though the two are equal. */
    @Test
    fun testZeroToNegativeZeroIsOneValue() {
        assertThat(invocationNames(Fixture::class.java, "zeroToNegativeZero")).isEqualTo(listOf("0.0"))
    }

    /** The bounds are named as written, not as the decimals they are compared as, which read `1.0E+10`. */
    @Test
    fun testMinAboveMaxNamesTheBoundsAsWritten() {
        assertThat(failure("exponentMinAboveMax"))
            .hasMessage("Min value [1.0E10] cannot be greater than max value [1.0E9]")
    }

    private fun failure(methodName: String) =
        executionFailure(Fixture::class.java, methodName).also {
            assertThat(it).isInstanceOf(IllegalArgumentException::class)
        }

    class Fixture {

        @GeneratedParametersTest
        fun infiniteMax(@DoubleRangeSource(min = 0.0, max = Double.POSITIVE_INFINITY) value: Double) {
        }

        @GeneratedParametersTest
        fun negativeInfiniteMin(@DoubleRangeSource(min = Double.NEGATIVE_INFINITY, max = 0.0) value: Double) {
        }

        @GeneratedParametersTest
        fun nanMax(@DoubleRangeSource(min = 0.0, max = Double.NaN) value: Double) {
        }

        @GeneratedParametersTest
        fun nanMin(@DoubleRangeSource(min = Double.NaN, max = 1.0) value: Double) {
        }

        @GeneratedParametersTest
        fun nanIncrement(@DoubleRangeSource(min = 0.0, max = 1.0, increment = Double.NaN) value: Double) {
        }

        @GeneratedParametersTest
        fun infiniteIncrement(
            @DoubleRangeSource(min = 0.0, max = 1.0, increment = Double.POSITIVE_INFINITY) value: Double
        ) {
        }

        @GeneratedParametersTest
        fun negativeInfiniteIncrement(
            @DoubleRangeSource(min = 0.0, max = 1.0, increment = Double.NEGATIVE_INFINITY) value: Double
        ) {
        }

        @GeneratedParametersTest
        fun nothingFinite(
            @DoubleRangeSource(
                min = Double.POSITIVE_INFINITY,
                max = Double.NEGATIVE_INFINITY,
                increment = Double.NaN
            ) value: Double
        ) {
        }

        @GeneratedParametersTest
        fun infiniteFloatMax(@FloatRangeSource(min = 0.0f, max = Float.POSITIVE_INFINITY) value: Float) {
        }

        @GeneratedParametersTest
        fun nanFloatIncrement(@FloatRangeSource(min = 0.0f, max = 1.0f, increment = Float.NaN) value: Float) {
        }

        @GeneratedParametersTest
        fun longMinOneAboveMax(@LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 1) value: Long) {
        }

        @GeneratedParametersTest
        fun longMinFiveHundredAboveMax(
            @LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 500) value: Long
        ) {
        }

        @GeneratedParametersTest
        fun nullableLongMinAboveMax(@LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 1) value: Long?) {
        }

        @GeneratedParametersTest
        fun longMinAboveMaxBesideAnotherSource(
            @LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 1) @LongSource([1]) value: Long
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun longBoundsEqual(@LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE) value: Long) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun zeroToNegativeZero(@DoubleRangeSource(min = 0.0, max = -0.0) value: Double) {
        }

        @GeneratedParametersTest
        fun exponentMinAboveMax(@DoubleRangeSource(min = 1.0E10, max = 1.0E9) value: Double) {
        }
    }
}
