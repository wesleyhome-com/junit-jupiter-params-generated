package com.wesleyhome.test.jupiter.annotations.datetime

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.datetime.LocalDateValueSourceDataProvider

/**
 * Annotation to indicate that the annotated LocalDate parameter should be populated with each value of the provided
 * [values] array, in order.
 *
 * @sample examples.LocalDateSource
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(LocalDateValueSourceDataProvider::class)
@MustBeDocumented
annotation class LocalDateSource(
    /**
     * The dates to use, in the order they run.
     * @return the array of dates
     * @see java.time.LocalDate.parse
     * @see java.time.format.DateTimeFormatter
     */
    val values: Array<String>,

    /**
     * The format to use when parsing the date string. "MIN" and "MAX" in [values] stand for `LocalDate.MIN` and
     * `LocalDate.MAX` in any format. The default format also accepts negative years, such as `-0500-03-15`.
     * @return the date format
     * @see java.time.format.DateTimeFormatter
     */
    val dateFormat: String = "yyyy-MM-dd"
)
