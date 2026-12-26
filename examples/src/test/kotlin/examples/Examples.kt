package examples

import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isIn
import assertk.assertions.isLessThan
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.datetime.InstantRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.InstantSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeRangeSource
import com.wesleyhome.test.jupiter.annotations.datetime.LocalTimeSource
import com.wesleyhome.test.jupiter.annotations.datetime.RandomInstantSource
import com.wesleyhome.test.jupiter.annotations.number.DoubleRangeSource
import com.wesleyhome.test.jupiter.annotations.number.DoubleSource
import com.wesleyhome.test.jupiter.annotations.number.FloatRangeSource
import com.wesleyhome.test.jupiter.annotations.number.FloatSource
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongRangeSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

class IntRangeSource {

    /**
     * This will generate 300 tests with the values 1 to 300
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testIntRangeSource(@IntRangeSource(min = 1, max = 300) value: Int) {
        assertThat(value).isBetween(1, 300)
    }

    /**
     * This will generate 150 tests with the odd values from 1 to 299
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testIntRangeSourceWithIncrement(@IntRangeSource(min = 1, max = 300, increment = 2) value: Int) {
        assertThat(value).isBetween(1, 299)
        assertThat(value % 2).isEqualTo(1)
    }

    /**
     * This will generate 150 tests with the odd values from 299 down to 1
     * The values will be in descending order
     */
    @GeneratedParametersTest
    fun testIntRangeSourceWithIncrementDescending(
        @IntRangeSource(
            min = 1,
            max = 300,
            increment = 2,
            ascending = false
        ) value: Int
    ) {
        assertThat(value).isBetween(1, 299)
        assertThat(value % 2).isEqualTo(1)
    }
}

class LongRangeSource {

    /**
     * This will generate 300 tests with the values 1 to 300
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testLongRangeSource(@LongRangeSource(min = 1, max = 300) value: Long) {
        assertThat(value).isBetween(1L, 300L)
    }

    /**
     * This will generate 150 tests with the odd values from 1 to 299
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testLongRangeSourceWithIncrement(@LongRangeSource(min = 1, max = 300, increment = 2) value: Long) {
        assertThat(value).isBetween(1L, 299L)
        assertThat(value % 2).isEqualTo(1L)
    }

    /**
     * This will generate 150 tests with the odd values from 299 down to 1
     * The values will be in descending order
     */
    @GeneratedParametersTest
    fun testLongRangeSourceWithIncrementDescending(
        @LongRangeSource(
            min = 1,
            max = 300,
            increment = 2,
            ascending = false
        ) value: Long
    ) {
        assertThat(value).isBetween(1L, 299L)
        assertThat(value % 2).isEqualTo(1L)
    }
}

class DoubleRangeSource {

    /**
     * This will generate 599 tests with the values 1.0 to 300.0, incrementing by 0.5
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testDoubleRangeSource(@DoubleRangeSource(min = 1.0, max = 300.0) value: Double) {
        assertThat(value).isBetween(1.0, 300.0)
    }

    /**
     * This will generate 150 tests with the odd values from 1.0 to 299.0
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testDoubleRangeSourceWithIncrement(@DoubleRangeSource(min = 1.0, max = 300.0, increment = 2.0) value: Double) {
        assertThat(value).isBetween(1.0, 299.0)
        assertThat(value % 2).isEqualTo(1.0)
    }

    /**
     * This will generate 150 tests with the odd values from 299.0 down to 1.0
     * The values will be in descending order
     */
    @GeneratedParametersTest
    fun testDoubleRangeSourceWithIncrementDescending(
        @DoubleRangeSource(
            min = 1.0,
            max = 300.0,
            increment = 2.0,
            ascending = false
        ) value: Double
    ) {
        assertThat(value).isBetween(1.0, 299.0)
        assertThat(value % 2).isEqualTo(1.0)
    }
}

class FloatRangeSource {

    /**
     * This will generate 599 tests with the values 1.0 to 300.0, incrementing by 0.5
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testFloatRangeSource(@FloatRangeSource(min = 1.0F, max = 300.0F) value: Float) {
        assertThat(value).isBetween(1.0F, 300.0F)
    }

    /**
     * This will generate 300 tests with the values 1.0 to 300.0, incrementing by 1
     * The values will be in ascending order
     */
    @GeneratedParametersTest
    fun testFloatRangeSourceWithIncrement(
        @FloatRangeSource(
            min = 1.0F,
            max = 300.0F,
            increment = 1.0F
        ) value: Float
    ) {
        assertThat(value).isBetween(1.0F, 300.0F)
    }

