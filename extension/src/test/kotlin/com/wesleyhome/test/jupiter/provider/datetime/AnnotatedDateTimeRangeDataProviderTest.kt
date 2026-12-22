package com.wesleyhome.test.jupiter.provider.datetime

import com.wesleyhome.test.jupiter.formatter
import com.wesleyhome.test.jupiter.propertyValue
import com.wesleyhome.test.jupiter.provider.AnnotatedParameterDataProviderTest
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.temporalAmount
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import java.time.format.DateTimeParseException

internal abstract class AnnotatedDateTimeRangeDataProviderTest
<P : AbstractAnnotatedDateTimeRangeDataProvider<T, A>, T : Comparable<T>, A : Annotation>
    : AnnotatedParameterDataProviderTest<P, T, A>() {
    open val defaultAscending: Boolean = true
    abstract val defaultIncrementString: String
    open val defaultDateFormatString: String = ""

    fun createAndAssertTestParameter(
        min: String,
        max: String,
        increment: String?,
        ascending: Boolean?,
        dateFormat: String? = null
    ) {
        val testParameter = testParameter(min, max, increment, ascending, dateFormat)
        assertParameters(testParameter, min, max, increment, ascending, dateFormat)
    }

    protected open fun testParameter(
        min: String,
        max: String,
        increment: String?,
        ascending: Boolean?,
        dateFormat: String?
    ) = createAnnotatedTestParameter(
        min,
        max,
        increment ?: defaultIncrementString,
        ascending ?: defaultAscending,
        dateFormat ?: defaultDateFormatString
    )

    protected fun assertParameters(
        testParameter: TestParameter,
        minString: String,
        maxString: String,
        incrementString: String?,
        ascendingNullable: Boolean?,
        dateFormatString: String?
    ) {
        val errorList = mutableListOf<String>()
        val dateFormat =
            try {
                val test = dateFormatString ?: defaultDateFormatString
                test.formatter()
                test
            } catch (e: Exception) {
                val message = "${sourceAndParameter(testParameter)}: invalid ${provider.formatPropertyName} " +
                    "[$dateFormatString]: ${e.message}"
                testCreateParameterOptionsDataWithException(testParameter) {
                    it.isInstanceOf(IllegalArgumentException::class.java).hasMessage(message)
                }
                assertThatThrownBy { provider.countParameterOptions(testParameter) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                    .hasMessage(message)
                return
            }

        val usingFormat = if (provider.formatPropertyName == null) "" else " using format [$dateFormat]"
        try {
            convert(minString, dateFormat)
        } catch (_: Exception) {
            errorList += "Unable to parse min string [$minString]$usingFormat"
        }
        try {
            convert(maxString, dateFormat)
        } catch (_: Exception) {
            errorList += "Unable to parse max string [$maxString]$usingFormat"
        }
        val (min: T, max: T) = if (errorList.isEmpty()) {
            val min = convert(minString, dateFormat)
            val max = convert(maxString, dateFormat)
            if (min > max) {
                errorList += "Min value [$minString] cannot be greater than max value [$maxString]"
            }
            min to max
        } else {
            val annotation = createTrueProvidesForTestParameter().annotations.first()
            val min = annotation.propertyValue<String>("min")
            val max = annotation.propertyValue<String>("max")
            val format = provider.formatPropertyName?.let { annotation.propertyValue<String>(it) }.orEmpty()
            convert(min, format) to convert(max, format)
        }
        val increment =
            try {
                val test = incrementString ?: defaultIncrementString
                test.temporalAmount()
                test
            } catch (_: DateTimeParseException) {
                errorList += "Unable to parse increment [$incrementString] into a duration or period"
                incrementString!!
            }
        val ascending = ascendingNullable ?: defaultAscending
        if (errorList.isEmpty()) {
            val expected = expectedList(min, max, increment)
                .let { if (ascending) it else it.reversed() }
            testCreateParameterOptionsData(testParameter, false) {
                it.isEqualTo(expected)
            }
            assertThat(provider.countParameterOptions(testParameter)).isEqualTo(expected.size.toBigInteger())
        } else {
            val message = "${sourceAndParameter(testParameter)}: " + errorList.joinToString(", ")
            testCreateParameterOptionsDataWithException(testParameter) {
                it.isInstanceOf(IllegalArgumentException::class.java)
                    .hasMessage(message)
            }
            assertThatThrownBy { provider.countParameterOptions(testParameter) }
                .isInstanceOf(IllegalArgumentException::class.java)
                .hasMessage(message)
        }
    }

    private fun sourceAndParameter(testParameter: TestParameter) =
        "@${testParameter.annotations.first().annotationClass.simpleName} on [${testParameter.name}]"

    override fun createTrueProvidesForTestParameter(): TestParameter =
        testParameter("2024-01-01 12:00", "2024-02-01 12:00", null, null, dateFormat = "yyyy-MM-dd HH:mm")

    abstract fun convert(valueString: String, format: String): T

    abstract fun expectedList(min: T, max: T, increment: String): List<T>
}

