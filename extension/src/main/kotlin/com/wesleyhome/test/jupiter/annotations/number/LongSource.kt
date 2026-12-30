package com.wesleyhome.test.jupiter.annotations.number

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.number.LongValueSourceDataProvider

/**
 * Annotation to indicate that the annotated long parameter should be populated with each value of the provided
 * [values] array, in order.
 *
 * @sample examples.LongSource
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(LongValueSourceDataProvider::class)
@MustBeDocumented
annotation class LongSource(val values: LongArray)
