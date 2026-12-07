package com.wesleyhome.test.jupiter.provider

import java.math.BigInteger

/**
 * A provider that can count its values without creating them, so that the invocation ceiling refuses
 * a range too large to hold before it is built.
 */
internal interface CountableParameterDataProvider<T : Any> : ParameterDataProvider<T> {

    /** How many values [createParameterOptionsData] returns, or null when only creating them can tell. */
    fun countParameterOptions(testParameter: TestParameter): BigInteger?
}