    /**
     * This will generate 300 tests with the values 300.0 down to 1.0, decrementing by 1
     * The values will be in descending order
     */
    @GeneratedParametersTest
    fun testFloatRangeSourceWithIncrementDescending(
        @FloatRangeSource(
            min = 1.0F,
            max = 300.0F,
            increment = 1.0F,
            ascending = false
        ) value: Float
    ) {
        assertThat(value).isBetween(1.0F, 300.0F)
    }
}

class IntSource {

    /**
     * This will generate 4 tests with the values 1, 2, 3 and 5
     */
    @GeneratedParametersTest
    fun testIntSource(@IntSource(values = [1, 2, 3, 5]) value: Int) {
        assertThat(value).isIn(1, 2, 3, 5)
    }
}

class LongSource {

    /**
     * This will generate 4 tests with the values 1, 2, 3 and 5
     */
    @GeneratedParametersTest
    fun testLongSource(@LongSource(values = [1L, 2L, 3L, 5L]) value: Long) {
        assertThat(value).isIn(1L, 2L, 3L, 5L)
    }
}

class DoubleSource {

    /**
     * This will generate 4 tests with the values 1.0, 2.0, 3.0 and 5.0
     */
    @GeneratedParametersTest
    fun testDoubleSource(@DoubleSource(values = [1.0, 2.0, 3.0, 5.0]) value: Double) {
        assertThat(value).isIn(1.0, 2.0, 3.0, 5.0)
    }
}

class FloatSource {

    /**
     * This will generate 4 tests with the values 1.0, 2.0, 3.0 and 5.0
     */
    @GeneratedParametersTest
    fun testFloatSource(@FloatSource(values = [1.0f, 2.0f, 3.0f, 5.0f]) value: Float) {
        assertThat(value).isIn(1.0f, 2.0f, 3.0f, 5.0f)
    }
}

class StringSource {

    /**
     * This will generate 4 tests with the values "one", "two", "three" and "four"
     */
    @GeneratedParametersTest
    fun testStringSource(@StringSource(values = ["one", "two", "three", "four"]) value: String) {
        assertThat(value).isIn("one", "two", "three", "four")
    }
}

class LocalDateSource {

    /**
     * This will generate 5 tests with the values 2020-01-01, 2021-01-01, 2022-01-01, 2023-01-01 and 2024-01-01
     */
    @GeneratedParametersTest
    fun testLocalDateSource(
        @LocalDateSource(values = ["2020-01-01", "2021-01-01", "2022-01-01", "2023-01-01", "2024-01-01"])
        value: LocalDate
    ) {
        assertThat(value).isLessThan(LocalDate.now())
    }

    /**
     * This will generate 5 tests with the values 2020-01-01, 2021-01-01, 2022-01-01, 2023-01-01 and 2024-01-01
     * The values will be parsed using the format "MM/dd/yyyy"
     */
    @GeneratedParametersTest
    fun testLocalDateSourceWithFormat(
        @LocalDateSource(
            values = ["01/01/2020", "01/01/2021", "01/01/2022", "01/01/2023", "01/01/2024"],
            dateFormat = "MM/dd/yyyy"
        )
        value: LocalDate
    ) {
        assertThat(value).isLessThan(LocalDate.now())
    }

    /**
     * This will generate 3 tests with the values LocalDate.MIN, 2024-02-29 and LocalDate.MAX
     * "MIN" and "MAX" work in every date and time source except @RandomInstantSource, whatever the format
     */
    @GeneratedParametersTest
    fun testLocalDateSourceWithMinAndMax(@LocalDateSource(values = ["MIN", "2024-02-29", "MAX"]) value: LocalDate) {
        assertThat(value).isBetween(LocalDate.MIN, LocalDate.MAX)
    }
}

class LocalDateTimeSource {

    /**
     * This will generate 5 tests, from midnight on 2020-01-01 to 08:00 on 2024-01-01
     */
    @GeneratedParametersTest
    fun testLocalDateTimeSource(
        @LocalDateTimeSource(
            values = [
                "2020-01-01 00:00",
                "2021-01-01 02:00",
                "2022-01-01 04:00",
                "2023-01-01 06:00",
                "2024-01-01 08:00"
            ]
        )
        value: LocalDateTime
    ) {
        assertThat(value).isLessThan(LocalDateTime.now())
    }

