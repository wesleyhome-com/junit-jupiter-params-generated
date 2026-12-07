package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.annotations.datetime.InstantRangeSource
import com.wesleyhome.test.jupiter.provider.countSteps
import com.wesleyhome.test.jupiter.step
import com.wesleyhome.test.jupiter.temporalAmount
import com.wesleyhome.test.jupiter.toInstant
import java.math.BigInteger
import java.time.Instant

internal class InstantRangeSourceDataProvider : AbstractAnnotatedDateTimeRangeDataProvider<Instant, InstantRangeSource>() {
    override fun toList(
        min: Instant,
        max: Instant,
        increment: String
    ): List<Instant> =
        (min..max step increment).toList()

    override fun count(min: Instant, max: Instant, increment: String): BigInteger? =
        countSteps(min, max, increment.temporalAmount())

    override fun convert(value: String, format: String): Instant = value.toInstant()
}
