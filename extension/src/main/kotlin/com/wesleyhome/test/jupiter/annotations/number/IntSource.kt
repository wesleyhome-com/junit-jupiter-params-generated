package com.wesleyhome.test.jupiter.annotations.number

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.number.IntValueSourceDataProvider

/**
 * Annotation to indicate that the annotated int parameter should be populated with each value of the provided
 * [values] array, in order.
 *
 * @sample examples.IntSource
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(IntValueSourceDataProvider::class)
@MustBeDocumented
annotation class IntSource(val values: IntArray)