    /**
     * This will generate 5 tests, from 00:00:01 on 2020-01-01 to 05:00:05 on 2024-01-01
     * The values will be parsed using the format "MM/dd/yyyy HH:mm:ss"
     */
    @GeneratedParametersTest
    fun testLocalDateTimeSourceWithFormat(
        @LocalDateTimeSource(
            values = [
                "01/01/2020 00:00:01",
                "01/01/2021 02:00:02",
                "01/01/2022 03:00:03",
                "01/01/2023 04:00:04",
                "01/01/2024 05:00:05"
            ],
            dateTimeFormat = "MM/dd/yyyy HH:mm:ss"
        )
        value: LocalDateTime
    ) {
        assertThat(value).isLessThan(LocalDateTime.now())
    }
}

class LocalTimeSource {

    /**
     * This will generate 5 tests with the values 00:00, 02:00, 04:00, 06:00 and 08:00
     */
    @GeneratedParametersTest
    fun testLocalTimeSource(
        @LocalTimeSource(
            values = [
                "00:00",
                "02:00",
                "04:00",
                "06:00",
                "08:00"
            ]
        )
        value: LocalTime
    ) {
        assertThat(value).isLessThan(LocalTime.parse("09:00"))
    }

    /**
     * This will generate 5 tests with the values 00:00:01, 02:00:02, 03:00:03, 04:00:04 and 05:00:05
     * The values will be parsed using the format "HH:mm:ss"
     */
    @GeneratedParametersTest
    fun testLocalTimeSourceWithFormat(
        @LocalTimeSource(
            values = [
                "00:00:01",
                "02:00:02",
                "03:00:03",
                "04:00:04",
                "05:00:05"
            ],
            timeFormat = "HH:mm:ss"
        )
        value: LocalTime
    ) {
        assertThat(value).isLessThan(LocalTime.parse("06:00"))
    }
}

class InstantSource {

    /**
     * This will generate 3 tests with the first instant of 2023, 2022 and 2021, in UTC
     */
    @GeneratedParametersTest
    fun testInstantSource(
        @InstantSource(
            values = [
                "2023-01-01T00:00:00.000Z",
                "2022-01-01T00:00:00.000Z",
                "2021-01-01T00:00:00.000Z"
            ]
        )
        value: Instant
    ) {
        assertThat(value).isLessThan(Instant.now())
    }
}

class RandomInstantSource {

    /**
     * This will generate 10 tests with random Instant values
     * between 2023-01-01T00:00:00.000Z and 2023-01-02T01:00:00.000Z
     */
    @GeneratedParametersTest
    fun testRandomInstantSourceWithInstant(
        @RandomInstantSource(
            size = 10,
            min = "2023-01-01T00:00:00.000Z",
            max = "2023-01-02T01:00:00.000Z"
        )
        value: Instant
    ) {
        assertThat(value).isBetween(
            Instant.parse("2023-01-01T00:00:00.000Z"),
            Instant.parse("2023-01-02T01:00:00.000Z")
        )
    }

    /**
     * This will generate 10 tests with random Instant values
     * between one and two hours after the current time
     * The current time is truncated to the minute, so a value can be up to a minute early
     */
    @GeneratedParametersTest
    fun testRandomInstantSourceWithOffset(
        @RandomInstantSource(
            size = 10,
            min = "PT1H",
            max = "PT2H",
            useOffset = true
        )
        value: Instant
    ) {
        val now = Instant.now()
        assertThat(value).isBetween(now.plus(59, ChronoUnit.MINUTES), now.plus(2, ChronoUnit.HOURS))
    }
}

class LocalDateRangeSource {

    /**
     * This will generate 10 tests with every date from 2023-01-01 to 2023-01-10 inclusive
     */
    @GeneratedParametersTest
    fun testLocalDateRangeSource(
        @LocalDateRangeSource(
            min = "2023-01-01",
            max = "2023-01-10"
        )
        value: LocalDate
    ) {
        assertThat(value).isBetween(
            LocalDate.parse("2023-01-01"),
            LocalDate.parse("2023-01-10")
        )
    }

