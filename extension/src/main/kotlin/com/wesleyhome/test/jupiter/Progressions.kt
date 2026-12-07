package com.wesleyhome.test.jupiter

import com.wesleyhome.test.jupiter.provider.InstantProgression
import com.wesleyhome.test.jupiter.provider.LocalDateProgression
import com.wesleyhome.test.jupiter.provider.LocalDateTimeProgression
import com.wesleyhome.test.jupiter.provider.LocalTimeProgression
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@JvmName("stepLocalDateTimes")
internal infix fun ClosedRange<LocalDateTime>.step(step: String): Iterable<LocalDateTime> =
    LocalDateTimeProgression(start, endInclusive, step.temporalAmount()).movingForward(step)

@JvmName("stepLocalDates")
internal infix fun ClosedRange<LocalDate>.step(step: String): Iterable<LocalDate> =
    LocalDateProgression(start, endInclusive, step.temporalAmount()).movingForward(step)

@JvmName("stepLocalTimes")
internal infix fun ClosedRange<LocalTime>.step(step: String): Iterable<LocalTime> =
    LocalTimeProgression(start, endInclusive, step.temporalAmount()).movingForward(step)

@JvmName("stepInstants")
internal infix fun ClosedRange<Instant>.step(step: String): Iterable<Instant> =
    InstantProgression(start, endInclusive, step.temporalAmount()).movingForward(step)

/**
 * Validation refuses an increment that doesn't move `min` forward, but a period whose months and days
 * pull apart, such as `P1M-30D`, can move some dates forward and then stop on a later one, which
 * stepping would give again forever.
 */
private fun <T : Comparable<T>> Iterable<T>.movingForward(increment: String): Iterable<T> = Iterable {
    var previous: T? = null
    this@movingForward.iterator().asSequence().onEach { value ->
        previous?.let {
            require(value > it) { "Increment [$increment] must move each value forward, but takes [$it] to [$value]" }
        }
        previous = value
    }.iterator()
}
