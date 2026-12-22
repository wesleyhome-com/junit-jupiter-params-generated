package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

/** Compiles real sources through the processor, so these are the warnings a build reports. */
class InferredNullWarningTest {

    @Test
    fun testANullableParameterWithASourceIsWarnedAbout() {
        assertThat(
            warningsFor(
                """@StringSource(["a"]) name: String?""",
                "@IntRangeSource(min = 1, max = 2) count: Int?",
                """@ValuesFrom("ints") value: Int?""",
                "@CustomSource custom: Int?"
            )
        ).containsExactlyInAnyOrder(
            *listOf("name", "count", "value", "custom").map {
                "[$it] gets a null case from its nullable type. Annotate it @WithNull; nulls inferred from the type " +
                    "will stop being generated in a future release."
            }.toTypedArray()
        )
    }

    @Test
    fun testANullAskedForWithWithNullIsNotWarnedAbout() {
        assertThat(
            warningsFor("""@StringSource(["a"]) @WithNull name: String?""", "@WithNull @CustomSource custom: Int?")
        ).isEmpty()
    }

    @Test
    fun testAParameterThatIsNotNullableIsNotWarnedAbout() {
        assertThat(warningsFor("""@StringSource(["a"]) name: String""", "@CustomSource custom: Int")).isEmpty()
    }

    @Test
    fun testANullableParameterAnotherResolverSuppliesIsNotWarnedAbout() {
        assertThat(warningsFor("info: TestInfo?", "@Label label: String?")).isEmpty()
    }

    @Test
    fun testAFunctionThatIsNotAGeneratedTestIsNotWarnedAbout() {
        assertThat(processorWarnings(sample("""fun helper(@StringSource(["a"]) name: String?) {}"""))).isEmpty()
    }

    private fun warningsFor(vararg parameters: String): List<String> =
        processorWarnings(sample("@GeneratedParametersTest fun test(${parameters.joinToString()}) {}"))

    private fun sample(function: String) = """
        package fixtures

        import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
        import com.wesleyhome.test.jupiter.annotations.StringSource
        import com.wesleyhome.test.jupiter.annotations.ValuesFrom
        import com.wesleyhome.test.jupiter.annotations.WithNull
        import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
        import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
        import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider
        import com.wesleyhome.test.jupiter.provider.TestParameter
        import org.junit.jupiter.api.TestInfo

        annotation class Label

        @SourceProvider(CustomProvider::class)
        annotation class CustomSource

        class CustomProvider : AbstractParameterDataProvider<Int>() {
            override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(1)
        }

        class Sample {
            $function

            companion object {
                fun ints(): List<Int> = listOf(1)
            }
        }
    """.trimIndent()
}
