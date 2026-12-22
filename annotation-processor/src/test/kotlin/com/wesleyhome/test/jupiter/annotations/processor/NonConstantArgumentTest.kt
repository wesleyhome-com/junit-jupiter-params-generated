package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Test

/** The compiler says what's wrong with these arguments, so its error has to be the only one a build reports. */
class NonConstantArgumentTest {

    @Test
    fun testANestedClassNamedWithAStringTemplate() {
        assertThat(errorsFor("@ValuesFrom(\"fixtures.Outer\$Nested#ints\") value: Int")).containsExactly(
            "Annotation argument must be a compile-time constant.",
            "Unresolved reference 'Nested'."
        )
    }

    @Test
    fun testAValuesFromReferenceTheCompilerRefuses() {
        assertThat(errorsFor("@ValuesFrom(notConst) value: Int")).containsExactly(NOT_CONST)
        assertThat(errorsFor("@ValuesFrom(1) value: Int"))
            .containsExactly("Argument type mismatch: actual type is 'Int', but 'String' was expected.")
        assertThat(errorsFor("@ValuesFrom value: Int")).containsExactly("No value passed for parameter 'value'.")
    }

    @Test
    fun testANonConstantRangeArgument() {
        listOf(
            "@IntRangeSource(min = one, max = 3) value: Int",
            "@IntRangeSource(min = 1, max = one) value: Int",
            "@IntRangeSource(min = 3, max = 1, increment = one) value: Int",
            "@LocalDateRangeSource(min = notConst, max = \"2024-01-02\") value: LocalDate",
            "@LocalDateRangeSource(min = \"01/01/2024\", max = \"02/01/2024\", dateFormat = notConst) value: LocalDate"
        ).forEach { assertThat(errorsFor(it), it).containsExactly(NOT_CONST) }
    }

    @Test
    fun testNonConstantArgumentsInJava() {
        listOf(
            "@ValuesFrom(notConst) int value",
            "@IntRangeSource(min = 1, max = one) int value",
            "@LocalDateRangeSource(min = \"01/01/2024\", max = \"02/01/2024\", dateFormat = notConst) LocalDate value"
        ).forEach { assertThat(errorsForJava(it), it).containsExactly("element value must be a constant expression") }
        assertThat(errorsForJava("@ValuesFrom int value")).containsExactly(
            "annotation @com.wesleyhome.test.jupiter.annotations.ValuesFrom is missing a default value for the element 'value'"
        )
    }

    /** Kotlin 2.5 made `trim` usable in a constant, and KSP 2.3.15 can't evaluate it. */
    @Test
    fun testAConstantKspCannotEvaluateCompiles() {
        assertThat(errorsFor("@ValuesFrom(\" ints \".trim()) value: Int")).isEmpty()
        assertThat(errorsFor("@LocalDateRangeSource(min = \" 2024-01-01 \".trim(), max = \"2024-01-02\") value: LocalDate"))
            .isEmpty()
    }

    private fun errorsFor(parameter: String): List<String> = processorErrors(
        """
        package fixtures

        $IMPORTS

        val one = 1
        val notConst = "ints"

        class Outer {
            object Nested {
                fun ints(): List<Int> = listOf(1)
            }
        }

        class Sample {
            @GeneratedParametersTest
            fun test($parameter) {}

            companion object {
                fun ints(): List<Int> = listOf(1)
            }
        }
        """.trimIndent()
    )

    private fun errorsForJava(parameter: String): List<String> = processorErrors(
        listOf(
            SourceFile.java(
                "JavaSample.java",
                """
                package fixtures;

                ${IMPORTS.lines().joinToString("\n") { "$it;" }}

                class JavaSample {
                    static int one = 1;
                    static String notConst = "ints";

                    @GeneratedParametersTest
                    void test($parameter) {}
                }
                """.trimIndent()
            )
        )
    )

    private companion object {
        const val NOT_CONST = "Only 'const val' can be used in constant expressions."

        val IMPORTS = """
            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.ValuesFrom
            import com.wesleyhome.test.jupiter.annotations.datetime.LocalDateRangeSource
            import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
            import java.time.LocalDate
        """.trimIndent()
    }
}
