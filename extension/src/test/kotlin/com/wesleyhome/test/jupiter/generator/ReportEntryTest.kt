package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import assertk.assertions.matches
import com.wesleyhome.test.jupiter.GeneratedParametersReport
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationCounts
import com.wesleyhome.test.jupiter.testkit.reportEntries
import org.junit.jupiter.api.Test

/**
 * The display name is one string, gets truncated by report viewers, and nothing downstream can
 * query it. Report entries are the structured channel JUnit already provides.
 */
class ReportEntryTest {

    private val summary = GeneratedParametersReport.SUMMARY_PROPERTY
    private val values = GeneratedParametersReport.VALUES_PROPERTY

    @Test
    fun testSummaryIsPublishedByDefault() {
        assertThat(reportEntries(Fixture::class.java, "product")).isEqualTo(
            listOf(mapOf("generated.invocations" to "6", "generated.parameters" to "a=3 x b=2"))
        )
    }

    @Test
    fun testSummaryCanBeTurnedOff() {
        assertThat(reportEntries(Fixture::class.java, "product", summary to "false")).hasSize(0)
    }

    /** Six invocations would mean six entries, which is why this is not the default. */
    @Test
    fun testValuesAreNotPublishedByDefault() {
        val entries = reportEntries(Fixture::class.java, "product")
        assertThat(entries.none { it.keys.any { key -> key == "generated.a" } }).isTrue()
    }

    @Test
    fun testValuesArePublishedWhenEnabled() {
        val entries = reportEntries(Fixture::class.java, "product", summary to "false", values to "true")
        assertThat(entries).hasSize(6)
        assertThat(entries.first()).isEqualTo(mapOf("generated.a" to "1", "generated.b" to "1"))
        assertThat(entries.last()).isEqualTo(mapOf("generated.a" to "3", "generated.b" to "2"))
    }

    /** Parameters another resolver owns are not generated, so they are not reported either. */
    @Test
    fun testOnlyGeneratedParametersAreReported() {
        val entries = reportEntries(Fixture::class.java, "withResolvedParameter", summary to "false", values to "true")
        assertThat(entries).hasSize(2)
        assertThat(entries.first()).isEqualTo(mapOf("generated.value" to "1"))
    }

    /** A report entry value may not be blank, so the parameters key is omitted rather than empty. */
    @Test
    fun testSummaryForAMethodWithNoGeneratedParameters() {
        assertThat(reportEntries(Fixture::class.java, "noParameters"))
            .isEqualTo(listOf(mapOf("generated.invocations" to "1")))
    }

    /** The count is what was generated; filters remove some afterwards, so they are named too. */
    @Test
    fun testSummaryNamesTheFiltersWhenThereAreAny() {
        assertThat(reportEntries(ParameterFilterTest.Fixture::class.java, "ordered")).isEqualTo(
            listOf(
                mapOf(
                    "generated.invocations" to "9",
                    "generated.parameters" to "start=3 x end=3",
                    "generated.filters" to "startBeforeEnd"
                )
            )
        )
    }

    /** JUnit refused a blank value, which failed the invocation before the test body ran. */
    @Test
    fun testBlankValuesAreQuotedAndTheirInvocationsRun() {
        val enabled = arrayOf(summary to "false", values to "true")
        assertThat(reportEntries(Fixture::class.java, "blankValues", *enabled).map { it["generated.value"] })
            .isEqualTo(listOf("\"\"", "\" \"", "\"\\t\\n\\r\"", "\"\\u2003\"", "\u00A0", "x"))
        assertThat(invocationCounts(Fixture::class.java, "blankValues", *enabled)).isEqualTo(6L to 6L)
    }

    @Test
    fun testArraysAreReportedByContent() {
        assertThat(reportEntries(Fixture::class.java, "arrays", summary to "false", values to "true")).isEqualTo(
            listOf(mapOf("generated.ints" to "[1, 2, 3]", "generated.strings" to "[a, b]"))
        )
    }

    @Test
    fun testAThrowingOrNullToStringDoesNotFailTheInvocation() {
        val enabled = arrayOf(summary to "false", values to "true")
        val reported = reportEntries(Fixture::class.java, "awkwardToString", *enabled).map { it.getValue("generated.value") }
        assertThat(reported).hasSize(2)
        assertThat(reported[0]).matches(Regex("""${Regex.escape(Exploding::class.java.name)}@\p{XDigit}+"""))
        assertThat(reported[1]).isEqualTo("null")
        assertThat(invocationCounts(Fixture::class.java, "awkwardToString", *enabled)).isEqualTo(2L to 2L)
    }

    @Test
    fun testAMalformedFlagIsReported() {
        assertThat(executionFailure(Fixture::class.java, "product", summary to "yes please"))
            .isInstanceOf(IllegalArgumentException::class)
    }

    @Test
    fun testAMalformedValuesFlagIsReportedBeforeTheCeiling() {
        val failure = executionFailure(Fixture::class.java, "product", values to "maybe", MAX_PERMUTATIONS_PROPERTY to "5")
        assertThat(failure)
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("$values must be true or false, but was [maybe]")
    }

    @Test
    fun testAnInvalidParameterIsReportedBeforeAMalformedValuesFlag() {
        assertThat(executionFailure(Fixture::class.java, "invalidRange", values to "maybe"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("Min value [5] cannot be greater than max value [1]")
    }

    class Fixture {

        @GeneratedParametersTest(name = "{index}")
        fun invalidRange(@IntRangeSource(min = 5, max = 1) value: Int) {
        }

        @GeneratedParametersTest(name = "{index}")
        fun product(
            @IntRangeSource(min = 1, max = 3) a: Int,
            @IntRangeSource(min = 1, max = 2) b: Int
        ) {
        }

        @GeneratedParametersTest(name = "{index}")
        fun noParameters() {
        }

        @GeneratedParametersTest(name = "{index}")
        fun withResolvedParameter(
            @IntRangeSource(min = 1, max = 2) value: Int,
            testInfo: org.junit.jupiter.api.TestInfo
        ) {
        }

        @GeneratedParametersTest(name = "{index}")
        fun blankValues(@StringSource(["", " ", "\t\n\r", " ", " ", "x"]) value: String) {
        }

        @GeneratedParametersTest(name = "{index}")
        fun arrays(@ValuesFrom("ints") ints: IntArray, @ValuesFrom("strings") strings: Array<String>) {
        }

        @GeneratedParametersTest(name = "{index}")
        fun awkwardToString(@ValuesFrom("awkward") value: Any) {
        }

        companion object {
            @JvmStatic
            fun ints() = listOf(intArrayOf(1, 2, 3))

            @JvmStatic
            fun strings() = listOf(arrayOf("a", "b"))

            @JvmStatic
            fun awkward() = listOf(Exploding(), NullToString())
        }
    }

    class Exploding {
        override fun toString(): String = throw IllegalStateException("toString exploded")
    }
}
