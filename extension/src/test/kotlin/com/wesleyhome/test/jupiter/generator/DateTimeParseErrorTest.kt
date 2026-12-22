package com.wesleyhome.test.jupiter.generator

import assertk.all
import assertk.assertAll
import assertk.assertThat
import assertk.assertions.cause
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.datetime.InstantSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeSource
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** A value or pattern java.time refused used to fail with its message alone, naming no source or parameter. */
class DateTimeParseErrorTest {

    @Test
    fun testLocalDateValueNamesTheSourceParameterValueAndPattern() {
        assertParseFailure(
            "localDate",
            "@LocalDateSource on [date]: cannot parse \"2024/01/01\" with \"yyyy-MM-dd\": " +
                "Text '2024/01/01' could not be parsed at index 4"
        )
    }

    @Test
    fun testLocalDateValueWithACustomPatternNamesIt() {
        assertParseFailure(
            "localDateCustomPattern",
            "@LocalDateSource on [date]: cannot parse \"2024-01-02\" with \"dd/MM/yyyy\": " +
                "Text '2024-01-02' could not be parsed at index 2"
        )
    }

    @Test
    fun testLocalDateTimeValueNamesTheSourceParameterValueAndPattern() {
        assertParseFailure(
            "localDateTime",
            "@LocalDateTimeSource on [dateTime]: cannot parse \"2024-01-01T10:00\" with \"yyyy-MM-dd HH:mm\": " +
                "Text '2024-01-01T10:00' could not be parsed at index 10"
        )
    }

    @Test
    fun testLocalTimeValueNamesTheSourceParameterValueAndPattern() {
        assertParseFailure(
            "localTime",
            "@LocalTimeSource on [time]: cannot parse \" 09:00\" with \"HH:mm\": Text ' 09:00' could not be parsed at index 0"
        )
    }

    @Test
    fun testInstantValueSaysItWantsAnIsoInstant() {
        assertParseFailure(
            "instant",
            "@InstantSource on [at]: cannot parse \"2024-01-01\" as an ISO-8601 instant: " +
                "Text '2024-01-01' could not be parsed at index 10"
        )
    }

    @Test
    fun testOnlyTheBadValueIsNamed() {
        assertParseFailure(
            "secondValueBad",
            "@LocalDateSource on [date]: cannot parse \"2024-13-01\" with \"yyyy-MM-dd\": " +
                "Text '2024-13-01' could not be parsed: Invalid value for MonthOfYear (valid values 1 - 12): 13"
        )
    }

    @Test
    fun testRangeBoundsNameTheSourceAndParameter() {
        assertRefused(
            "localDateRange",
            "@LocalDateRangeSource on [date]: Unable to parse min string [2024/01/01] using format [yyyy-MM-dd]"
        )
        assertRefused(
            "localDateTimeRange",
            "@LocalDateTimeRangeSource on [dateTime]: Unable to parse max string [tomorrow] using format " +
                "[yyyy-MM-dd HH:mm]"
        )
        assertRefused(
            "localTimeRange",
            "@LocalTimeRangeSource on [time]: Unable to parse min string [9am] using format [HH:mm], " +
                "Unable to parse max string [5pm] using format [HH:mm]"
        )
    }

    @Test
    fun testInvalidPatternOfAValueSourceIsNamed() {
        assertInvalidPattern(
            "localDateInvalidPattern",
            "@LocalDateSource on [date]: invalid dateFormat [bad]",
            "Unknown pattern letter: b"
        )
        assertInvalidPattern(
            "localDateTimeInvalidPattern",
            "@LocalDateTimeSource on [dateTime]: invalid dateTimeFormat [yyyy-MM-dd]HH:mm]",
            "Pattern invalid as it contains ] without previous ["
        )
        assertInvalidPattern(
            "localTimeInvalidPattern",
            "@LocalTimeSource on [time]: invalid timeFormat [HH:mm']",
            "Pattern ends with an incomplete string literal: HH:mm'"
        )
    }

