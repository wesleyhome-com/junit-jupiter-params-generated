package com.wesleyhome.test.jupiter.provider

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.step
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.temporal.UnsupportedTemporalTypeException

/** Stepping past a type's last value overflows it, so a range ending there has to stop first. */
class ProgressionsTest {

    @Test
    fun testLocalDateProgressionEndsAtMax() {
        assertThat((LocalDate.MAX.minusDays(1)..LocalDate.MAX step "P1d").toList())
            .containsExactly(LocalDate.MAX.minusDays(1), LocalDate.MAX)
    }

    @Test
    fun testLocalDateTimeProgressionEndsAtMax() {
        assertThat((LocalDateTime.MAX.minusHours(1)..LocalDateTime.MAX step "PT1h").toList())
            .containsExactly(LocalDateTime.MAX.minusHours(1), LocalDateTime.MAX)
    }

    @Test
    fun testInstantProgressionEndsAtMax() {
        assertThat((Instant.MAX.minusSeconds(3600)..Instant.MAX step "PT1h").toList())
            .containsExactly(Instant.MAX.minusSeconds(3600), Instant.MAX)
    }

    @Test
    fun testInstantProgressionEndsAtItsMaxAsBefore() {
        val start = Instant.parse("2024-01-01T00:00:00Z")
        assertThat((start..start.plusSeconds(9_000) step "PT1h").toList())
            .containsExactly(start, start.plusSeconds(3_600), start.plusSeconds(7_200))
    }

    /** Only overflow ends a progression quietly; a step the type cannot take is still an error. */
    @Test
    fun testUnsupportedStepStillThrows() {
        val start = Instant.parse("2024-01-01T00:00:00Z")
        assertFailure { (start..start.plusSeconds(86_400) step "P1m").toList() }
            .isInstanceOf(UnsupportedTemporalTypeException::class)
        val date = LocalDate.of(2024, 1, 1)
        assertFailure { LocalDateProgression(date, date.plusDays(2), Duration.ofHours(24)).toList() }
            .isInstanceOf(UnsupportedTemporalTypeException::class)
    }

    /** A step this large overflows the seconds count itself rather than the instant's range. */
    @Test
    fun testInstantProgressionEndsWhenTheStepOverflowsArithmetic() {
        assertThat((Instant.MAX..Instant.MAX step "PT${Long.MAX_VALUE}S").toList()).containsExactly(Instant.MAX)
    }

    /** `LocalTime` wraps at midnight, so the step after 23:00 lands back inside the range. */
    @Test
    fun testLocalTimeProgressionStopsAtMidnight() {
        assertThat((LocalTime.MIN..LocalTime.of(23, 30) step "PT1h").toList())
            .isEqualTo((0..23).map { LocalTime.of(it, 0) })
    }

    @Test
    fun testLocalTimeProgressionWithAStepLongerThanADay() {
        assertThat((LocalTime.of(1, 0)..LocalTime.of(23, 0) step "PT25h").toList()).containsExactly(LocalTime.of(1, 0))
    }

    @Test
    fun testLocalTimeProgressionWithANegativeStepStopsBeforeMidnight() {
        assertThat((LocalTime.MIN..LocalTime.of(5, 0) step "PT-1h").toList()).containsExactly(LocalTime.MIN)
    }

    @Test
    fun testLocalTimeProgressionEndsWhenTheStepOverflowsArithmetic() {
        assertThat((LocalTime.of(23, 0)..LocalTime.MAX step "PT${Long.MAX_VALUE}S").toList())
            .containsExactly(LocalTime.of(23, 0))
    }

    @Test
    fun testLocalTimeProgressionEndsAtMax() {
        assertThat((LocalTime.of(23, 0)..LocalTime.MAX step "PT1h").toList()).containsExactly(LocalTime.of(23, 0))
    }

    @Test
    fun testLocalTimeProgressionStillRejectsADateStep() {
        assertFailure { (LocalTime.MIN..LocalTime.MAX step "P1d").toList() }
            .isInstanceOf(UnsupportedTemporalTypeException::class)
    }

