package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeRangeSource
import com.wesleyhome.test.jupiter.provider.countSteps
import com.wesleyhome.test.jupiter.step
import com.wesleyhome.test.jupiter.temporalAmount
import com.wesleyhome.test.jupiter.toLocalDateTime
import java.math.BigInteger
import java.time.LocalDateTime

internal class LocalDateTimeRangeDataProvider :
    AbstractAnnotatedDateTimeRangeDataProvider<LocalDateTime, LocalDateTimeRangeSource>() {
    override val formatPropertyName: String = "dateTimeFormat"

    override fun toList(min: LocalDateTime, max: LocalDateTime, increment: String): List<LocalDateTime> =
        (min..max step increment).toList()

    override fun count(min: LocalDateTime, max: LocalDateTime, increment: String): BigInteger? =
        countSteps(min, max, increment.temporalAmount())

    override fun convert(value: String, format: String): LocalDateTime = value.toLocalDateTime(format)

}
