package com.wesleyhome.test.jupiter.provider

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.wesleyhome.test.jupiter.temporalAmount
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Each count is checked against stepping through the progression that creates the values, so the
 * ceiling sees exactly as many values as a range that fits within it would create.
 */
class ProgressionCountsTest {

    @Test
    fun testLocalDateCountsMatchTheValuesCreated() {
        assertCountMatches(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "P1D")
        assertCountMatches(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 1), "P1D")
        assertCountMatches(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "P7D")
        assertCountMatches(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "P2W")
        // No months in all, so a fixed three days.
        assertCountMatches(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "P1Y-12M3D")
    }

    /**
     * A day clamped to a shorter month stays clamped, so the values drift from `min + n * step`. The
     * longer ranges run past the point where the 400-year cycle repeats, and are counted from there.
     */
    @Test
    fun testLocalDateCountsByCalendarStepsMatchTheValuesCreated() {
        assertCountMatches(LocalDate.of(2024, 1, 31), LocalDate.of(2025, 12, 31), "P1M")
        assertCountMatches(LocalDate.of(2000, 1, 31), LocalDate.of(3999, 12, 31), "P1M")
        assertCountMatches(LocalDate.of(2000, 2, 29), LocalDate.of(4400, 2, 28), "P1Y")
        assertCountMatches(LocalDate.of(2000, 2, 29), LocalDate.of(4400, 2, 29), "P4Y")
        assertCountMatches(LocalDate.of(1, 3, 31), LocalDate.of(9999, 12, 31), "P13M")
        assertCountMatches(LocalDate.of(1, 1, 1), LocalDate.of(9999, 12, 31), "P1Y2M3D")
        assertCountMatches(LocalDate.of(-20000, 1, 31), LocalDate.of(20000, 12, 31), "P1M1D")
        assertCountMatches(LocalDate.of(999_999_000, 1, 31), LocalDate.MAX, "P1M")
    }

    @Test
    fun testEveryMonthFromTheEndOfAMonthIsCounted() {
        assertThat(countSteps(LocalDate.MIN.withDayOfMonth(31), LocalDate.MAX, "P1M".temporalAmount()))
            .isEqualTo(23_999_999_988L.toBigInteger())
    }

    /** Months forward and days back, or the other way round, still move each value forward. */
    @Test
    fun testLocalDateCountsByMixedStepsMatchTheValuesCreated() {
        assertCountMatches(LocalDate.of(2000, 1, 31), LocalDate.of(3999, 12, 31), "P1M-1D")
        assertCountMatches(LocalDate.of(2000, 1, 31), LocalDate.of(2999, 12, 31), "P1M-27D")
        assertCountMatches(LocalDate.of(-20000, 1, 31), LocalDate.of(20000, 12, 31), "P1Y-1D")
        assertCountMatches(LocalDate.of(2000, 1, 31), LocalDate.of(4000, 1, 1), "P-1M40D")
    }

    /**
     * Near `LocalDate.MAX` the months of a step can pass it while its days bring the value back, and
     * the progression goes on to the values the step ends on. Near `MIN`, months back and days forward
     * do the same.
     */
    @Test
    fun testLocalDateCountsContinueWhereAStepsMonthsPassTheLastDate() {
        assertCountMatches(LocalDate.of(999_997_365, 6, 1), LocalDate.of(999_999_999, 2, 14), "P1000M-30000D")
        assertCountMatches(LocalDate.of(999_998_309, 9, 9), LocalDate.MAX, "P2M-30D")
        assertCountMatches(LocalDate.of(999_999_999, 12, 1), LocalDate.MAX, "P1M-20D")
        assertCountMatches(LocalDate.MIN, LocalDate.of(-999_999_998, 1, 1), "P-1M40D")
        assertThat(countSteps(LocalDate.of(999_999_999, 12, 1), LocalDate.MAX, "P1M-20D".temporalAmount()))
            .isEqualTo(3.toBigInteger())
    }

    /** A step back below `min` ends the progression there, as stepping past `max` does. */
    @Test
    fun testLocalDateStepsBackOutOfTheRangeEndIt() {
        assertCountMatches(LocalDate.of(2024, 3, 31), LocalDate.of(2024, 12, 31), "P-1M")
        assertCountMatches(LocalDate.of(2024, 1, 31), LocalDate.of(2024, 12, 31), "P1M-31D")
    }

    /** `P1M-30D` takes January 29th back to itself, in a year that isn't a leap year. */
    @Test
    fun testLocalDateStepsThatDoNotMoveForwardAreNotCounted() {
        for (step in listOf("PT24H", "P0D", "-P1D", "P1Y-12M", "P1M-30D")) {
            assertThat(countSteps(LocalDate.MIN, LocalDate.MAX, step.temporalAmount()), step).isNull()
        }
    }

    @Test
    fun testLocalDateTimeCountsMatchTheValuesCreated() {
        assertCountMatches(LocalDateTime.of(2024, 1, 1, 0, 0), LocalDateTime.of(2024, 1, 2, 0, 0), "PT1H")
        assertCountMatches(LocalDateTime.of(2024, 1, 1, 0, 0), LocalDateTime.of(2024, 1, 1, 0, 0, 1), "PT0.25S")
        assertCountMatches(LocalDateTime.of(2024, 1, 1, 10, 0), LocalDateTime.of(2024, 3, 1, 9, 0), "P1D")
        assertCountMatches(LocalDateTime.of(999_999_999, 12, 31, 0, 0), LocalDateTime.MAX, "PT7H")
        val halfASecondPastMidnight = LocalDateTime.of(2024, 1, 1, 0, 0, 0, 500_000_000)
        assertCountMatches(halfASecondPastMidnight, LocalDateTime.of(2024, 1, 1, 0, 0, 1), "PT1S")
    }

    /** A step of months keeps the time of day, so a time after `max`'s rules out `max`'s own day. */
    @Test
    fun testLocalDateTimeCountsByCalendarStepsMatchTheValuesCreated() {
        assertCountMatches(LocalDateTime.of(2000, 1, 31, 10, 0), LocalDateTime.of(2900, 3, 31, 9, 0), "P1M")
        assertCountMatches(LocalDateTime.of(2000, 1, 31, 10, 0), LocalDateTime.of(2900, 3, 31, 11, 0), "P1M")
        assertCountMatches(LocalDateTime.of(2000, 1, 31, 10, 0), LocalDateTime.of(2900, 2, 28, 10, 0), "P1M")
        assertCountMatches(LocalDateTime.of(2024, 1, 31, 10, 0), LocalDateTime.of(2024, 6, 30, 9, 0), "P1M")
        assertCountMatches(LocalDateTime.of(2000, 1, 1, 10, 0), LocalDateTime.of(2500, 1, 1, 9, 0), "P1M")
        assertCountMatches(LocalDateTime.of(2000, 1, 31, 10, 0), LocalDateTime.of(3999, 12, 31, 9, 0), "P1M-1D")
        assertCountMatches(
            LocalDateTime.of(999_997_365, 6, 1, 15, 56),
            LocalDateTime.of(999_999_999, 2, 14, 19, 54),
            "P1000M-30000D"
        )
        val nearTheLastDate = LocalDateTime.of(999_999_999, 12, 1, 10, 0)
        assertCountMatches(nearTheLastDate, LocalDateTime.MAX, "P1M-20D")
        assertCountMatches(nearTheLastDate, LocalDateTime.of(999_999_999, 12, 23, 9, 0), "P1M-20D")
        assertThat(countSteps(nearTheLastDate, LocalDateTime.MAX, "P1M-20D".temporalAmount()))
            .isEqualTo(3.toBigInteger())
    }

    @Test
    fun testLocalDateTimeStepsThatDoNotMoveForwardAreNotCounted() {
        for (step in listOf("PT0S", "PT-1H", "P0D", "P1M-30D")) {
            assertThat(countSteps(LocalDateTime.MIN, LocalDateTime.MAX, step.temporalAmount()), step).isNull()
        }
    }

    @Test
    fun testInstantCountsMatchTheValuesCreated() {
        assertCountMatches(Instant.parse("2024-01-01T00:00:00Z"), Instant.parse("2024-01-02T00:00:00Z"), "PT1H")
        assertCountMatches(Instant.parse("2024-01-01T00:00:00Z"), Instant.parse("2025-01-01T00:00:00Z"), "P1D")
        assertCountMatches(Instant.parse("2024-01-01T00:00:00Z"), Instant.parse("2024-01-01T00:00:01Z"), "PT0.3S")
        assertCountMatches(Instant.MAX.minusSeconds(86_400), Instant.MAX, "PT5H")
        assertCountMatches(Instant.parse("2024-01-01T00:00:00.5Z"), Instant.parse("2024-01-01T00:00:01Z"), "PT1S")
    }

    @Test
    fun testInstantStepsThatDoNotMoveForwardOrThatItCannotTakeAreNotCounted() {
        for (step in listOf("PT0S", "-PT1H", "P0D", "P1M")) {
            assertThat(countSteps(Instant.MIN, Instant.MAX, step.temporalAmount()), step).isNull()
        }
    }

    @Test
    fun testLocalTimeCountsMatchTheValuesCreated() {
        assertCountMatches(LocalTime.of(0, 0), LocalTime.of(23, 59), "PT1H")
        assertCountMatches(LocalTime.of(0, 0), LocalTime.of(0, 0, 1), "PT0.25S")
        assertCountMatches(LocalTime.of(23, 0), LocalTime.MAX, "PT1M")
    }

    @Test
    fun testLocalTimeStepsThatDoNotMoveForwardOrThatItCannotTakeAreNotCounted() {
        for (step in listOf("P1D", "PT0S", "PT-1M")) {
            assertThat(countSteps(LocalTime.MIN, LocalTime.MAX, step.temporalAmount()), step).isNull()
        }
    }

    private fun assertCountMatches(min: LocalDate, max: LocalDate, step: String) {
        val created = LocalDateProgression(min, max, step.temporalAmount()).count()
        assertThat(countSteps(min, max, step.temporalAmount()), "$min..$max by $step").isEqualTo(created.toBigInteger())
    }

    private fun assertCountMatches(min: LocalDateTime, max: LocalDateTime, step: String) {
        val created = LocalDateTimeProgression(min, max, step.temporalAmount()).count()
        assertThat(countSteps(min, max, step.temporalAmount()), "$min..$max by $step").isEqualTo(created.toBigInteger())
    }

    private fun assertCountMatches(min: Instant, max: Instant, step: String) {
        val created = InstantProgression(min, max, step.temporalAmount()).count()
        assertThat(countSteps(min, max, step.temporalAmount()), "$min..$max by $step").isEqualTo(created.toBigInteger())
    }

    private fun assertCountMatches(min: LocalTime, max: LocalTime, step: String) {
        val created = LocalTimeProgression(min, max, step.temporalAmount()).count()
        assertThat(countSteps(min, max, step.temporalAmount()), "$min..$max by $step").isEqualTo(created.toBigInteger())
    }
}