    @Test
    fun testInvalidPatternOfARangeSourceIsNamed() {
        assertInvalidPattern(
            "localDateRangeInvalidPattern",
            "@LocalDateRangeSource on [date]: invalid dateFormat [bad]",
            "Unknown pattern letter: b"
        )
        assertInvalidPattern(
            "localDateTimeRangeInvalidPattern",
            "@LocalDateTimeRangeSource on [dateTime]: invalid dateTimeFormat [yyyy-MM-dd]HH:mm]",
            "Pattern invalid as it contains ] without previous ["
        )
        assertInvalidPattern(
            "localTimeRangeInvalidPattern",
            "@LocalTimeRangeSource on [time]: invalid timeFormat [HH:mm']",
            "Pattern ends with an incomplete string literal: HH:mm'"
        )
    }

    /** java.time refuses padding directly followed by adjacent numbers with a `ClassCastException`. */
    @Test
    fun testPatternRefusedWithAnotherExceptionIsNamed() {
        val problems = mapOf(
            "localDatePadded" to "@LocalDateSource on [date]: invalid dateFormat [ppdMMyyyy]",
            "localDateTimePadded" to "@LocalDateTimeSource on [dateTime]: invalid dateTimeFormat [yyyy-ppMdd HH:mm]",
            "localTimePadded" to "@LocalTimeSource on [time]: invalid timeFormat [ppHmm]",
            "localDateRangePadded" to "@LocalDateRangeSource on [date]: invalid dateFormat [ppdMMyyyy]",
            "localDateTimeRangePadded" to
                "@LocalDateTimeRangeSource on [dateTime]: invalid dateTimeFormat [yyyy-ppMdd HH:mm]",
            "localTimeRangePadded" to "@LocalTimeRangeSource on [time]: invalid timeFormat [ppHmm]"
        )
        assertAll {
            problems.forEach { (methodName, problem) ->
                val failure = executionFailure(Fixture::class.java, methodName)
                assertThat(failure, methodName).all {
                    isInstanceOf(IllegalArgumentException::class).hasMessage("$problem: ${failure.cause?.message}")
                    cause().isNotNull().isInstanceOf(ClassCastException::class)
                }
            }
        }
    }

    @Test
    fun testInvalidPatternOfARangeBetweenKeywordsIsNamed() {
        assertInvalidPattern(
            "keywordRangeWithInvalidPattern",
            "@LocalTimeRangeSource on [time]: invalid timeFormat [bad]",
            "Unknown pattern letter: b"
        )
    }

    @Test
    fun testInvalidPatternIsNamedWhenOnlyALaterValueNeedsIt() {
        assertInvalidPattern(
            "keywordThenDateWithInvalidPattern",
            "@LocalDateSource on [date]: invalid dateFormat [bad]",
            "Unknown pattern letter: b"
        )
    }

    /** `MIN` and `MAX` are read without the pattern, so a test with no other value has always passed. */
    @Test
    fun testInvalidPatternThatNoValueNeedsIsNotRefused() {
        assertThat(invocationNames(Fixture::class.java, "onlyKeywordsWithInvalidPatterns"))
            .isEqualTo(listOf("${LocalDate.MIN}, ${LocalDateTime.MAX}, ${LocalTime.MIN}"))
    }

    @Test
    fun testValuesThatParseRunAsBefore() {
        assertThat(invocationNames(Fixture::class.java, "parses"))
            .isEqualTo(listOf("2024-01-01, 2024-01-01T10:00, 09:00, 2024-01-01T00:00:00Z"))
    }

    private fun assertParseFailure(methodName: String, message: String) {
        assertThat(executionFailure(Fixture::class.java, methodName), methodName).all {
            isInstanceOf(IllegalArgumentException::class).hasMessage(message)
            cause().isNotNull().isInstanceOf(DateTimeParseException::class)
        }
    }

    private fun assertInvalidPattern(methodName: String, problem: String, reason: String) {
        assertThat(executionFailure(Fixture::class.java, methodName), methodName).all {
            isInstanceOf(IllegalArgumentException::class).hasMessage("$problem: $reason")
            cause().isNotNull().isInstanceOf(IllegalArgumentException::class).hasMessage(reason)
        }
    }

