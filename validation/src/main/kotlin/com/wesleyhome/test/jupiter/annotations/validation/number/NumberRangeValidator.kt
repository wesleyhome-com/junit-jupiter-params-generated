package com.wesleyhome.test.jupiter.annotations.validation.number

import java.math.BigDecimal

object NumberRangeValidator {

    fun validate(
        min: Number,
        max: Number,
        increment: Number?,
    ): List<String> {
        val errors = mutableListOf<String>()
        val exactIncrement = increment?.exactly("Increment", errors)
        if (exactIncrement != null && exactIncrement.signum() <= 0) {
            errors.add("Increment must be greater than zero")
        }
        val exactMin = min.exactly("Min value", errors)
        val exactMax = max.exactly("Max value", errors)
        if (exactMin != null && exactMax != null && exactMin > exactMax) {
            errors.add("Min value [$min] cannot be greater than max value [$max]")
        }
        return errors.toList()
    }

    /**
     * The decimal the range providers step through, rather than the [Double] it widens to, which
     * can't tell apart longs beyond 2^53. Null, with an error naming [argument], for NaN and the
     * infinities, which have no decimal.
     */
    private fun Number.exactly(argument: String, errors: MutableList<String>): BigDecimal? {
        if (!toDouble().isFinite()) {
            errors.add("$argument [$this] must be a finite number")
            return null
        }
        return BigDecimal(toString())
    }
}

operator fun Number.compareTo(other: Number): Int {
    return this.toDouble().compareTo(other.toDouble())
}
