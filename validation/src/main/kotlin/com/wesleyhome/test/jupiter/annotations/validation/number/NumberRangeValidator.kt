package com.wesleyhome.test.jupiter.annotations.validation.number

object NumberRangeValidator {

    fun validate(
        min: Number,
        max: Number,
        increment: Number?,
    ): List<String> {
        val errors = mutableListOf<String>()
        val finiteIncrement = increment?.finiteOrNull("Increment", errors)
        if (finiteIncrement != null && finiteIncrement <= 0) {
            errors.add("Increment must be greater than zero")
        }
        val finiteMin = min.finiteOrNull("Min value", errors)
        val finiteMax = max.finiteOrNull("Max value", errors)
        if (finiteMin != null && finiteMax != null && finiteMin > finiteMax) {
            errors.add("Min value [$min] cannot be greater than max value [$max]")
        }
        return errors.toList()
    }

    private fun Number.finiteOrNull(argument: String, errors: MutableList<String>): Number? {
        if (toDouble().isFinite()) return this
        errors.add("$argument [$this] must be a finite number")
        return null
    }
}

operator fun Number.compareTo(other: Number): Int {
    return this.toDouble().compareTo(other.toDouble())
}
