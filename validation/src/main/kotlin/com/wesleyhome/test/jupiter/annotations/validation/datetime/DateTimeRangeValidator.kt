package com.wesleyhome.test.jupiter.annotations.validation.datetime

import com.wesleyhome.test.jupiter.formatter
import com.wesleyhome.test.jupiter.temporalAmount
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.time.temporal.Temporal
import java.time.temporal.TemporalAmount
import kotlin.math.sign

object DateTimeRangeValidator {

    /**
     * @param dateFormat the format [parse] reads values with, or null for a type that has no format, such as
     * an ISO-8601 instant.
     */
    fun <T : Comparable<T>> validate(
        minString: String,
        maxString: String,
        increment: String?,
        dateFormat: String?,
        parse: (String) -> T
    ): List<String> {
        val errors = mutableListOf<String>()
        if (dateFormat != null) {
            try {
                dateFormat.formatter()
            } catch (e: Exception) {
                errors.add("Invalid date format: [$dateFormat]")
                return errors.toList()
            }
        }
        val usingFormat = dateFormat?.let { " using format [$it]" }.orEmpty()
        val min = try {
            parse(minString)
        } catch (e: DateTimeParseException) {
            errors.add("Unable to parse min string [$minString]$usingFormat")
            null
        }
        val max = try {
            parse(maxString)
        } catch (e: DateTimeParseException) {
            errors.add("Unable to parse max string [$maxString]$usingFormat")
            null
        }
        if (min != null && max != null && min > max) {
            errors.add("Min value [$minString] cannot be greater than max value [$maxString]")
        }
        if (increment != null) {
            val amount = try {
                increment.temporalAmount()
            } catch (e: DateTimeParseException) {
                errors.add("Unable to parse increment [$increment] into a duration or period")
                null
            }
            if (min != null && amount != null) {
                (unitError(min, increment, amount) ?: directionError(min, increment, amount))?.let(errors::add)
            }
        }
        return errors.toList()
    }

    private fun unitError(min: Any, increment: String, amount: TemporalAmount): String? {
        val (type, units) = when {
            min is LocalDate && amount !is Period -> "a LocalDate" to "days, weeks, months or years, such as P1D"
            min is LocalTime && amount !is Duration -> "a LocalTime" to "hours, minutes or seconds, such as PT1H"
            min is Instant && !amount.fitsAnInstant() -> "an Instant" to INSTANT_UNITS
            else -> return null
        }
        return "Increment [$increment] can't be added to $type: use $units"
    }

    private fun directionError(min: Any, increment: String, amount: TemporalAmount): String? {
        amount.direction()?.let { return if (it > 0) null else "Increment must be greater than zero" }
        // Only a LocalDate or a LocalDateTime takes a period with months, so only they get this far.
        val days = (amount as Period).daysAdded((min as? LocalDateTime)?.toLocalDate() ?: min as LocalDate)
        if (days > 0) {
            return null
        }
        val next = min.plusDaysOrNull(days)
        val moved = when {
            next != null -> "to [$next]"
            days == -1L -> "back 1 day"
            else -> "back ${-days} days"
        }
        return "Increment [$increment] must move each value forward, but takes [$min] $moved"
    }

    /**
     * 1 or -1 when every part of the amount moves a value the same way, 0 when none moves it, and null
     * for a period whose months and days pull apart, which moves some dates forward and others back.
     */
    private fun TemporalAmount.direction(): Int? {
        if (this !is Period) {
            return (this as Duration).compareTo(Duration.ZERO).sign
        }
        val months = toTotalMonths().sign
        return if (months * days.sign < 0) null else (months + days.sign).sign
    }

    /**
     * How many days the period moves [date], even where adding its months first, as `Period` does, would
     * pass `LocalDate.MIN` or `MAX` before its days bring the date back. The calendar repeats every 400
     * years, which are 146,097 days, so whole cycles of months count as that many days, and the rest are
     * added to the same date in a cycle near the year 2000.
     */
    private fun Period.daysAdded(date: LocalDate): Long {
        val start = date.withYear(2000 + date.year % YEARS_PER_CYCLE)
        val end = start.plusMonths(toTotalMonths() % MONTHS_PER_CYCLE)
        return toTotalMonths() / MONTHS_PER_CYCLE * DAYS_PER_CYCLE + ChronoUnit.DAYS.between(start, end) + days
    }

    private fun Any.plusDaysOrNull(days: Long): Any? =
        try {
            (this as Temporal).plus(days, ChronoUnit.DAYS)
        } catch (_: DateTimeException) {
            null
        }

    private const val YEARS_PER_CYCLE = 400
    private const val MONTHS_PER_CYCLE = 12L * YEARS_PER_CYCLE
    private const val DAYS_PER_CYCLE = 146_097L
}

internal const val INSTANT_UNITS = "days, hours, minutes or seconds, such as P1D or PT1H"

/** An `Instant` takes no months or years: their length depends on a calendar and a time zone it doesn't have. */
internal fun TemporalAmount.fitsAnInstant(): Boolean = this !is Period || toTotalMonths() == 0L
