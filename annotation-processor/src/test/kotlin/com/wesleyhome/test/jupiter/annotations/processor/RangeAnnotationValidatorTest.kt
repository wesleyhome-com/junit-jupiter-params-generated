package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

class RangeAnnotationValidatorTest {

    @Test
    fun testNumberRangeWithMinGreaterThanMax() {
        assertThat(validate("IntRangeSource", "min" to 10, "max" to 1, "increment" to 1))
            .containsExactly("Min value [10] cannot be greater than max value [1]")
    }

    @Test
    fun testNumberRangeWithZeroIncrement() {
        assertThat(validate("LongRangeSource", "min" to 1L, "max" to 10L, "increment" to 0L))
            .containsExactly("Increment must be greater than zero")
    }

    @Test
    fun testValidNumberRange() {
        assertThat(validate("DoubleRangeSource", "min" to 0.0, "max" to 1.0, "increment" to 0.1)).isEmpty()
    }

    /** NaN would otherwise be reported as greater than max, sending users looking at the wrong bound. */
    @Test
    fun testNonFiniteNumberRangeArgumentsAreNamed() {
        assertThat(validate("DoubleRangeSource", "min" to Double.NaN, "max" to 1.0, "increment" to 0.5))
            .containsExactly("Min value [NaN] must be a finite number")
        assertThat(
            validate(
                "FloatRangeSource",
                "min" to Float.NEGATIVE_INFINITY, "max" to Float.POSITIVE_INFINITY, "increment" to Float.NaN
            )
        ).containsExactly(
            "Increment [NaN] must be a finite number",
            "Min value [-Infinity] must be a finite number",
            "Max value [Infinity] must be a finite number"
        )
    }

    @Test
    fun testLongBoundsAreComparedExactly() {
        assertThat(validate("LongRangeSource", "min" to Long.MAX_VALUE, "max" to Long.MAX_VALUE - 1, "increment" to 1L))
            .containsExactly("Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]")
        assertThat(validate("LongRangeSource", "min" to Long.MAX_VALUE, "max" to Long.MAX_VALUE, "increment" to 1L))
            .isEmpty()
    }

    /** `Double.compareTo` puts `0.0` above `-0.0`, which refused this range, though the two are equal. */
    @Test
    fun testZeroToNegativeZeroIsAccepted() {
        assertThat(validate("DoubleRangeSource", "min" to 0.0, "max" to -0.0, "increment" to 0.5)).isEmpty()
        assertThat(validate("FloatRangeSource", "min" to 0.0f, "max" to -0.0f, "increment" to 0.5f)).isEmpty()
    }

    @Test
    fun testNumberRangeIgnoresOtherArguments() {
        assertThat(validate("FloatRangeSource", "min" to 1.0f, "max" to 2.0f, "ascending" to false)).isEmpty()
    }

    @Test
    fun testDateRangeWithMinGreaterThanMax() {
        assertThat(validate("LocalDateRangeSource", "min" to "2024-06-01", "max" to "2024-01-01"))
            .containsExactly("Min value [2024-06-01] cannot be greater than max value [2024-01-01]")
    }

    @Test
    fun testDateRangeWithUnparseableFormat() {
        assertThat(
            validate(
                "LocalDateRangeSource",
                "min" to "2024-01-01", "max" to "2024-02-01", "dateFormat" to "yyyy-MM-dd'"
            )
        ).containsExactly("Invalid date format: [yyyy-MM-dd']")
    }

    @Test
    fun testDateRangeWithUnparseableBound() {
        assertThat(validate("LocalDateRangeSource", "min" to "not-a-date", "max" to "2024-02-01"))
            .containsExactly("Unable to parse min string [not-a-date] using format [yyyy-MM-dd]")
    }

    @Test
    fun testDateRangeWithUnparseableIncrement() {
        assertThat(
            validate(
                "LocalDateRangeSource",
                "min" to "2024-01-01", "max" to "2024-02-01", "increment" to "every other Tuesday"
            )
        ).containsExactly("Unable to parse increment [every other Tuesday] into a duration or period")
    }

    /** Each annotation names its format argument differently; the wrong name would silently default. */
    @Test
    fun testDateTimeRangeUsesItsOwnFormatArgument() {
        assertThat(
            validate(
                "LocalDateTimeRangeSource",
                "min" to "01/06/2024 10:00", "max" to "01/01/2024 10:00",
                "dateTimeFormat" to "dd/MM/yyyy HH:mm"
            )
        ).containsExactly("Min value [01/06/2024 10:00] cannot be greater than max value [01/01/2024 10:00]")
    }