    @Test
    fun testProgressionGivesItsValuesToEveryIteration() {
        val dates = LocalDate.of(2024, 1, 1)..LocalDate.of(2024, 1, 3) step "P1d"
        val dateTimes = LocalDateTime.of(2024, 1, 1, 0, 0)..LocalDateTime.of(2024, 1, 1, 2, 0) step "PT1h"
        val times = LocalTime.of(9, 0)..LocalTime.of(11, 0) step "PT1h"
        val instants = Instant.parse("2024-01-01T00:00:00Z")..Instant.parse("2024-01-01T02:00:00Z") step "PT1h"
        listOf(dates, dateTimes, times, instants).forEach { progression ->
            val first = progression.toList()
            assertThat(first.size).isEqualTo(3)
            assertThat(progression.toList()).isEqualTo(first)
        }
    }

    @Test
    fun testProgressionWithMinAboveMaxIsEmpty() {
        assertThat((LocalDate.of(2024, 1, 2)..LocalDate.of(2024, 1, 1) step "P1d").toList()).isEmpty()
    }

    /**
     * From 2024-01-30, a month later is 2024-02-29, and 30 days before that is where it started. Only the
     * first 100 values are taken, so a missing check fails the test rather than filling the heap.
     */
    @Test
    fun testStepThatStopsMovingForwardFails() {
        assertFailure { (LocalDate.of(2024, 1, 1)..LocalDate.of(2024, 3, 1) step "P1M-30D").take(100) }
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("Increment [P1M-30D] must move each value forward, but takes [2024-01-30] to [2024-01-30]")
        val dateTimes = LocalDateTime.of(2024, 1, 1, 10, 0)..LocalDateTime.of(2024, 3, 1, 10, 0) step "P1M-30D"
        assertFailure { dateTimes.take(100) }
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(
                "Increment [P1M-30D] must move each value forward, but takes [2024-01-30T10:00] to [2024-01-30T10:00]"
            )
    }

    /** The counts find a stall by a value that isn't after the one before it, so the progression gives it. */
    @Test
    fun testProgressionGivesAValueAgainWhereAStepStalls() {
        val progression =
            LocalDateProgression(LocalDate.of(2024, 1, 29), LocalDate.of(2024, 3, 1), Period.parse("P1M-30D"))
        assertThat(progression.take(3))
            .containsExactly(LocalDate.of(2024, 1, 29), LocalDate.of(2024, 1, 30), LocalDate.of(2024, 1, 30))
    }

    @Test
    fun testZeroStepFailsRatherThanRepeating() {
        listOf(
            LocalDate.of(2024, 1, 1)..LocalDate.of(2024, 1, 3) step "P0D",
            LocalDateTime.of(2024, 1, 1, 0, 0)..LocalDateTime.of(2024, 1, 1, 2, 0) step "PT0S",
            LocalTime.of(9, 0)..LocalTime.of(11, 0) step "PT0S",
            Instant.parse("2024-01-01T00:00:00Z")..Instant.parse("2024-01-01T02:00:00Z") step "PT0S"
        ).forEach { progression ->
            assertFailure { progression.take(100) }.isInstanceOf(IllegalArgumentException::class)
        }
    }

    @Test
    fun testExhaustedProgressionThrowsNoSuchElement() {
        listOf(
            (LocalDate.MAX..LocalDate.MAX step "P1d").iterator(),
            (LocalDateTime.MAX..LocalDateTime.MAX step "PT1h").iterator(),
            (Instant.MAX..Instant.MAX step "PT1h").iterator(),
            (LocalTime.MAX..LocalTime.MAX step "PT1h").iterator()
        ).forEach { iterator ->
            iterator.next()
            assertThat(iterator.hasNext()).isFalse()
            assertFailure { iterator.next() }.isInstanceOf(NoSuchElementException::class)
        }
    }
}
