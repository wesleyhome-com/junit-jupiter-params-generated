package com.wesleyhome.test.jupiter.provider

import java.math.BigInteger
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneOffset
import java.time.temporal.TemporalAmount

// How many values each progression gives. Null where a value isn't after the one before it, or the
// step is one the type can't take: creating the values decides what those give, as it always has.

internal fun countSteps(min: Instant, max: Instant, step: TemporalAmount): BigInteger? =
    step.fixedLength()?.let { countFixedSteps(min.nanos(), max.nanos(), it.nanos()) }

internal fun countSteps(min: LocalDateTime, max: LocalDateTime, step: TemporalAmount): BigInteger? {
    step.fixedLength()?.let { return countFixedSteps(min.nanos(), max.nanos(), it.nanos()) }
    val lastDay = max.toLocalDate().toEpochDay() - if (min.toLocalTime() > max.toLocalTime()) 1 else 0
    return countCalendarSteps(step as Period, lastDay) {
        LocalDateTimeProgression(min, max, step).asSequence().map { it.toLocalDate().toEpochDay() }
    }
}

internal fun countSteps(min: LocalDate, max: LocalDate, step: TemporalAmount): BigInteger? = when {
    step !is Period -> null
    step.toTotalMonths() == 0L ->
        countFixedSteps(min.toEpochDay().toBigInteger(), max.toEpochDay().toBigInteger(), step.days.toBigInteger())
    else -> countCalendarSteps(step, max.toEpochDay()) {
        LocalDateProgression(min, max, step).asSequence().map { it.toEpochDay() }
    }
}

internal fun countSteps(min: LocalTime, max: LocalTime, step: TemporalAmount): BigInteger? =
    if (step is Duration) {
        countFixedSteps(min.toNanoOfDay().toBigInteger(), max.toNanoOfDay().toBigInteger(), step.nanos())
    } else {
        null
    }

private fun countFixedSteps(min: BigInteger, max: BigInteger, step: BigInteger): BigInteger? =
    if (step.signum() > 0) (max - min) / step + BigInteger.ONE else null

/** A period of days alone moves a date-time as far as that many 24-hour days. */
private fun TemporalAmount.fixedLength(): Duration? = when (this) {
    is Period -> if (toTotalMonths() == 0L) Duration.ofDays(days.toLong()) else null
    else -> Duration.from(this)
}

private const val DAYS_IN_400_YEARS = 146_097

/**
 * A step of months moves a date a different number of days each time, and a date clamped to the end
 * of a shorter month stays clamped, so only stepping tells where the values fall. But the Gregorian
 * calendar repeats every 400 years, and a step moves a date 400 years later the same way. So once a
 * value falls on the same day of that cycle as an earlier one, the values after it repeat those since
 * the earlier one, a whole number of cycles later, and are counted from them without stepping. Every
 * value up to then was after the one before it, so every value after it is too.
 *
 * [epochDays] are the progression's values, as days, which fall on or before [lastDay].
 */
private fun countCalendarSteps(step: Period, lastDay: Long, epochDays: () -> Sequence<Long>): BigInteger? {
    val firstIndexOfDayInCycle = HashMap<Int, Int>()
    val days = ArrayList<Long>()
    for (day in epochDays()) {
        if (days.isNotEmpty() && day <= days.last()) {
            return null
        }
        val earlier = firstIndexOfDayInCycle.putIfAbsent(Math.floorMod(day, DAYS_IN_400_YEARS), days.size)
        if (earlier != null) {
            val repeating = days.subList(earlier, days.size)
            val cycle = day - days[earlier]
            fun countUpTo(last: Long) = days.size + repeating.sumOf { Math.floorDiv(last - it, cycle) }
            val count = if (step.toTotalMonths() > 0) {
                minOf(countUpTo(lastDay), countUpTo(firstDayItsMonthsOverflow(step) - 1) + 1)
            } else {
                countUpTo(lastDay)
            }
            return count.toBigInteger()
        }
        days += day
    }
    return days.size.toBigInteger()
}

/**
 * Stepping from this day on throws once the months pass `LocalDate.MAX`, which ends the progression,
 * even where the step's negative days would have brought the value back on or before it.
 */
private fun firstDayItsMonthsOverflow(step: Period): Long =
    LocalDate.MAX.withDayOfMonth(1).minusMonths(step.toTotalMonths() - 1).toEpochDay()

private val NANOS_PER_SECOND: BigInteger = BigInteger.valueOf(1_000_000_000)

private fun nanos(seconds: Long, nanoOfSecond: Int): BigInteger =
    seconds.toBigInteger() * NANOS_PER_SECOND + nanoOfSecond.toBigInteger()

private fun Instant.nanos(): BigInteger = nanos(epochSecond, nano)

private fun LocalDateTime.nanos(): BigInteger = nanos(toEpochSecond(ZoneOffset.UTC), nano)

private fun Duration.nanos(): BigInteger = nanos(seconds, nano)
