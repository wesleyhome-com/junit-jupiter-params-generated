package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

/**
 * Compiles real sources through the processor, so the bounds are the values the compiler hands it
 * for constants such as `Double.NaN`, rather than values a test writes down.
 */
class RangeAnnotationProcessorTest {

    @Test
    fun testNonFiniteArgumentsAreNamed() {
        assertThat(
            errorsFor(
                "@DoubleRangeSource(min = 0.0, max = Double.POSITIVE_INFINITY) a: Double",
                "@DoubleRangeSource(min = Double.NaN, max = 1.0) b: Double",
                "@DoubleRangeSource(min = 0.0, max = 1.0, increment = Double.NEGATIVE_INFINITY) c: Double",
                "@FloatRangeSource(min = 0.0f, max = 1.0f, increment = Float.NaN) d: Float"
            )
        ).containsExactlyInAnyOrder(
            "Max value [Infinity] must be a finite number",
            "Min value [NaN] must be a finite number",
            "Increment [-Infinity] must be a finite number",
            "Increment [NaN] must be a finite number"
        )
    }

    /** Both bounds widen to the same `Double`, 2^63, so comparing them as doubles found them equal. */
    @Test
    fun testLongMinAboveMaxPastTheMantissa() {
        assertThat(errorsFor("@LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 1) a: Long?"))
            .containsExactly("Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]")
    }

    /** The largest finite values are still values, so the check is for NaN and the infinities only. */
    @Test
    fun testExtremeFiniteBoundsCompile() {
        assertThat(
            errorsFor(
                "@DoubleRangeSource(min = -Double.MAX_VALUE, max = Double.MAX_VALUE, increment = 1e308) a: Double",
                "@FloatRangeSource(min = Float.MIN_VALUE, max = Float.MAX_VALUE, increment = Float.MAX_VALUE) b: Float",
                "@LongRangeSource(min = Long.MAX_VALUE - 1, max = Long.MAX_VALUE) c: Long",
                "@IntRangeSource(min = Int.MIN_VALUE, max = Int.MAX_VALUE, increment = Int.MAX_VALUE) d: Int"
            )
        ).isEmpty()
    }

    private fun errorsFor(vararg parameters: String): List<String> = processorErrors(
        """
        package fixtures

        import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
        import com.wesleyhome.test.jupiter.annotations.number.DoubleRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.FloatRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
        import com.wesleyhome.test.jupiter.annotations.number.LongRangeSource

        class Sample {
            @GeneratedParametersTest
            fun test(${parameters.joinToString()}) {}
        }
        """.trimIndent()
    )
}
