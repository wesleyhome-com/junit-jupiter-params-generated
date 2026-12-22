package com.wesleyhome.test.jupiter

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.datetime.RandomInstantSource
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.BeforeAllCallback
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The fixture's test is named after the instant and the local date its sources take as now. */
class GeneratedParametersClockTest {

    private val fixedAt = GeneratedParametersClock.FIXED_AT_PROPERTY to "2024-01-01T02:00:00Z"

    @Test
    fun testAClockSetForAClassIsUsedByItsTests() {
        assertThat(invocationNames(ClockSetFixture::class.java, "now")).containsExactly("2030-06-15T20:00:00Z, 2030-06-16")
    }

    @Test
    fun testAClockSetForAClassOverridesTheConfiguredOne() {
        assertThat(invocationNames(ClockSetFixture::class.java, "now", fixedAt, zone("America/New_York")))
            .containsExactly("2030-06-15T20:00:00Z, 2030-06-16")
    }

    @Test
    fun testTheConfiguredZoneDecidesTheLocalDate() {
        assertThat(invocationNames(Fixture::class.java, "now", fixedAt, zone("America/New_York")))
            .containsExactly("2024-01-01T02:00:00Z, 2023-12-31")
    }

    @Test
    fun testAFixedClockIsInUtcWithoutAConfiguredZone() {
        assertThat(invocationNames(Fixture::class.java, "now", fixedAt))
            .containsExactly("2024-01-01T02:00:00Z, 2024-01-01")
    }

    /** A properties file keeps the spaces at the end of a line. */
    @Test
    fun testSpacesAroundTheConfiguredInstantAndZoneAreIgnored() {
        val (property, instant) = fixedAt
        assertThat(invocationNames(Fixture::class.java, "now", property to "$instant ", zone("America/New_York ")))
            .containsExactly("2024-01-01T02:00:00Z, 2023-12-31")
    }

    @Test
    fun testAnInvalidZoneIsReported() {
        assertThat(executionFailure(Fixture::class.java, "now", fixedAt, zone("Mars/Olympus")))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("com.wesleyhome.test.jupiter.clock.zone must be a zone id, but was [Mars/Olympus]")
    }

    private fun zone(id: String) = GeneratedParametersClock.ZONE_PROPERTY to id

    open class Fixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun now(
            @RandomInstantSource(min = "P0D", max = "P0D", size = 1, useOffset = true) instant: Instant,
            @TodaySource today: LocalDate
        ) {
        }
    }

    @ExtendWith(SetsClock::class)
    class ClockSetFixture : Fixture()

    class SetsClock : BeforeAllCallback {
        override fun beforeAll(context: ExtensionContext) =
            GeneratedParametersClock.set(
                context,
                Clock.fixed(Instant.parse("2030-06-15T20:00:00Z"), ZoneOffset.ofHours(9))
            )
    }

    @Target(AnnotationTarget.VALUE_PARAMETER)
    @SourceProvider(TodayProvider::class)
    annotation class TodaySource

    class TodayProvider : AbstractParameterDataProvider<LocalDate>() {
        override fun createParameterOptionsData(testParameter: TestParameter): List<LocalDate> =
            listOf(LocalDate.now(testParameter.clock))
    }
}