    @Test
    fun testTimeRangeUsesItsOwnFormatArgument() {
        assertThat(validate("LocalTimeRangeSource", "min" to "18:00", "max" to "09:00", "timeFormat" to "HH:mm"))
            .containsExactly("Min value [18:00] cannot be greater than max value [09:00]")
    }

    @Test
    fun testInstantRangeHasNoFormatArgument() {
        assertThat(validate("InstantRangeSource", "min" to "2024-06-01T00:00:00Z", "max" to "2024-01-01T00:00:00Z"))
            .containsExactly(
                "Min value [2024-06-01T00:00:00Z] cannot be greater than max value [2024-01-01T00:00:00Z]"
            )
    }

    @Test
    fun testUnparseableInstantIsReportedWithoutAFormat() {
        assertThat(validate("InstantRangeSource", "min" to "2024-01-01", "max" to "2024-02-01T00:00:00Z"))
            .containsExactly("Unable to parse min string [2024-01-01]")
    }

    @Test
    fun testValidRangesOfEveryDateTimeKind() {
        assertThat(validate("LocalDateRangeSource", "min" to "2024-01-01", "max" to "2024-02-01")).isEmpty()
        assertThat(
            validate("LocalDateTimeRangeSource", "min" to "2024-01-01 00:00", "max" to "2024-01-02 00:00")
        ).isEmpty()
        assertThat(validate("LocalTimeRangeSource", "min" to "09:00", "max" to "17:00")).isEmpty()
        assertThat(
            validate("InstantRangeSource", "min" to "2024-01-01T00:00:00Z", "max" to "2024-02-01T00:00:00Z")
        ).isEmpty()
    }

    /** The runtime accepts these, so a build that rejected them would block tests that would pass. */
    @Test
    fun testDefaultFormatsAcceptMinAndMax() {
        assertThat(validate("LocalDateRangeSource", "min" to "-999999999-01-01", "max" to "+999999999-12-31"))
            .isEmpty()
        assertThat(
            validate("LocalDateTimeRangeSource", "min" to "-999999999-01-01 00:00", "max" to "+999999999-12-31 23:59")
        ).isEmpty()
    }

    @Test
    fun testMinAndMaxKeywordsInEveryDateTimeRange() {
        listOf("LocalDateRangeSource", "LocalDateTimeRangeSource", "LocalTimeRangeSource", "InstantRangeSource")
            .forEach { assertThat(validate(it, "min" to "MIN", "max" to "MAX")).isEmpty() }
    }

    @Test
    fun testKeywordsAreComparedAsTheValuesTheyStandFor() {
        assertThat(validate("LocalDateRangeSource", "min" to "MAX", "max" to "2024-01-01"))
            .containsExactly("Min value [MAX] cannot be greater than max value [2024-01-01]")
    }

    @Test
    fun testCustomFormatIsUsedAsGiven() {
        assertThat(
            validate(
                "LocalDateRangeSource",
                "min" to "-999999999/01/01", "max" to "2024/01/01", "dateFormat" to "yyyy/MM/dd"
            )
        ).containsExactly("Unable to parse min string [-999999999/01/01] using format [yyyy/MM/dd]")
    }

    /** Defaults are what a caller who omits the argument gets, so they have to validate as valid. */
    @Test
    fun testDefaultIncrementAndFormatAreUsedWhenArgumentsAreAbsent() {
        assertThat(validate("LocalDateRangeSource", "min" to "2024-01-01", "max" to "2024-02-01")).isEmpty()
        assertThat(validate("LocalTimeRangeSource", "min" to "09:00", "max" to "17:00")).isEmpty()
    }

    @Test
    fun testZeroIncrementInEveryDateTimeRange() {
        assertThat(dateIncrement("P0D")).containsExactly("Increment must be greater than zero")
        assertThat(dateTimeIncrement("PT0S")).containsExactly("Increment must be greater than zero")
        assertThat(timeIncrement("PT0S")).containsExactly("Increment must be greater than zero")
        assertThat(instantIncrement("PT0S")).containsExactly("Increment must be greater than zero")
    }

