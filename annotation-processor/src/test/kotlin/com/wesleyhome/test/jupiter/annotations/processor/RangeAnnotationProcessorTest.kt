package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

/**
 * Compiles real sources through the processor, so the bounds are the values the compiler hands it
 * for constants such as `Double.NaN`, rather than values a test writes down.
 */
class RangeAnnotationProcessorTest {

    @Test
    fun testNonFiniteArgumentsAreNamed() {
        assertThat(
            errorsFor(
                "@DoubleRangeSource(min = 0.0, max = Double.POSITIVE_INFINITY) a: Double",
                "@DoubleRangeSource(min = Double.NaN, max = 1.0) b: Double",
                "@DoubleRangeSource(min = 0.0, max = 1.0, increment = Double.NEGATIVE_INFINITY) c: Double",
                "@FloatRangeSource(min = 0.0f, max = 1.0f, increment = Float.NaN) d: Float"
            )
        ).containsExactlyInAnyOrder(
            "Max value [Infinity] must be a finite number",
            "Min value [NaN] must be a finite number",
            "Increment [-Infinity] must be a finite number",
            "Increment [NaN] must be a finite number"
        )
    }

    /** Both bounds widen to the same `Double`, 2^63, so comparing them as doubles found them equal. */
    @Test
    fun testLongMinAboveMaxPastTheMantissa() {
        assertThat(errorsFor("@LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 1) a: Long?"))
            .containsExactly("Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]")
    }

    /** The largest finite values are still values, so the check is for NaN and the infinities only. */
    @Test
    fun testExtremeFiniteBoundsCompile() {
        assertThat(
            errorsFor(
                "@DoubleRangeSource(min = -Double.MAX_VALUE, max = Double.MAX_VALUE, increment = 1e308) a: Double",
                "@FloatRangeSource(min = Float.MIN_VALUE, max = Float.MAX_VALUE, increment = Float.MAX_VALUE) b: Float",
                "@LongRangeSource(min = Long.MAX_VALUE - 1, max = Long.MAX_VALUE) c: Long",
                "@IntRangeSource(min = Int.MIN_VALUE, max = Int.MAX_VALUE, increment = Int.MAX_VALUE) d: Int"
            )
        ).isEmpty()
    }

    @Test
    fun testEveryRangeAnnotationIsChecked() {
        assertThat(
            errorsFor(
                "@IntRangeSource(min = 2, max = 1) a: Int",
                "@LongRangeSource(min = 4, max = 3) b: Long",
                "@FloatRangeSource(min = 6.5f, max = 5.5f) c: Float",
                "@DoubleRangeSource(min = 8.5, max = 7.5) d: Double",
                """@LocalDateRangeSource(min = "02/01/2024", max = "01/01/2024", dateFormat = "dd/MM/yyyy") e: LocalDate""",
                """@LocalDateTimeRangeSource(
                    min = "02/01/2024 09:00", max = "01/01/2024 09:00", dateTimeFormat = "dd/MM/yyyy HH:mm"
                ) f: LocalDateTime""",
                """@LocalTimeRangeSource(min = "17.00", max = "09.00", timeFormat = "HH.mm") g: LocalTime""",
                """@InstantRangeSource(min = "2024-01-02T00:00:00Z", max = "2024-01-01T00:00:00Z") h: Instant"""
            )
        ).containsExactlyInAnyOrder(
            "Min value [2] cannot be greater than max value [1]",
            "Min value [4] cannot be greater than max value [3]",
            "Min value [6.5] cannot be greater than max value [5.5]",
            "Min value [8.5] cannot be greater than max value [7.5]",
            "Min value [02/01/2024] cannot be greater than max value [01/01/2024]",
            "Min value [02/01/2024 09:00] cannot be greater than max value [01/01/2024 09:00]",
            "Min value [17.00] cannot be greater than max value [09.00]",
            "Min value [2024-01-02T00:00:00Z] cannot be greater than max value [2024-01-01T00:00:00Z]"
        )
    }

    /** A stall after `min`, as `P1M-30D` has from 2024-01-01, is left to the run time, which creates the values. */
    @Test
    fun testDateTimeIncrementsAreChecked() {
        assertThat(
            errorsFor(
                """@LocalDateRangeSource(min = "2024-01-01", max = "2024-01-03", increment = "P0D") a: LocalDate""",
                """@LocalTimeRangeSource(min = "09:00", max = "17:00", increment = "P1D") b: LocalTime""",
                """@LocalDateRangeSource(min = "+999999999-12-15", max = "MAX", increment = "P1M-40D") c: LocalDate""",
                """@LocalDateRangeSource(min = "2024-01-01", max = "2024-03-01", increment = "P1M-30D") d: LocalDate""",
                """@InstantRangeSource(min = "2024-01-01T00:00:00Z", max = "MAX", increment = "P1D") e: Instant"""
            )
        ).containsExactlyInAnyOrder(
            "Increment must be greater than zero",
            "Increment [P1D] can't be added to a LocalTime: use hours, minutes or seconds, such as PT1H",
            "Increment [P1M-40D] must move each value forward, but takes [+999999999-12-15] to [+999999999-12-06]"
        )
    }

    private fun errorsFor(vararg parameters: String): List<String> = processorErrors(
        """
        package fixtures

        import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
        import com.wesleyhome.test.jupiter.annotations.datetime.InstantRangeSource
        import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateRangeSource
        import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeRangeSource
        import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.DoubleRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.FloatRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.LongRangeSource
        import java.time.Instant
        import java.time.LocalDate
        import java.time.LocalDateTime
        import java.time.LocalTime

        class Sample {
            @GeneratedParametersTest
            fun test(${parameters.joinToString()}) {}
        }
        """.trimIndent()
    )
}
