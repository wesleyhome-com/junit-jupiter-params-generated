package com.wesleyhome.test.jupiter.provider

import com.wesleyhome.test.jupiter.annotations.validation.datetime.daysAddedTo
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.temporal.TemporalAmount
import java.time.temporal.UnsupportedTemporalTypeException

internal class LocalDateTimeProgression(min: LocalDateTime, max: LocalDateTime, step: TemporalAmount) :
    Iterable<LocalDateTime> by TemporalProgression(min..max, { it.stepOrNull { value -> value.plusStep(step) } })

internal class LocalDateProgression(min: LocalDate, max: LocalDate, step: TemporalAmount) :
    Iterable<LocalDate> by TemporalProgression(min..max, { it.stepOrNull { value -> value.plusStep(step) } })

internal class LocalTimeProgression(min: LocalTime, max: LocalTime, step: TemporalAmount) :
    Iterable<LocalTime> by TemporalProgression(min..max, { it.plusWithinDay(step) })

internal class InstantProgression(min: Instant, max: Instant, step: TemporalAmount) :
    Iterable<Instant> by TemporalProgression(min..max, { it.stepOrNull { value -> value + step } })

/**
 * The values stepping gives, from the start of [range] until one leaves it. A step that doesn't move
 * a value forward gives it again, which the counts look for; creating the values refuses it.
 */
private class TemporalProgression<T : Comparable<T>>(
    private val range: ClosedRange<T>,
    private val plusStep: (T) -> T?
) : Iterable<T> {

    override fun iterator(): Iterator<T> = object : Iterator<T> {
        private var current: T? = range.start.takeIf { it in range }

        override fun hasNext(): Boolean = current != null

        override fun next(): T {
            val value = current ?: throw NoSuchElementException()
            current = plusStep(value)?.takeIf { it in range }
            return value
        }
    }
}

/**
 * Null once a step leaves what the type can hold, as one past `LocalDate.MAX` does, which ends the
 * progression. A step the type cannot take at all, such as a month on an `Instant`, still throws.
 */
private fun <T> T.stepOrNull(step: (T) -> T): T? =
    try {
        step(this)
    } catch (e: UnsupportedTemporalTypeException) {
        throw e
    } catch (_: DateTimeException) {
        null
    } catch (_: ArithmeticException) {
        null
    }

private val ONE_DAY: Duration = Duration.ofDays(1)

/** Null once a step reaches midnight, where `LocalTime` would wrap back to the start of the day. */
private fun LocalTime.plusWithinDay(step: TemporalAmount): LocalTime? {
    val elapsed = Duration.ofNanos(toNanoOfDay()).stepOrNull { it + Duration.from(step) } ?: return null
    return if (elapsed.isNegative || elapsed >= ONE_DAY) null else LocalTime.ofNanoOfDay(elapsed.toNanos())
}

/**
 * A period moves a date by its months first, which can pass `LocalDate.MIN` or `MAX` even where its
 * days bring the date back within them, so a period moves it by the days it adds in all instead.
 */
private fun LocalDate.plusStep(step: TemporalAmount): LocalDate =
    if (step is Period) plusDays(step.daysAddedTo(this)) else this + step

private fun LocalDateTime.plusStep(step: TemporalAmount): LocalDateTime =
    if (step is Period) plusDays(step.daysAddedTo(toLocalDate())) else this + step
