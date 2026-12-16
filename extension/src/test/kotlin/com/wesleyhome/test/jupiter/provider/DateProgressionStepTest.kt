package com.wesleyhome.test.jupiter.provider

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import org.junit.jupiter.api.Test
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.util.Random

/**
 * A date steps by the days its period adds in all, rather than by the period's months and then its
 * days. Where adding the period doesn't throw the two are the same date, so only a range whose step
 * passes `LocalDate.MIN` or `MAX` part way can change: the progression used to end there.
 */
class DateProgressionStepTest {

    @Test
    fun testAStepWhoseMonthsPassTheLastDateGoesOnToWhereItEnds() {
        assertThat(dates(LocalDate.of(999_999_999, 12, 1), LocalDate.MAX, "P1M-20D")).containsExactly(
            LocalDate.of(999_999_999, 12, 1),
            LocalDate.of(999_999_999, 12, 12),
            LocalDate.of(999_999_999, 12, 23)
        )
        val min = LocalDateTime.of(999_999_999, 12, 1, 10, 0)
        assertThat(LocalDateTimeProgression(min, LocalDateTime.MAX, Period.parse("P1M-20D")).toList())
            .containsExactly(min, min.plusDays(11), min.plusDays(22))
    }

    @Test
    fun testAStepWhoseMonthsPassTheFirstDateGoesOnToWhereItEnds() {
        assertThat(dates(LocalDate.MIN, LocalDate.of(-999_999_999, 1, 31), "P-1M40D")).containsExactly(
            LocalDate.MIN,
            LocalDate.of(-999_999_999, 1, 10),
            LocalDate.of(-999_999_999, 1, 19),
            LocalDate.of(-999_999_999, 1, 28)
        )
    }

    @Test
    fun testAStepThatEndsPastTheLastDateStillEndsTheProgression() {
        assertThat(dates(LocalDate.of(999_999_999, 12, 20), LocalDate.MAX, "P1M-20D"))
            .containsExactly(LocalDate.of(999_999_999, 12, 20), LocalDate.of(999_999_999, 12, 31))
        assertThat(dates(LocalDate.MAX, LocalDate.MAX, "P1M-1D")).containsExactly(LocalDate.MAX)
    }

    @Test
    fun testAStepOfWholeCalendarCyclesMovesByThem() {
        assertThat(dates(LocalDate.of(2000, 1, 1), LocalDate.of(2800, 1, 1), "P400Y")).containsExactly(
            LocalDate.of(2000, 1, 1),
            LocalDate.of(2400, 1, 1),
            LocalDate.of(2800, 1, 1)
        )
    }

    @Test
    fun testAStepOfCalendarCyclesAndMoreFromALeapDayMovesByAll() {
        assertThat(dates(LocalDate.of(2000, 2, 29), LocalDate.of(3300, 1, 1), "P401Y1M1D")).containsExactly(
            LocalDate.of(2000, 2, 29),
            LocalDate.of(2401, 3, 30),
            LocalDate.of(2802, 5, 1),
            LocalDate.of(3203, 6, 2)
        )
    }

    @Test
    fun testOrdinaryDateRangesGiveTheSameValuesAsAddingThePeriod() {
        val random = Random(193)
        repeat(SAMPLES) {
            val min = LocalDate.ofEpochDay(random.nextLong(-ORDINARY_DAYS, ORDINARY_DAYS))
            val max = min.plusDays(random.nextLong(-10, 4000))
            val step = random.period()
            val added = addingThePeriod(min, max, step) { date, period -> date + period }
            assertThat(added.threw, "$min..$max by $step").isFalse()
            assertThat(LocalDateProgression(min, max, step).take(TAKEN), "$min..$max by $step").isEqualTo(added.values)
        }
    }

    @Test
    fun testOrdinaryDateTimeRangesGiveTheSameValuesAsAddingThePeriod() {
        val random = Random(1930)
        repeat(SAMPLES) {
            val time = LocalTime.ofSecondOfDay(random.nextLong(0, 86_400))
            val min = LocalDate.ofEpochDay(random.nextLong(-ORDINARY_DAYS, ORDINARY_DAYS)).atTime(time)
            val max = min.plusMinutes(random.nextLong(-100, 4000L * 1440))
            val step = random.period()
            val added = addingThePeriod(min, max, step) { dateTime, period -> dateTime + period }
            assertThat(added.threw, "$min..$max by $step").isFalse()
            assertThat(LocalDateTimeProgression(min, max, step).take(TAKEN), "$min..$max by $step")
                .isEqualTo(added.values)
        }
    }

    /** Near the first and last dates, the values agree up to the one whose step used to throw. */
    @Test
    fun testRangesNearTheFirstOrLastDateOnlyGoOnWhereAddingThePeriodThrew() {
        val random = Random(19300)
        var wentOn = 0
        repeat(SAMPLES) {
            val fromAnEnd = random.nextLong(0, 4000)
            val min = if (random.nextBoolean()) {
                LocalDate.MIN.plusDays(fromAnEnd)
            } else {
                LocalDate.MAX.minusDays(fromAnEnd)
            }
            val max = min.plusDays(random.nextLong(0, fromAnEnd + 1))
            val step = random.period()
            val added = addingThePeriod(min, max, step) { date, period -> date + period }
            val stepped = LocalDateProgression(min, max, step).take(TAKEN)
            if (added.threw) {
                assertThat(stepped.take(added.values.size), "$min..$max by $step").isEqualTo(added.values)
                if (stepped.size > added.values.size) wentOn++
            } else {
                assertThat(stepped, "$min..$max by $step").isEqualTo(added.values)
            }
        }
        assertThat(wentOn).isGreaterThan(0)
    }

    private fun dates(min: LocalDate, max: LocalDate, step: String) =
        LocalDateProgression(min, max, Period.parse(step)).take(TAKEN)

    private class Added<T>(val values: List<T>, val threw: Boolean)

    /** The progression as it was: each value plus the period, ending where adding it throws. */
    private fun <T : Comparable<T>> addingThePeriod(min: T, max: T, step: Period, plus: (T, Period) -> T): Added<T> {
        val values = mutableListOf<T>()
        var value = min
        while (value in min..max && values.size < TAKEN) {
            values += value
            value = try {
                plus(value, step)
            } catch (_: DateTimeException) {
                return Added(values, threw = true)
            }
        }
        return Added(values, threw = false)
    }

    /** Months and days of either sign, mixed or not, including steps that stall or go back. */
    private fun Random.period(): Period = Period.of(0, nextInt(-24, 37), nextInt(-60, 61))

    private companion object {
        const val SAMPLES = 5_000
        const val TAKEN = 60
        val ORDINARY_DAYS = LocalDate.of(100_000, 1, 1).toEpochDay()
    }
}
