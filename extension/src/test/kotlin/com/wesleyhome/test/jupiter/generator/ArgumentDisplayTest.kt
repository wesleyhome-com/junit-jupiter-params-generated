package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.matches
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.testkit.invocationCounts
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test

/** Display names of values whose `toString()` doesn't describe them, run through the engine. */
class ArgumentDisplayTest {

    @Test
    fun testPrimitiveArraysAreNamedByContent() {
        assertThat(invocationNames(Fixture::class.java, "primitiveArrays"))
            .isEqualTo(listOf("[1] ints=[1, 2, 3], bytes=[4], chars=[a, b]"))
    }

    /** Before, the second invocation failed the method with the exception, and the third never ran. */
    @Test
    fun testAThrowingToStringDoesNotAbortTheRun() {
        assertThat(invocationCounts(Fixture::class.java, "throwingToString")).isEqualTo(3L to 3L)
        val names = invocationNames(Fixture::class.java, "throwingToString")
        assertThat(names).hasSize(3)
        assertThat(names[0]).isEqualTo("[1] value=fine")
        assertThat(names[1]).matches(Regex("""\[2] value=${Regex.escape(Exploding::class.java.name)}@\p{XDigit}+"""))
        assertThat(names[2]).isEqualTo("[3] value=also fine")
    }

    class Fixture {

        @GeneratedParametersTest
        fun primitiveArrays(
            @ValuesFrom("ints") ints: IntArray,
            @ValuesFrom("bytes") bytes: ByteArray,
            @ValuesFrom("chars") chars: CharArray
        ) {
        }

        @GeneratedParametersTest
        fun throwingToString(@ValuesFrom("values") value: Any) {
        }

        companion object {
            @JvmStatic
            fun ints() = listOf(intArrayOf(1, 2, 3))

            @JvmStatic
            fun bytes() = listOf(byteArrayOf(4))

            @JvmStatic
            fun chars() = listOf(charArrayOf('a', 'b'))

            @JvmStatic
            fun values() = listOf<Any>("fine", Exploding(), "also fine")
        }
    }

    class Exploding {
        override fun toString(): String = throw IllegalStateException("toString exploded")
    }
}
