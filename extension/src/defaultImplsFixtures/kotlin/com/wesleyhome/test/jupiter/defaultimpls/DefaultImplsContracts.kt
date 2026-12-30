package com.wesleyhome.test.jupiter.defaultimpls

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import java.util.concurrent.ConcurrentLinkedQueue

/** The test bodies that ran, with the values they received. */
object Bodies {
    private val ran = ConcurrentLinkedQueue<String>()

    fun ran(body: String, value: Any?) {
        ran += "$body ${if (value is Array<*>) value.contentToString() else value}"
    }

    fun drain(): List<String> = generateSequence { ran.poll() }.toList()
}

/**
 * Compiled with `-jvm-default=disable`, as Kotlin did by default before 2.2, so these methods are
 * abstract and only the implementing class has one JUnit can run. Driven by InterfaceBridgeTest.
 */
interface DefaultImplsContract<T> {
    @GeneratedParametersTest(name = "defaultImpls {arguments}")
    fun fromDefaultImpls(@ValuesFrom("values") value: T) = Bodies.ran("defaultImpls", value)
}

interface DefaultImplsOverride<T> : DefaultImplsContract<T> {
    @GeneratedParametersTest(name = "override {arguments}")
    override fun fromDefaultImpls(@ValuesFrom("values") value: T) = Bodies.ran("override", value)
}

interface DefaultImplsPairs<T> {
    @GeneratedParametersTest(name = "pair {arguments}")
    fun pair(@IntSource([1, 2]) low: T, @IntSource([1, 2]) high: T, unannotated: T) = Bodies.ran("pair", "$low, $high")
}

interface DefaultImplsHelper<T> {
    @GeneratedParametersTest(name = "helped defaultImpls {arguments}")
    fun helpedDefaultImpls(@ValuesFrom("values") value: T) = record(value)

    private fun record(value: T) = Bodies.ran("helped defaultImpls", value)
}

interface DefaultImplsNames<T> {
    @GeneratedParametersTest(name = "save {arguments}")
    fun save(@ValuesFrom("values") value: T) = Bodies.ran("save", value)

    @GeneratedParametersTest(name = "saveNullable {arguments}")
    fun saveNullable(@ValuesFrom("values") value: T) = Bodies.ran("saveNullable", value)
}

interface DefaultImplsWithNull<T> {
    @GeneratedParametersTest(name = "withNull defaultImpls {arguments}")
    fun withNullDefaultImpls(@WithNull @ValuesFrom("values") value: T) = Bodies.ran("withNull defaultImpls", value)
}

@JvmInline
value class Amount(val cents: Long)