    /**
     * This will generate 10 tests with every date from 2023-01-01 to 2023-01-10 inclusive
     * The min and max will be parsed using the format "MM/dd/yyyy"
     */
    @GeneratedParametersTest
    fun testLocalDateRangeSourceWithFormat(
        @LocalDateRangeSource(
            min = "01/01/2023",
            max = "01/10/2023",
            dateFormat = "MM/dd/yyyy"
        )
        value: LocalDate
    ) {
        assertThat(value).isBetween(
            LocalDate.parse("2023-01-01"),
            LocalDate.parse("2023-01-10")
        )
    }

    /**
     * This will generate 5 tests with every second date from 2023-01-01 to 2023-01-09
     * The min and max will be parsed using the format "MM/dd/yyyy"
     */
    @GeneratedParametersTest
    fun testLocalDateRangeSourceWithIncrement(
        @LocalDateRangeSource(
            min = "01/01/2023",
            max = "01/10/2023",
            dateFormat = "MM/dd/yyyy",
            increment = "P2d"
        )
        value: LocalDate
    ) {
        assertThat(value).isBetween(
            LocalDate.parse("2023-01-01"),
            LocalDate.parse("2023-01-09")
        )
    }
}

class LocalDateTimeRangeSource {

    /**
     * This will generate 224 tests, one for every hour
     * from 2023-01-01 12:00 to 2023-01-10 19:00 inclusive
     */
    @GeneratedParametersTest
    fun testLocalDateTimeRangeSource(
        @LocalDateTimeRangeSource(
            min = "2023-01-01 12:00",
            max = "2023-01-10 19:00"
        )
        value: LocalDateTime
    ) {
        assertThat(value).isBetween(
            LocalDateTime.parse("2023-01-01T12:00"),
            LocalDateTime.parse("2023-01-10T19:00")
        )
    }

    /**
     * This will generate 224 tests, one for every hour
     * from 2023-01-01 12:00 to 2023-01-10 19:00 inclusive
     * The min and max will be parsed using the format "MM/dd/yyyy HH:mm"
     */
    @GeneratedParametersTest
    fun testLocalDateTimeRangeSourceWithFormat(
        @LocalDateTimeRangeSource(
            min = "01/01/2023 12:00",
            max = "01/10/2023 19:00",
            dateTimeFormat = "MM/dd/yyyy HH:mm"
        )
        value: LocalDateTime
    ) {
        assertThat(value).isBetween(
            LocalDateTime.parse("2023-01-01T12:00"),
            LocalDateTime.parse("2023-01-10T19:00")
        )
    }

    /**
     * This will generate 19 tests, one for every 12 hours
     * from 2023-01-01 12:00 to 2023-01-10 12:00
     * The min and max will be parsed using the format "MM/dd/yyyy HH:mm"
     */
    @GeneratedParametersTest
    fun testLocalDateTimeRangeSourceWithIncrement(
        @LocalDateTimeRangeSource(
            min = "01/01/2023 12:00",
            max = "01/10/2023 19:00",
            dateTimeFormat = "MM/dd/yyyy HH:mm",
            increment = "PT12h"
        )
        value: LocalDateTime
    ) {
        assertThat(value).isBetween(
            LocalDateTime.parse("2023-01-01T12:00"),
            LocalDateTime.parse("2023-01-10T12:00")
        )
    }
}

class InstantRangeSource {

    /**
     * This will generate 217 tests, one for every hour
     * from 2023-01-01T00:00:00Z to 2023-01-10T00:00:00Z inclusive
     */
    @GeneratedParametersTest
    fun testInstantRangeSourceWithInstant(
        @InstantRangeSource(
            min = "2023-01-01T00:00:00.000Z",
            max = "2023-01-10T00:00:00.000Z",
        )
        value: Instant
    ) {
        assertThat(value).isBetween(
            Instant.parse("2023-01-01T00:00:00.000Z"),
            Instant.parse("2023-01-10T00:00:00.000Z")
        )
    }
}

class LocalTimeRangeSource {

    /**
     * This will generate 8 tests, one for every hour from 12:00 to 19:00 inclusive
     */
    @GeneratedParametersTest
    fun testLocalTimeRangeSource(
        @LocalTimeRangeSource(
            min = "12:00",
            max = "19:00"
        )
        value: LocalTime
    ) {
        assertThat(value).isBetween(
            LocalTime.parse("12:00"),
            LocalTime.parse("19:00")
        )
    }
}