    /** A period adds its years and months as one number of months, and here they cancel out. */
    @Test
    fun testPeriodWhosePartsCancelOutIsZero() {
        assertThat(dateIncrement("P1Y-12M")).containsExactly("Increment must be greater than zero")
    }

    @Test
    fun testNegativeIncrementInEveryDateTimeRange() {
        assertThat(dateIncrement("-P1D")).containsExactly("Increment must be greater than zero")
        assertThat(dateTimeIncrement("PT-1H")).containsExactly("Increment must be greater than zero")
        assertThat(timeIncrement("PT-1H")).containsExactly("Increment must be greater than zero")
        assertThat(instantIncrement("PT-1H")).containsExactly("Increment must be greater than zero")
    }

    /** A month after 2024-01-30 is 2024-02-29, and 30 days before that is 2024-01-30 again. */
    @Test
    fun testPeriodThatDoesNotMoveMinForward() {
        assertThat(dateIncrement("P1M-30D", min = "2024-01-30")).containsExactly(
            "Increment [P1M-30D] must move each value forward, but takes [2024-01-30] to [2024-01-30]"
        )
        assertThat(dateTimeIncrement("P1M-30D", min = "2024-01-31 08:00")).containsExactly(
            "Increment [P1M-30D] must move each value forward, but takes [2024-01-31T08:00] to [2024-01-30T08:00]"
        )
    }

    /** It moves 2024-01-01 forward, and stalls on 2024-01-30, which only creating the values reaches. */
    @Test
    fun testPeriodThatStallsAfterMinIsLeftToTheRuntime() {
        assertThat(dateIncrement("P1M-30D", min = "2024-01-01")).isEmpty()
    }

    /** A month back from 2024-03-31 is 2024-02-29, and 20 days after that is 2024-03-20. */
    @Test
    fun testPeriodWhoseMonthsGoBackFurtherThanItsDaysGoForward() {
        assertThat(dateIncrement("P-1M20D", min = "2024-03-31")).containsExactly(
            "Increment [P-1M20D] must move each value forward, but takes [2024-03-31] to [2024-03-20]"
        )
    }

    /** Two months from 2023-12-31 is 2024-02-29, 60 days later, as 2024 is a leap year. */
    @Test
    fun testPeriodThatStallsAcrossALeapDay() {
        assertThat(dateIncrement("P2M-60D", min = "2023-12-31")).containsExactly(
            "Increment [P2M-60D] must move each value forward, but takes [2023-12-31] to [2023-12-31]"
        )
    }

    @Test
    fun testPeriodOfWholeFourHundredYearCycles() {
        assertThat(dateIncrement("P-400Y1D")).containsExactly(
            "Increment [P-400Y1D] must move each value forward, but takes [2024-01-01] to [1624-01-02]"
        )
        assertThat(dateIncrement("P400Y-1D")).isEmpty()
    }

    /** The step's month takes the first date past `MAX`, though the step ends before it. The others pass `MIN`. */
    @Test
    fun testPeriodThatMovesMinBackNearTheFirstOrLastDate() {
        val nearTheLastDate = arrayOf("min" to "+999999999-12-15", "max" to "MAX", "increment" to "P1M-40D")
        assertThat(validate("LocalDateRangeSource", *nearTheLastDate))
            .containsExactly(
                "Increment [P1M-40D] must move each value forward, but takes [+999999999-12-15] to [+999999999-12-06]"
            )
        assertThat(dateIncrement("P1M-40D", min = "MIN")).containsExactly(
            "Increment [P1M-40D] must move each value forward, but takes [-999999999-01-01] back 9 days"
        )
        assertThat(dateTimeIncrement("P1M-40D", min = "MIN")).containsExactly(
            "Increment [P1M-40D] must move each value forward, but takes [-999999999-01-01T00:00] back 9 days"
        )
        assertThat(dateIncrement("P1M-32D", min = "MIN")).containsExactly(
            "Increment [P1M-32D] must move each value forward, but takes [-999999999-01-01] back 1 day"
        )
    }

    @Test
    fun testPeriodsWhosePartsPullApartButMoveForward() {
        assertThat(dateIncrement("P1M-1D", min = "2024-01-31")).isEmpty()
        assertThat(dateIncrement("P-1M40D", min = "2024-03-31")).isEmpty()
    }

