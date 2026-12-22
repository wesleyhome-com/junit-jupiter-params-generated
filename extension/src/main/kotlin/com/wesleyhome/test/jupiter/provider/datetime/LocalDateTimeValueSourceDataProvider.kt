package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateTimeSource
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.toLocalDateTime
import java.time.LocalDateTime

internal class LocalDateTimeValueSourceDataProvider :
    AbstractAnnotatedParameterDataProvider<LocalDateTime, LocalDateTimeSource>() {

    override fun createParameterOptionsData(testParameter: TestParameter): List<LocalDateTime?> {
        val localDateTimeSource = findAnnotation(testParameter)!!
        return localDateTimeSource.parseValues(
            testParameter, localDateTimeSource.values, LocalDateTimeSource::dateTimeFormat, String::toLocalDateTime
        )
    }
}
