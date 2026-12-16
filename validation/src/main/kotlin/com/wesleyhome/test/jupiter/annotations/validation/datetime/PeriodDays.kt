package com.wesleyhome.test.jupiter.annotations.validation.datetime

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/**
 * How many days the period moves [date], even where adding its months first, as `Period` does, would
 * pass `LocalDate.MIN` or `MAX` before its days bring the date back. The calendar repeats every 400
 * years, which are 146,097 days, so whole cycles of months count as that many days, and the rest are
 * added to the same date in a cycle near the year 2000. Wherever adding the period doesn't throw, the
 * date it gives is [date] plus these days.
 */
internal fun Period.daysAddedTo(date: LocalDate): Long {
    val start = date.withYear(2000 + date.year % YEARS_PER_CYCLE)
    val end = start.plusMonths(toTotalMonths() % MONTHS_PER_CYCLE)
    return toTotalMonths() / MONTHS_PER_CYCLE * DAYS_PER_CYCLE + ChronoUnit.DAYS.between(start, end) + days
}

private const val YEARS_PER_CYCLE = 400
private const val MONTHS_PER_CYCLE = 12L * YEARS_PER_CYCLE
private const val DAYS_PER_CYCLE = 146_097L
