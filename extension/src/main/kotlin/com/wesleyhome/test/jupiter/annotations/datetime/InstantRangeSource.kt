package com.wesleyhome.test.jupiter.annotations.datetime

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.datetime.InstantRangeSourceDataProvider

/**
 * Used to provide a range of instants to a test. The range is inclusive of the min and max values. [min] and
 * [max] may be "MIN" or "MAX" for `Instant.MIN` or `Instant.MAX`.
 *
 * @param min The minimum value for the range. Should follow the ISO-8601 instant format e.g. "2022-01-01T00:00:00Z"
 * @param max The maximum value for the range. Should follow the ISO-8601 instant format e.g. "2022-01-01T00:00:00Z"
 * @param increment How much time to increment the value for each test. If [ascending] is false, this value will be
 * negated. The default value is 1 hour. Should follow the ISO-8601 duration format e.g. "PT1h" for
 * 1 hour, "PT30m" for 30 minutes, or be a period of days, such as "P1D". It has to be greater than zero.
 * Months and years, which vary in length, are refused.
 * @param ascending The direction the values will be generated. If true, the range will start with [min]
 * and increment until it reaches [max]. If false, the range will start with [max]
 * and decrement until it reaches [min].
 *
 * @sample examples.InstantRangeSource.example
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(InstantRangeSourceDataProvider::class)
@MustBeDocumented
annotation class InstantRangeSource(
    /**
     * The minimum value for the range. Should follow the ISO-8601 instant format e.g. "2022-01-01T00:00:00Z"
     */
    val min: String,
    /**
     * The maximum value for the range. Should follow the ISO-8601 instant format e.g. "2022-01-01T00:00:00Z"
     */
    val max: String,
    /**
     * How much time to increment the value for each test. If [ascending] is false, this value will be
     * negated. The default value is 1 hour. Should follow the ISO-8601 duration format e.g. "PT1h" for
     * 1 hour, "PT30m" for 30 minutes, or be a period of days, such as "P1D". It has to be greater than zero.
     * Months and years, which vary in length, are refused.
     */
    val increment: String = "PT1h",
    /**
     * The direction the values will be generated. If true, the range will start with [min]
     * and increment until it reaches [max]. If false, the range will start with [max]
     * and decrement until it reaches [min].
     */
    val ascending: Boolean = true
)
