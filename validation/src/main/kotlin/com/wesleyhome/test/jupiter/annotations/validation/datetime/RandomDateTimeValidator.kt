package com.wesleyhome.test.jupiter.annotations.validation.datetime

import com.wesleyhome.test.jupiter.temporalAmount
import java.time.Instant
import java.time.temporal.TemporalAmount

object RandomDateTimeValidator {

    fun <T> validate(
        minString: String,
        maxString: String,
        size: Int,
        useOffset: Boolean,
        typeConvert: (String) -> T,
        offsetConvert: (String) -> TemporalAmount
    ): List<String> = validate(minString, maxString, size, useOffset, typeConvert, offsetConvert) { _, _, _ -> null }

    fun validateInstant(
        parameterName: String,
        minString: String,
        maxString: String,
        size: Int,
        useOffset: Boolean
    ): List<String> =
        validate(minString, maxString, size, useOffset, Instant::parse, String::temporalAmount) { argument, value, offset ->
            if (offset.fitsAnInstant()) {
                null
            } else {
                "@RandomInstantSource on [$parameterName]: [$argument] offset [$value] can't be added to an Instant: " +
                    "use $INSTANT_UNITS"
            }
        }

    private fun <T> validate(
        minString: String,
        maxString: String,
        size: Int,
        useOffset: Boolean,
        typeConvert: (String) -> T,
        offsetConvert: (String) -> TemporalAmount,
        offsetError: (argument: String, value: String, offset: TemporalAmount) -> String?
    ): List<String> {
        val errors = mutableListOf<String>()
        if(minString.isBlank() ) {
            errors.add("Invalid [min] value: [$minString]")
        }
        if(maxString.isBlank()) {
            errors.add("Invalid [max] value: [$maxString]")
        }
        if(errors.isNotEmpty()) {
            return errors.toList()
        }
        listOf("min" to minString, "max" to maxString).forEach { (argument, value) ->
            if (useOffset) {
                val offset = try {
                    offsetConvert(value)
                } catch (_: Exception) {
                    errors.add("Invalid [$argument] offset value: [$value]")
                    null
                }
                offset?.let { offsetError(argument, value, it) }?.let(errors::add)
            } else {
                try {
                    typeConvert(value)
                } catch (_: Exception) {
                    errors.add("Invalid [$argument] value: [$value]")
                }
            }
        }
        if (size < 1) {
            errors.add("[size] must be greater than 0")
        }
        return errors.toList()
    }

}
