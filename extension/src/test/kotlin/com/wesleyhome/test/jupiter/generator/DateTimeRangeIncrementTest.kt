package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.datetime.InstantRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeRangeSource
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Every refused increment used to loop until the heap ran out, run only `min`, or fail with java.time's own message. */
class DateTimeRangeIncrementTest {

    @Test
    fun testZeroIncrementIsRefused() {
        listOf("zeroDays", "zeroDateTime", "zeroTime", "zeroInstant").forEach {
            assertRefused(it, "Increment must be greater than zero")
        }
    }

    @Test
    fun testNegativeIncrementIsRefused() {
        listOf("negativeDays", "negativeDaysDescending", "negativeDateTime", "negativeTime", "negativeInstant")
            .forEach { assertRefused(it, "Increment must be greater than zero") }
    }

    @Test
    fun testPeriodThatDoesNotMoveMinForwardIsRefused() {
        assertRefused(
            "stallsOnMin",
            "Increment [P1M-30D] must move each value forward, but takes [2024-01-30] to [2024-01-30]"
        )
        assertRefused(
            "movesMinBack",
            "Increment [P1M-30D] must move each value forward, but takes [2024-01-31] to [2024-01-30]"
        )
    }

    /** The step's month takes the first date past `MAX`, though the step ends before it. The others pass `MIN`. */
    @Test
    fun testPeriodThatMovesMinBackNearTheFirstOrLastDateIsRefused() {
        assertRefused(
            "movesBackFromNearTheLastDate",
            "Increment [P1M-40D] must move each value forward, but takes [+999999999-12-15] to [+999999999-12-06]"
        )
        assertRefused(
            "movesBackFromTheFirstDate",
            "Increment [P1M-40D] must move each value forward, but takes [-999999999-01-01] back 9 days"
        )
        assertRefused(
            "movesBackFromTheFirstDateTime",
            "Increment [P1M-40D] must move each value forward, but takes [-999999999-01-01T00:00] back 9 days"
        )
        assertRefused(
            "movesBackADayFromTheFirstDate",
            "Increment [P1M-32D] must move each value forward, but takes [-999999999-01-01] back 1 day"
        )
    }

    /** The values reach 2024-01-30 a day at a time, and a month after it, less 30 days, is 2024-01-30 again. */
    @Test
    fun testPeriodThatStallsAfterMinFails() {
        assertFailsWith(
            "stallsAfterMin",
            "Increment [P1M-30D] must move each value forward, but takes [2024-01-30] to [2024-01-30]"
        )
        assertFailsWith(
            "stallsAfterMinDateTime",
            "Increment [P1M-30D] must move each value forward, but takes [2024-01-30T10:00] to [2024-01-30T10:00]"
        )
    }

    @Test
    fun testUnitTheTypeCantTakeIsRefused() {
        assertRefused(
            "hoursOnADate",
            "Increment [PT24H] can't be added to a LocalDate: use days, weeks, months or years, such as P1D"
        )
        assertRefused(
            "daysOnATime",
            "Increment [P1D] can't be added to a LocalTime: use hours, minutes or seconds, such as PT1H"
        )
        assertRefused(
            "monthsOnAnInstant",
            "Increment [P1M] can't be added to an Instant: use days, hours, minutes or seconds, such as P1D or PT1H"
        )
    }

    @Test
    fun testIncrementsThatWorkKeepTheirValues() {
        assertThat(invocationNames(Fixture::class.java, "daysOnAnInstant"))
            .isEqualTo(listOf("2024-01-01T00:00:00Z", "2024-01-02T00:00:00Z", "2024-01-03T00:00:00Z"))
        assertThat(invocationNames(Fixture::class.java, "monthsOnADateTime"))
            .isEqualTo(listOf("2024-01-31T00:00", "2024-02-29T00:00", "2024-03-29T00:00", "2024-04-29T00:00"))
        assertThat(invocationNames(Fixture::class.java, "aDayOnATime")).isEqualTo(listOf("09:00"))
        assertThat(invocationNames(Fixture::class.java, "aMonthLessADay"))
            .isEqualTo(listOf("2024-01-31", "2024-02-28", "2024-03-27", "2024-04-26"))
        assertThat(invocationNames(Fixture::class.java, "aMonthLessADayFromTheLastDate"))
            .isEqualTo(listOf(LocalDate.MAX.toString()))
    }

    /**
     * Each step's month passes `MAX`, but its days bring the value back. These ran once, with `min`
     * alone, before #193.
     */
    @Test
    fun testAStepWhoseMonthsPassTheLastDateGoesOnToWhereItEnds() {
        assertThat(invocationNames(Fixture::class.java, "monthsPastTheLastDate"))
            .isEqualTo(listOf("+999999999-12-01", "+999999999-12-12", "+999999999-12-23"))
        assertThat(invocationNames(Fixture::class.java, "monthsPastTheLastDateTime"))
            .isEqualTo(listOf("+999999999-12-01T10:00", "+999999999-12-12T10:00", "+999999999-12-23T10:00"))
    }

