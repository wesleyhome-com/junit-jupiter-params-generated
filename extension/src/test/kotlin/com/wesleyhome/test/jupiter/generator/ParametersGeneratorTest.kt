package com.wesleyhome.test.jupiter.generator

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.size
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.CountableParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestModel
import com.wesleyhome.test.jupiter.provider.TestParameter
import org.junit.jupiter.api.Test
import java.math.BigInteger

class ParametersGeneratorTest {

    @Test
    fun testBooleanArguments() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(
                    name = "Parameter",
                    type = Boolean::class
                )
            )
        )

        val arguments = ParametersGenerator(testModel).arguments().toList()
        assertThat(arguments).size().isEqualTo(2)
    }

    @Test
    fun testInvalidSourceProvider() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(
                    name = "Parameter",
                    type = TestClass::class,
                    annotations = listOf(InvalidSourceProviderAnnotation())
                )
            )
        )
        assertFailure { ParametersGenerator(testModel).arguments() }
            .hasMessage("Unable to find a suitable data provider for parameter [Parameter] with type 'com.wesleyhome.test.jupiter.generator.TestClass': " +
                "@InvalidSourceProviderAnnotation's provider [com.wesleyhome.test.jupiter.generator.TestClass] isn't a " +
                "ParameterDataProvider")
    }

    @Test
    fun testSourceAnnotationOnUnsupportedTypeIsAnError() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(
                    name = "Parameter",
                    type = String::class,
                    annotations = listOf(IntRangeSource(min = 1, max = 10))
                )
            )
        )
        assertFailure { ParametersGenerator(testModel).arguments() }
            .hasMessage("Unable to find a suitable data provider for parameter [Parameter] with type 'kotlin.String': @IntRangeSource provides kotlin.Int")
    }

    @Test
    fun testUnrecognizedAnnotationLeavesParameterToOtherResolvers() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(
                    name = "Parameter",
                    type = TestClass::class,
                    annotations = listOf(InvalidAnnotation())
                )
            )
        )
        assertThat(ParametersGenerator(testModel).parameters).isEmpty()
    }

    @Test
    fun testUnannotatedUnsupportedTypeLeavesParameterToOtherResolvers() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(
                    name = "Parameter",
                    type = TestClass::class
                )
            )
        )
        assertThat(ParametersGenerator(testModel).parameters).isEmpty()
    }

    @Test
    fun testOnlyGeneratedParametersAreClaimed() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(name = "notOurs", type = TestClass::class),
                TestParameter(name = "flag", type = Boolean::class),
                TestParameter(name = "alsoNotOurs", type = TestClass::class),
            )
        )
        val generator = ParametersGenerator(testModel)
        assertThat(generator.parameters.map { it.index }).isEqualTo(listOf(1))
        assertThat(generator.arguments().toList().map { it.toList() })
            .isEqualTo(listOf(listOf(true), listOf(false)))
    }

    @Test
    fun testValuesAProviderCannotCountAreCreatedAndCounted() {
        val testModel = TestModel(
            testParameters = listOf(
                TestParameter(name = "value", type = Int::class, annotations = listOf(UncountedSource()))
            )
        )
        assertFailure { ParametersGenerator(testModel, maxPermutations = 2).arguments() }
            .hasMessage(
                "@GeneratedParametersTest would generate 3 invocations, above the maximum of 2: value=3. " +
                    "Reduce the generated values, or raise $MAX_PERMUTATIONS_PROPERTY."
            )
        assertThat(ParametersGenerator(testModel, maxPermutations = 3).arguments().toList().map { it.toList() })
            .isEqualTo(listOf(listOf(1), listOf(2), listOf(3)))
    }
}

class TestClass

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(UncountedSourceProvider::class)
annotation class UncountedSource

internal class UncountedSourceProvider :
    AbstractAnnotatedParameterDataProvider<Int, UncountedSource>(), CountableParameterDataProvider<Int> {

    override fun countParameterOptions(testParameter: TestParameter): BigInteger? = null

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(1, 2, 3)
}

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(TestClass::class)
annotation class InvalidSourceProviderAnnotation

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class InvalidAnnotation
