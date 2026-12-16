package com.wesleyhome.test.jupiter.generator

import assertk.all
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.TooManyPermutationsException
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.datetime.InstantRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.RandomInstantSource
import com.wesleyhome.test.jupiter.annotations.number.DoubleRangeSource
import com.wesleyhome.test.jupiter.annotations.number.FloatRangeSource
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongRangeSource
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationCounts
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class CardinalityGuardTest {

    @Test
    fun testProductAboveTheCeilingIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to "50"))
            .isInstanceOf(TooManyPermutationsException::class)
            .hasMessage(
                "@GeneratedParametersTest would generate 100 invocations, above the maximum of 50: " +
                    "a=10 x b=10. Reduce the generated values, or raise $MAX_PERMUTATIONS_PROPERTY."
            )
    }

    @Test
    fun testProductAtTheCeilingIsAllowed() {
        assertThat(invocationCounts(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to "100"))
            .isEqualTo(100L to 100L)
    }

    /**
     * The largest test in this repository generates 12,099 invocations, so the shipped default has
     * to clear that comfortably or it would fail suites that run today.
     */
    @Test
    fun testDefaultCeilingAllowsAnOrdinarySuite() {
        assertThat(invocationCounts(Fixture::class.java, "product")).isEqualTo(100L to 100L)
    }

    @Test
    fun testAProductTooLargeToCountIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "uncountable"))
            .isInstanceOf(TooManyPermutationsException::class)
            .hasMessage(
                "@GeneratedParametersTest would generate more invocations than can be counted, " +
                    "above the maximum of 1000000: " +
                    (1..10).joinToString(" x ") { "v$it=1000000" } +
                    ". Reduce the generated values, or raise $MAX_PERMUTATIONS_PROPERTY."
            )
    }

    @Test
    fun testAMalformedCeilingIsReported() {
        val failure = executionFailure(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to "lots")
        assertThat(failure.message).isNotNull().all {
            contains(MAX_PERMUTATIONS_PROPERTY)
            contains("[lots]")
        }
    }

    @Test
    fun testABlankCeilingIsReportedAsNotANumber() {
        assertThat(executionFailure(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to " "))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("$MAX_PERMUTATIONS_PROPERTY must be a number, but was [ ]")
    }

    @Test
    fun testANegativeCeilingIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to "-5"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("$MAX_PERMUTATIONS_PROPERTY must be at least 1, but was [-5]")
    }

    /** `junit-platform.properties` keeps trailing spaces, so the message shows the value as written. */
    @Test
    fun testAPaddedNegativeCeilingIsRefusedAsWritten() {
        assertThat(executionFailure(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to " -5 "))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("$MAX_PERMUTATIONS_PROPERTY must be at least 1, but was [ -5 ]")
    }

    /** Every test generates at least one invocation, so a ceiling of zero would fail them all. */
    @Test
    fun testAZeroCeilingIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to "0"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("$MAX_PERMUTATIONS_PROPERTY must be at least 1, but was [0]")
    }

    @Test
    fun testACeilingOfOneAllowsASingleInvocation() {
        assertThat(invocationCounts(Fixture::class.java, "single", MAX_PERMUTATIONS_PROPERTY to "1"))
            .isEqualTo(1L to 1L)
    }

    @Test
    fun testTheLargestCeilingIsAllowed() {
        val largest = Long.MAX_VALUE.toString()
        assertThat(invocationCounts(Fixture::class.java, "product", MAX_PERMUTATIONS_PROPERTY to largest))
            .isEqualTo(100L to 100L)
    }

    @Test
    fun testAnIntRangeTooLargeToHoldIsRefused() {
        assertRefused("intRange", "2147483648 invocations", "value" to "2147483648")
    }

    @Test
    fun testALongRangeTooLargeToCountIsRefused() {
        assertRefused("longRange", "more invocations than can be counted", "value" to "9223372036854775808")
    }

    @Test
    fun testTheWholeLongRangeIsCountedWithoutWrappingAround() {
        assertRefused("wholeLongRange", "more invocations than can be counted", "value" to "18446744073709551616")
    }

    @Test
    fun testADoubleRangeWithATinyIncrementIsRefused() {
        assertRefused("doubleRange", "1000000001 invocations", "value" to "1000000001")
    }

    @Test
    fun testAFloatRangeWithATinyIncrementIsRefused() {
        assertRefused("floatRange", "10000001 invocations", "value" to "10000001")
    }

    @Test
    fun testEveryLocalDateIsRefused() {
        assertRefused("localDateRange", "730484999634 invocations", "date" to "730484999634")
    }

    @Test
    fun testEveryMonthOfEveryLocalDateIsRefused() {
        assertRefused("monthlyLocalDateRange", "23999999988 invocations", "date" to "23999999988")
    }

    /** A month on and a day back still moves every date forward, so it is counted too. */
    @Test
    fun testEveryMonthLessADayOfEveryLocalDateIsRefused() {
        assertRefused("monthLessADayLocalDateRange", "24834999988 invocations", "date" to "24834999988")
    }

    @Test
    fun testEveryHourOfEveryLocalDateTimeIsRefused() {
        assertRefused("localDateTimeRange", "17531639991216 invocations", "dateTime" to "17531639991216")
    }

    @Test
    fun testEveryMicrosecondOfADayIsRefused() {
        assertRefused("localTimeRange", "86340000001 invocations", "time" to "86340000001")
    }

    @Test
    fun testEveryHourOfEveryInstantIsRefused() {
        assertRefused("instantRange", "17531640008784 invocations", "instant" to "17531640008784")
    }

    @Test
    fun testAHugeRangeIsCountedIntoTheProduct() {
        assertRefused(
            "hugeRangeThenSmallRange",
            "730484999634000 invocations",
            "date" to "730484999634",
            "value" to "1000"
        )
    }

    @Test
    fun testTheNullOfANullableHugeRangeIsCounted() {
        assertRefused("nullableIntRange", "2147483649 invocations", "value" to "2147483649")
    }

    @Test
    fun testAHugeRangeForAValueClassIsRefused() {
        assertRefused("valueClassRange", "more invocations than can be counted", "money" to "9223372036854775808")
    }

    @Test
    fun testARandomSourceWithAHugeSizeIsRefused() {
        assertRefused("hugeRandomInstants", "2147483647 invocations", "instant" to "2147483647")
    }

    /** An offset range is counted from its size alone, and the null of a nullable parameter with it. */
    @Test
    fun testANullableOffsetRandomSourceWithAHugeSizeIsRefused() {
        assertRefused("hugeOffsetRandomInstants", "2147483648 invocations", "instant" to "2147483648")
    }

    @Test
    fun testARandomSourceIsCountedIntoTheProduct() {
        assertRefused("randomInstantsTimesARange", "1001000 invocations", "instant" to "1001", "value" to "1000")
    }

    @Test
    fun testAnInvalidRandomSourceAfterAHugeRangeIsReportedFirst() {
        assertThat(executionFailure(HugeRangesFixture::class.java, "hugeRangeThenInvalidRandomInstants"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("[size] must be greater than 0")
    }

    /** Every parameter's own error still comes before the ceiling, as when every range was built first. */
    @Test
    fun testAnInvalidParameterAfterAHugeRangeIsReportedFirst() {
        assertThat(executionFailure(HugeRangesFixture::class.java, "hugeRangeThenInvalidRange"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("Min value [5] cannot be greater than max value [1]")
    }

    @Test
    fun testEverySourceOnAParameterIsCountedAndGenerated() {
        assertThat(invocationNames(Fixture::class.java, "twoSources")).isEqualTo(listOf("1", "2", "5"))
        assertThat(executionFailure(Fixture::class.java, "twoSources", MAX_PERMUTATIONS_PROPERTY to "2"))
            .isInstanceOf(TooManyPermutationsException::class)
            .hasMessage(
                "@GeneratedParametersTest would generate 3 invocations, above the maximum of 2: " +
                    "value=3. Reduce the generated values, or raise $MAX_PERMUTATIONS_PROPERTY."
            )
    }

    /** Counted from its bounds, each range is -1021 values, and two of them multiply past the ceiling. */
    @Test
    fun testARangeWhoseMinIsAboveItsMaxIsRefusedBeforeItIsCounted() {
        assertThat(executionFailure(Fixture::class.java, "minsJustAboveMaxes"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("Min value [4611686018428412415] cannot be greater than max value [4611686018428411393]")
    }

    private fun assertRefused(methodName: String, total: String, vararg counts: Pair<String, String>) {
        assertThat(executionFailure(HugeRangesFixture::class.java, methodName))
            .isInstanceOf(TooManyPermutationsException::class)
            .hasMessage(
                "@GeneratedParametersTest would generate $total, above the maximum of 1000000: " +
                    counts.joinToString(" x ") { (name, count) -> "$name=$count" } +
                    ". Reduce the generated values, or raise $MAX_PERMUTATIONS_PROPERTY."
            )
    }

    /**
     * Each of these ranges used to be created in full before the ceiling was checked, which ran the
     * test JVM out of heap. They're refused now without being created, which is why these tests are
     * quick.
     */
    class HugeRangesFixture {

        @GeneratedParametersTest
        fun intRange(@IntRangeSource(min = 0, max = Int.MAX_VALUE) value: Int) {
        }

        @GeneratedParametersTest
        fun longRange(@LongRangeSource(min = 0, max = Long.MAX_VALUE) value: Long) {
        }

        @GeneratedParametersTest
        fun wholeLongRange(@LongRangeSource(min = Long.MIN_VALUE, max = Long.MAX_VALUE) value: Long) {
        }

        @GeneratedParametersTest
        fun doubleRange(@DoubleRangeSource(min = 0.0, max = 1.0, increment = 1e-9) value: Double) {
        }

        @GeneratedParametersTest
        fun floatRange(@FloatRangeSource(min = 0f, max = 1f, increment = 1e-7f) value: Float) {
        }

        @GeneratedParametersTest
        fun localDateRange(@LocalDateRangeSource(min = "MIN", max = "MAX") date: LocalDate) {
        }

        @GeneratedParametersTest
        fun monthlyLocalDateRange(@LocalDateRangeSource(min = "MIN", max = "MAX", increment = "P1M") date: LocalDate) {
        }

        @GeneratedParametersTest
        fun monthLessADayLocalDateRange(
            @LocalDateRangeSource(min = "MIN", max = "MAX", increment = "P1M-1D") date: LocalDate
        ) {
        }

        @GeneratedParametersTest
        fun localDateTimeRange(@LocalDateTimeRangeSource(min = "MIN", max = "MAX") dateTime: LocalDateTime) {
        }

        @GeneratedParametersTest
        fun localTimeRange(
            @LocalTimeRangeSource(min = "00:00", max = "23:59", increment = "PT0.000001S") time: LocalTime
        ) {
        }

        @GeneratedParametersTest
        fun instantRange(@InstantRangeSource(min = "MIN", max = "MAX") instant: Instant) {
        }

        @GeneratedParametersTest
        fun hugeRangeThenSmallRange(
            @LocalDateRangeSource(min = "MIN", max = "MAX") date: LocalDate,
            @IntRangeSource(min = 1, max = 1000) value: Int
        ) {
        }

        @GeneratedParametersTest
        fun nullableIntRange(@IntRangeSource(min = 0, max = Int.MAX_VALUE) value: Int?) {
        }

        @GeneratedParametersTest
        fun valueClassRange(@LongRangeSource(min = 0, max = Long.MAX_VALUE) money: Money) {
        }

        @GeneratedParametersTest
        fun hugeRangeThenInvalidRange(
            @IntRangeSource(min = 0, max = Int.MAX_VALUE) first: Int,
            @IntRangeSource(min = 5, max = 1) second: Int
        ) {
        }

        @GeneratedParametersTest
        fun hugeRandomInstants(
            @RandomInstantSource(min = "2024-01-01T00:00:00Z", max = "2024-12-31T00:00:00Z", size = Int.MAX_VALUE)
            instant: Instant
        ) {
        }

        @GeneratedParametersTest
        fun hugeOffsetRandomInstants(
            @RandomInstantSource(min = "-P1D", max = "P1D", useOffset = true, size = Int.MAX_VALUE) instant: Instant?
        ) {
        }

        @GeneratedParametersTest
        fun randomInstantsTimesARange(
            @RandomInstantSource(min = "2024-01-01T00:00:00Z", max = "2024-12-31T00:00:00Z", size = 1001)
            instant: Instant,
            @IntRangeSource(min = 1, max = 1000) value: Int
        ) {
        }

        @GeneratedParametersTest
        fun hugeRangeThenInvalidRandomInstants(
            @IntRangeSource(min = 0, max = Int.MAX_VALUE) first: Int,
            @RandomInstantSource(min = "2024-01-01T00:00:00Z", max = "2024-12-31T00:00:00Z", size = 0) second: Instant
        ) {
        }
    }

    class Fixture {

        @GeneratedParametersTest
        fun single(@IntSource([7]) value: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun twoSources(@IntRangeSource(min = 1, max = 2) @IntSource([5]) value: Int) {
        }

        /** Each min is above its max by less than a Double can tell. */
        @GeneratedParametersTest
        fun minsJustAboveMaxes(
            @LongRangeSource(min = 4611686018428412415, max = 4611686018428411393) a: Long?,
            @LongRangeSource(min = 4611686018428412415, max = 4611686018428411393) b: Long?
        ) {
        }

        @GeneratedParametersTest
        fun product(
            @IntRangeSource(min = 1, max = 10) a: Int,
            @IntRangeSource(min = 1, max = 10) b: Int
        ) {
        }

        @GeneratedParametersTest
        @Suppress("LongParameterList")
        fun uncountable(
            @IntRangeSource(min = 1, max = 1_000_000) v1: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v2: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v3: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v4: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v5: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v6: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v7: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v8: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v9: Int,
            @IntRangeSource(min = 1, max = 1_000_000) v10: Int
        ) {
        }
    }
}