    private fun assertRefused(methodName: String, message: String) {
        assertThat(executionFailure(Fixture::class.java, methodName), methodName).all {
            isInstanceOf(IllegalArgumentException::class).hasMessage(message)
            cause().isNull()
        }
    }

    class Fixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun localDate(@LocalDateSource(["2024/01/01"]) date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateCustomPattern(@LocalDateSource(["2024-01-02"], dateFormat = "dd/MM/yyyy") date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateTime(@LocalDateTimeSource(["2024-01-01T10:00"]) dateTime: LocalDateTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localTime(@LocalTimeSource([" 09:00"]) time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun instant(@InstantSource(["2024-01-01"]) at: Instant) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun secondValueBad(@LocalDateSource(["2024-01-01", "2024-13-01"]) date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateRange(@LocalDateRangeSource(min = "2024/01/01", max = "2024-01-03") date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateTimeRange(
            @LocalDateTimeRangeSource(min = "2024-01-01 00:00", max = "tomorrow") dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localTimeRange(@LocalTimeRangeSource(min = "9am", max = "5pm") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateInvalidPattern(@LocalDateSource(["2024-01-01"], dateFormat = "bad") date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateTimeInvalidPattern(
            @LocalDateTimeSource(["2024-01-01 10:00"], dateTimeFormat = "yyyy-MM-dd]HH:mm") dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localTimeInvalidPattern(@LocalTimeSource(["09:00"], timeFormat = "HH:mm'") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateRangeInvalidPattern(
            @LocalDateRangeSource(min = "2024-01-01", max = "2024-01-03", dateFormat = "bad") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateTimeRangeInvalidPattern(
            @LocalDateTimeRangeSource(
                min = "2024-01-01 00:00",
                max = "2024-01-01 03:00",
                dateTimeFormat = "yyyy-MM-dd]HH:mm"
            ) dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localTimeRangeInvalidPattern(
            @LocalTimeRangeSource(min = "09:00", max = "17:00", timeFormat = "HH:mm'") time: LocalTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDatePadded(@LocalDateSource([" 1012024"], dateFormat = "ppdMMyyyy") date: LocalDate) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateTimePadded(
            @LocalDateTimeSource(["2024- 101 10:00"], dateTimeFormat = "yyyy-ppMdd HH:mm") dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localTimePadded(@LocalTimeSource([" 900"], timeFormat = "ppHmm") time: LocalTime) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateRangePadded(
            @LocalDateRangeSource(min = " 1012024", max = " 3012024", dateFormat = "ppdMMyyyy") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localDateTimeRangePadded(
            @LocalDateTimeRangeSource(
                min = "2024- 101 00:00",
                max = "2024- 101 03:00",
                dateTimeFormat = "yyyy-ppMdd HH:mm"
            ) dateTime: LocalDateTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun localTimeRangePadded(
            @LocalTimeRangeSource(min = " 900", max = "1700", timeFormat = "ppHmm") time: LocalTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun keywordRangeWithInvalidPattern(
            @LocalTimeRangeSource(min = "MIN", max = "MAX", timeFormat = "bad") time: LocalTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun keywordThenDateWithInvalidPattern(
            @LocalDateSource(["MIN", "2024-01-01"], dateFormat = "bad") date: LocalDate
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun onlyKeywordsWithInvalidPatterns(
            @LocalDateSource(["MIN"], dateFormat = "bad") date: LocalDate,
            @LocalDateTimeSource(["MAX"], dateTimeFormat = "bad") dateTime: LocalDateTime,
            @LocalTimeSource(["MIN"], timeFormat = "bad") time: LocalTime
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun parses(
            @LocalDateSource(["2024-01-01"]) date: LocalDate,
            @LocalDateTimeSource(["2024-01-01 10:00"]) dateTime: LocalDateTime,
            @LocalTimeSource(["09:00"]) time: LocalTime,
            @InstantSource(["2024-01-01T00:00:00Z"]) at: Instant
        ) {
        }
    }
}
