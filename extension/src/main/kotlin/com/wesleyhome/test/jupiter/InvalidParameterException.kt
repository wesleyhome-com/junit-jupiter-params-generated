package com.wesleyhome.test.jupiter

import com.wesleyhome.test.jupiter.provider.TestParameter

class InvalidParameterException internal constructor(testParameter: TestParameter, reasons: List<String>) :
    RuntimeException(
        "Unable to find a suitable data provider for parameter [${testParameter.name}] with type " +
            "'${testParameter.type.qualifiedName}'" +
            if (reasons.isEmpty()) "" else reasons.joinToString("; ", prefix = ": ")
    ) {
    constructor(testParameter: TestParameter) : this(testParameter, emptyList())
}
