package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.testkit.executeFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationCounts
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.platform.commons.PreconditionViolationException

class BlankDisplayNameTest {

    @Test
    fun testEmptyNameIsRejectedUpFront() {
        assertThat(executionFailure(Fixture::class.java, "emptyName"))
            .isInstanceOf(PreconditionViolationException::class)
            .hasMessage(
                "Configuration error: @GeneratedParametersTest on method " +
                    "[public final void ${Fixture::class.java.name}.emptyName(java.lang.String)] " +
                    "must be declared with a non-empty name."
            )
    }

    @Test
    fun testBlankNameIsRejectedBeforeAnyInvocationRuns() {
        val results = executeFixture(Fixture::class.java, "blankName")
        assertThat(results.testEvents().started().count()).isEqualTo(0L)
        assertThat(executionFailure(Fixture::class.java, "blankName"))
            .isInstanceOf(PreconditionViolationException::class)
    }

    /** Before, `""` failed the method and `y` never ran, with nothing in the report to say so. */
    @Test
    fun testABlankValueFallsBackToTheIndexAndLaterInvocationsRun() {
        assertThat(invocationNames(Fixture::class.java, "blankValue")).isEqualTo(listOf("x", "[2]", "[3]", "y"))
        assertThat(invocationCounts(Fixture::class.java, "blankValue")).isEqualTo(4L to 4L)
    }

    @Test
    fun testArgumentsOfAMethodWithNoGeneratedParametersFallBackToTheIndex() {
        assertThat(invocationNames(Fixture::class.java, "noGeneratedParameters")).isEqualTo(listOf("[1]"))
    }

    class Fixture {

        @GeneratedParametersTest(name = "")
        fun emptyName(@StringSource(["x"]) value: String) {
        }

        @GeneratedParametersTest(name = "   ")
        fun blankName(@StringSource(["x"]) value: String) {
        }

        @GeneratedParametersTest(name = "{0}")
        fun blankValue(@StringSource(["x", "", "\t", "y"]) value: String) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun noGeneratedParameters() {
        }
    }
}
