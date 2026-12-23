package com.wesleyhome.test.jupiter.annotations

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.StringValueSourceDataProvider

/**
 * Annotation to indicate that the annotated String parameter should be populated with each value of the provided
 * [values] array, in order.
 *
 * @sample examples.StringSource
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(StringValueSourceDataProvider::class)
@MustBeDocumented
annotation class StringSource(val values: Array<String>)
