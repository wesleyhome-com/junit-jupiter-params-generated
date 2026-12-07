package com.wesleyhome.test.jupiter.annotations.datetime

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.datetime.LocalDateRangeDataProvider

/**
 * Annotation to indicate that the annotated LocalDate parameter should be populated with a LocalDate range
 * from [min] to [max] with an [increment] step in the [ascending] direction. The default [increment] is 1 day.
 * The [increment] is an ISO-8601 period of days, weeks, months or years, such as `P2D` or `P1M`, and has to
 * move each date forward. The default [ascending] is true. [min] and [max] may be "MIN" or "MAX" for
 * `LocalDate.MIN` or `LocalDate.MAX`, in any format. The default [dateFormat] also accepts negative years, such as `-0500-03-15`.
 *
 * @sample examples.LocalDateRangeSource.example
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(LocalDateRangeDataProvider::class)
@MustBeDocumented
annotation class LocalDateRangeSource(
    val min: String,
    val max: String,
    val increment: String = "P1d",
    val ascending: Boolean = true,
    val dateFormat: String = "yyyy-MM-dd"
)