    /** Refused before any value is created, so the message starts with the source and its parameter. */
    private fun assertRefused(methodName: String, message: String) {
        val parameter = Fixture::class.java.declaredMethods.single { it.name == methodName }.parameters.single()
        val source = "@${parameter.annotations.single().annotationClass.simpleName} on [${parameter.name}]"
        assertFailsWith(methodName, "$source: $message")
    }

    private fun assertFailsWith(methodName: String, message: String) {
        assertThat(executionFailure(Fixture::class.java, methodName), methodName)
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(message)
    }

    class Fixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun zeroDays(@LocalDateRangeSource(min = "2024-01-01", max = "2024-01-03", increment = "P0D") date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun zeroDateTime(
            @LocalDateTimeRangeSource(min = "2024-01-01 00:00", max = "2024-01-01 02:00", increment = "PT0S")
            dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun zeroTime(@LocalTimeRangeSource(min = "09:00", max = "10:00", increment = "PT0S") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun zeroInstant(
            @InstantRangeSource(min = "2024-01-01T00:00:00Z", max = "2024-01-01T02:00:00Z", increment = "PT0S")
            instant: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun negativeDays(
            @LocalDateRangeSource(min = "2024-01-01", max = "2024-01-03", increment = "-P1D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun negativeDaysDescending(
            @LocalDateRangeSource(min = "2024-01-01", max = "2024-01-03", increment = "-P1D", ascending = false)
            date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun negativeDateTime(
            @LocalDateTimeRangeSource(min = "2024-01-01 00:00", max = "2024-01-01 02:00", increment = "PT-1H")
            dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun negativeTime(@LocalTimeRangeSource(min = "09:00", max = "10:00", increment = "PT-1H") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun negativeInstant(
            @InstantRangeSource(min = "2024-01-01T00:00:00Z", max = "2024-01-01T02:00:00Z", increment = "PT-1H")
            instant: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun stallsOnMin(
            @LocalDateRangeSource(min = "2024-01-30", max = "2024-03-01", increment = "P1M-30D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun movesMinBack(
            @LocalDateRangeSource(min = "2024-01-31", max = "2024-03-01", increment = "P1M-30D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun movesBackFromNearTheLastDate(
            @LocalDateRangeSource(min = "+999999999-12-15", max = "MAX", increment = "P1M-40D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun movesBackFromTheFirstDate(
            @LocalDateRangeSource(min = "MIN", max = "-999999999-03-01", increment = "P1M-40D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun movesBackFromTheFirstDateTime(
            @LocalDateTimeRangeSource(min = "MIN", max = "2024-01-01 00:00", increment = "P1M-40D")
            dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun stallsAfterMin(
            @LocalDateRangeSource(min = "2024-01-01", max = "2024-03-01", increment = "P1M-30D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun stallsAfterMinDateTime(
            @LocalDateTimeRangeSource(min = "2024-01-01 10:00", max = "2024-03-01 10:00", increment = "P1M-30D")
            dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun hoursOnADate(
            @LocalDateRangeSource(min = "2024-01-01", max = "2024-01-03", increment = "PT24H") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun daysOnATime(@LocalTimeRangeSource(min = "09:00", max = "17:00", increment = "P1D") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun monthsOnAnInstant(
            @InstantRangeSource(min = "2024-01-01T00:00:00Z", max = "2024-03-01T00:00:00Z", increment = "P1M")
            instant: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun daysOnAnInstant(
            @InstantRangeSource(min = "2024-01-01T00:00:00Z", max = "2024-01-03T00:00:00Z", increment = "P1D")
            instant: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun monthsOnADateTime(
            @LocalDateTimeRangeSource(min = "2024-01-31 00:00", max = "2024-04-30 00:00", increment = "P1M")
            dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun aDayOnATime(@LocalTimeRangeSource(min = "09:00", max = "17:00", increment = "PT24H") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun aMonthLessADay(
            @LocalDateRangeSource(min = "2024-01-31", max = "2024-04-30", increment = "P1M-1D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun aMonthLessADayFromTheLastDate(
            @LocalDateRangeSource(min = "MAX", max = "MAX", increment = "P1M-1D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun monthsPastTheLastDate(
            @LocalDateRangeSource(min = "+999999999-12-01", max = "MAX", increment = "P1M-20D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun monthsPastTheLastDateTime(
            @LocalDateTimeRangeSource(min = "+999999999-12-01 10:00", max = "MAX", increment = "P1M-20D")
            dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun movesBackADayFromTheFirstDate(
            @LocalDateRangeSource(min = "MIN", max = "-999999999-03-01", increment = "P1M-32D") date: LocalDate
        ) {
        }
    }
}