    /** Stepping leaves what a LocalDate can hold, which ends the range after its first value, as it always has. */
    @Test
    fun testPeriodWhosePartsPullApartFromMax() {
        assertThat(validate("LocalDateRangeSource", "min" to "MAX", "max" to "MAX", "increment" to "P1M-1D")).isEmpty()
    }

    @Test
    fun testUnitTheTypeCantTake() {
        assertThat(dateIncrement("PT24H")).containsExactly(
            "Increment [PT24H] can't be added to a LocalDate: use days, weeks, months or years, such as P1D"
        )
        assertThat(timeIncrement("P1D")).containsExactly(
            "Increment [P1D] can't be added to a LocalTime: use hours, minutes or seconds, such as PT1H"
        )
        assertThat(instantIncrement("P1M")).containsExactly(
            "Increment [P1M] can't be added to an Instant: use days, hours, minutes or seconds, such as P1D or PT1H"
        )
    }

    /** The type can't take the increment whatever its size, so that's the error reported, even for zero. */
    @Test
    fun testUnitIsCheckedBeforeDirection() {
        assertThat(dateIncrement("PT0S")).containsExactly(
            "Increment [PT0S] can't be added to a LocalDate: use days, weeks, months or years, such as P1D"
        )
        assertThat(timeIncrement("P0D")).containsExactly(
            "Increment [P0D] can't be added to a LocalTime: use hours, minutes or seconds, such as PT1H"
        )
    }

    /** Each of these runs today, so refusing one would fail a test that passes. */
    @Test
    fun testIncrementsEachTypeCanTake() {
        assertThat(dateIncrement("P1W")).isEmpty()
        assertThat(dateIncrement("P1Y")).isEmpty()
        assertThat(dateIncrement("P1Y-11M")).isEmpty()
        assertThat(dateTimeIncrement("P1Y")).isEmpty()
        assertThat(dateTimeIncrement("P1M")).isEmpty()
        assertThat(dateTimeIncrement("PT0.5S")).isEmpty()
        assertThat(timeIncrement("PT24H")).isEmpty()
        assertThat(instantIncrement("P1D")).isEmpty()
        assertThat(instantIncrement("P1Y-12M1D")).isEmpty()
    }

    @Test
    fun testIncrementIsCheckedOnceMinParses() {
        assertThat(dateIncrement("P0D", min = "not-a-date"))
            .containsExactly("Unable to parse min string [not-a-date] using format [yyyy-MM-dd]")
    }

    @Test
    fun testIncrementIsCheckedWhenOnlyMaxIsUnparseable() {
        assertThat(validate("LocalDateRangeSource", "min" to "2024-01-01", "max" to "nope", "increment" to "P0D"))
            .containsExactly(
                "Unable to parse max string [nope] using format [yyyy-MM-dd]",
                "Increment must be greater than zero"
            )
    }

    @Test
    fun testAnnotationWithNoRulesIsAccepted() {
        assertThat(validate("RandomInstantSource", "min" to "MAX", "max" to "MIN")).isEmpty()
    }

    @Test
    fun testUnreadableBoundIsReportedRatherThanThrown() {
        assertThat(validate("IntRangeSource", "max" to 1)).containsExactly("Unable to read [min]")
        assertThat(validate("IntRangeSource", "min" to 1)).containsExactly("Unable to read [max]")
        assertThat(validate("LocalDateRangeSource", "max" to "2024-01-01")).containsExactly("Unable to read [min]")
        assertThat(validate("LocalDateRangeSource", "min" to "2024-01-01")).containsExactly("Unable to read [max]")
    }

    private fun validate(annotationName: String, vararg arguments: Pair<String, Any?>) =
        RangeAnnotationValidator.validate(annotationName, arguments.toMap())

    private fun dateIncrement(increment: String, min: String = "2024-01-01") =
        validate("LocalDateRangeSource", "min" to min, "max" to "2024-06-30", "increment" to increment)

    private fun dateTimeIncrement(increment: String, min: String = "2024-01-01 00:00") =
        validate("LocalDateTimeRangeSource", "min" to min, "max" to "2024-06-30 00:00", "increment" to increment)

    private fun timeIncrement(increment: String) =
        validate("LocalTimeRangeSource", "min" to "09:00", "max" to "17:00", "increment" to increment)

    private fun instantIncrement(increment: String) =
        validate(
            "InstantRangeSource",
            "min" to "2024-01-01T00:00:00Z", "max" to "2024-06-30T00:00:00Z", "increment" to increment
        )
}
