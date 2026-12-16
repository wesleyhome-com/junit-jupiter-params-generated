package com.wesleyhome.test.jupiter.provider.datetime

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.GeneratedParametersClock
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.datetime.RandomInstantSource
import com.wesleyhome.test.jupiter.annotations.validation.datetime.RandomDateTimeValidator
import com.wesleyhome.test.jupiter.temporalAmount
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import java.time.Instant

/** A month or year offset used to fail when the values were created, with java.time's `Unsupported unit: Months`. */
class RandomInstantOffsetUnitTest {

    private val fixedAt = GeneratedParametersClock.FIXED_AT_PROPERTY to "2024-01-01T00:00:00Z"

    @Test
    fun testMonthOffsetIsRefused() {
        assertFailsWith("monthMax", refused("max", "P1M"))
    }

    @Test
    fun testYearOffsetIsRefused() {
        assertFailsWith("yearMin", refused("min", "-P1Y"))
    }

    @Test
    fun testEachRefusedOffsetIsReportedWithTheOtherErrors() {
        assertFailsWith(
            "monthsOnBothAndNoSize",
            listOf(refused("min", "-P1Y2M"), refused("max", "P1M3D"), "[size] must be greater than 0")
                .joinToString("\n")
        )
    }

    @Test
    fun testAnUnparseableOffsetIsReportedAsBefore() {
        assertFailsWith("unparseableMinMonthMax", "Invalid [min] offset value: [soon]\n${refused("max", "P1M")}")
    }

    @Test
    fun testOffsetsAnInstantTakesStillRun() {
        assertThat(invocationNames(Fixture::class.java, "weeksAndHours", fixedAt)).hasSize(3)
        assertThat(invocationNames(Fixture::class.java, "yearLessTwelveMonths", fixedAt)).hasSize(3)
    }

    @Test
    fun testTheGenericValidatorDoesNotKnowTheTypeSoLeavesUnitsAlone() {
        val errors = RandomDateTimeValidator.validate("-P1M", "P1Y", 1, true, Instant::parse, String::temporalAmount)
        assertThat(errors).isEmpty()
        assertThat(RandomDateTimeValidator.validate("-P1M", "soon", 0, true, Instant::parse, String::temporalAmount))
            .containsExactly("Invalid [max] offset value: [soon]", "[size] must be greater than 0")
    }

    @Test
    fun testTheInstantValidatorChecksOnlyOffsets() {
        assertThat(
            RandomDateTimeValidator.validateInstant("value", "2024-01-01T00:00:00Z", "P1M", 1, false)
        ).containsExactly("Invalid [max] value: [P1M]")
    }

    private fun refused(argument: String, offset: String) =
        "@RandomInstantSource on [value]: [$argument] offset [$offset] can't be added to an Instant: " +
            "use days, hours, minutes or seconds, such as P1D or PT1H"

    private fun assertFailsWith(methodName: String, message: String) {
        assertThat(executionFailure(Fixture::class.java, methodName, fixedAt), methodName)
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(message)
    }

    class Fixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun monthMax(@RandomInstantSource(min = "-P1D", max = "P1M", size = 3, useOffset = true) value: Instant) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun yearMin(@RandomInstantSource(min = "-P1Y", max = "P1D", size = 3, useOffset = true) value: Instant) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun monthsOnBothAndNoSize(
            @RandomInstantSource(min = "-P1Y2M", max = "P1M3D", size = 0, useOffset = true) value: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun unparseableMinMonthMax(
            @RandomInstantSource(min = "soon", max = "P1M", size = 3, useOffset = true) value: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun weeksAndHours(
            @RandomInstantSource(min = "-P1W", max = "PT12H", size = 3, useOffset = true) value: Instant
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun yearLessTwelveMonths(
            @RandomInstantSource(min = "-P1D", max = "P1Y-12M", size = 3, useOffset = true) value: Instant
        ) {
        }
    }
}
