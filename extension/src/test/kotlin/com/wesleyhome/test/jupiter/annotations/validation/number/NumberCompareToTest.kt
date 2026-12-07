package com.wesleyhome.test.jupiter.annotations.validation.number

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import org.junit.jupiter.api.Test

/** The validator no longer compares through this, but it's public in the published `validation` module. */
class NumberCompareToTest {

    @Test
    fun testComparesAcrossNumberTypesAsDoubles() {
        val one: Number = 1
        val oneAndAHalf: Number = 1.5f
        val two: Number = 2L
        assertThat(one.compareTo(oneAndAHalf)).isLessThan(0)
        assertThat(two.compareTo(oneAndAHalf)).isGreaterThan(0)
        assertThat(one.compareTo(1.0)).isEqualTo(0)
    }
}
