package com.wesleyhome.test.jupiter.annotations.datetime

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.datetime.LocalDateTimeRangeDataProvider

/**
 * Annotation to indicate that the annotated LocalDateTime parameter should be populated with a LocalDateTime range
 * from [min] to [max] with an [increment] step in the [ascending] direction. The default [increment] is 1 hour.
 * The [increment] is an ISO-8601 duration, such as `PT30M`, or period, such as `P1M`, and has to move each value
 * forward. The default [ascending] is true. [min] and [max] may be "MIN" or "MAX" for
 * `LocalDateTime.MIN` or `LocalDateTime.MAX`, in any format. The default [dateTimeFormat] also accepts negative
 * years, such as `-0500-03-15 12:00`.
 *
 * @sample examples.LocalTimeRangeSource.example
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(LocalDateTimeRangeDataProvider::class)
@MustBeDocumented
annotation class LocalDateTimeRangeSource(
    val min: String,
    val max: String,
    val increment: String = "PT1h",
    val ascending: Boolean = true,
    val dateTimeFormat: String = "yyyy-MM-dd HH:mm"
)
