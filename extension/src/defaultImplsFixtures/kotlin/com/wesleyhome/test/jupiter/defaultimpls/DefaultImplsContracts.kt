package com.wesleyhome.test.jupiter.defaultimpls

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource

/**
 * Compiled with `-jvm-default=disable`, as Kotlin did by default before 2.2, so these methods are
 * abstract and only the implementing class has one JUnit can run. Driven by InterfaceBridgeTest.
 */
interface DefaultImplsContract<T> {
    val expected: List<T>

    @GeneratedParametersTest(name = "{arguments}")
    fun fromDefaultImpls(@ValuesFrom("values") value: T) {
        check(value in expected) { "received $value" }
    }
}

interface DefaultImplsOverride<T> : DefaultImplsContract<T> {
    @GeneratedParametersTest(name = "overridden {arguments}")
    override fun fromDefaultImpls(@ValuesFrom("values") value: T) {
    }
}

interface DefaultImplsShapes<T> {
    @GeneratedParametersTest(name = "{argumentsWithNames}")
    fun unannotated(@IntSource([1, 2]) count: Int, other: T) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    fun T.receiver(@LongSource([4]) amount: Amount?) {
        check(amount == null || amount == Amount(4)) { "received $amount" }
    }
}

interface DefaultImplsFilteredReceiver<T> {
    @GeneratedParametersTest(name = "{argumentsWithNames}")
    fun T.filteredReceiver(@IntSource([1, 2]) low: Int, @IntSource([1, 2]) high: Int) {
    }
}

abstract class FilteredBooleanReceiver : DefaultImplsFilteredReceiver<Boolean> {
    companion object {
        @JvmStatic
        fun filteredReceiver_filter(high: Int, low: Int): Boolean = low < high
    }
}

interface DefaultImplsWithNull<T> {
    @GeneratedParametersTest(name = "{arguments}")
    fun withNull(@WithNull @IntSource([1]) value: T) {
    }
}

interface DefaultImplsHyphenated<T> {
    @GeneratedParametersTest(name = "adds {arguments}")
    fun adds(@LongSource([1]) value: T) {
    }

    @GeneratedParametersTest(name = "adds-one {arguments}")
    fun `adds-one`(@LongSource([1]) value: T) {
    }
}

@JvmInline
value class Amount(val cents: Long)
