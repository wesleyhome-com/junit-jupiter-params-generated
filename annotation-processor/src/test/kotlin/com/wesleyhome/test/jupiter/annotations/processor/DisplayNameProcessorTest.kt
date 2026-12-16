package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

class DisplayNameProcessorTest {

    @Test
    fun testBlankNamesAreErrors() {
        assertThat(
            errorsFor(
                """@GeneratedParametersTest(name = "") fun empty(@IntRangeSource(min = 1, max = 2) a: Int) {}""",
                """@GeneratedParametersTest(name = " \t") fun blank() {}""",
                """@GeneratedParametersTest(strategy = GenerationStrategy.PAIRWISE, name = "") fun nameLast() {}"""
            )
        ).containsExactlyInAnyOrder(
            "@GeneratedParametersTest on [empty] must be declared with a non-empty name.",
            "@GeneratedParametersTest on [blank] must be declared with a non-empty name.",
            "@GeneratedParametersTest on [nameLast] must be declared with a non-empty name."
        )
    }

    /**
     * Only the name as declared is checked; one that formats blank for some values falls back at run
     * time. Another annotation's `name` is not this one's.
     */
    @Test
    fun testDefaultAndPlaceholderNamesCompile() {
        assertThat(
            errorsFor(
                """@GeneratedParametersTest fun defaulted(@IntRangeSource(min = 1, max = 2) a: Int) {}""",
                """@GeneratedParametersTest(name = "{arguments}") fun noArguments() {}""",
                """@GeneratedParametersTest(strategy = GenerationStrategy.PAIRWISE) fun otherArgument() {}""",
                """@Labeled(name = "") @GeneratedParametersTest fun otherAnnotation() {}"""
            )
        ).isEmpty()
    }

    private fun errorsFor(vararg functions: String): List<String> = processorErrors(
        """
        package fixtures

        import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
        import com.wesleyhome.test.jupiter.annotations.GenerationStrategy
        import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource

        annotation class Labeled(val name: String)

        class Sample {
            ${functions.joinToString("\n    ")}
        }
        """.trimIndent()
    )
}
