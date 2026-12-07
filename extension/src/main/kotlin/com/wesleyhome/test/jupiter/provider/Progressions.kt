package com.wesleyhome.test.jupiter.provider

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAmount
import java.time.temporal.UnsupportedTemporalTypeException

internal class LocalDateTimeProgression(min: LocalDateTime, max: LocalDateTime, step: TemporalAmount) :
    Iterable<LocalDateTime> by TemporalProgression(min, max, step, { it.stepOrNull { value -> value + step } })

internal class LocalDateProgression(min: LocalDate, max: LocalDate, step: TemporalAmount) :
    Iterable<LocalDate> by TemporalProgression(min, max, step, { it.stepOrNull { value -> value + step } })

internal class LocalTimeProgression(min: LocalTime, max: LocalTime, step: TemporalAmount) :
    Iterable<LocalTime> by TemporalProgression(min, max, step, { it.plusWithinDay(step) })

internal class InstantProgression(min: Instant, max: Instant, step: TemporalAmount) :
    Iterable<Instant> by TemporalProgression(min, max, step, { it.stepOrNull { value -> value + step } })

/**
 * Validation refuses a step that doesn't move [min] forward, but a period whose months and days pull
 * apart, such as `P1M-30D`, can move some dates forward and stall on others, so each step is checked.
 */
private class TemporalProgression<T : Comparable<T>>(
    private val min: T,
    private val max: T,
    private val step: TemporalAmount,
    private val plusStep: (T) -> T?
) : Iterable<T> {

    override fun iterator(): Iterator<T> = object : Iterator<T> {
        private var current: T? = min.takeIf { it <= max }

        override fun hasNext(): Boolean = current != null

        override fun next(): T {
            val value = current ?: throw NoSuchElementException()
            val following = plusStep(value)
            require(following == null || following > value) {
                "Increment [$step] must move each value forward, but takes [$value] to [$following]"
            }
            current = following?.takeIf { it <= max }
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
