package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.InvalidParameterException
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.java.generic.JavaGenericFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver

/** Test parameters typed by a type parameter, as in a generic contract test that subclasses inherit. */
class TypeParameterTest {

    @Test
    fun testATypeParameterBoundByTheTestClassGeneratesForTheBoundType() {
        assertThat(invocationNames(IntContractFixture::class.java, "generated")).containsExactly("1", "2")
    }

    @Test
    fun testValuesFromOnABoundTypeParameter() {
        assertThat(invocationNames(IntContractFixture::class.java, "fromFunction")).containsExactly("7", "8")
    }

    @Test
    fun testABindingThroughAnIntermediateClassIsFollowed() {
        assertThat(invocationNames(IntThroughMiddleFixture::class.java, "generated")).containsExactly("1", "2")
    }

    @Test
    fun testAJavaGenericBaseClassIsBoundToo() {
        assertThat(invocationNames(JavaGenericFixture::class.java, "generatedT")).containsExactly("1", "2")
    }

    @Test
    fun testAnUnannotatedTypeParameterIsLeftToAnotherResolver() {
        assertThat(invocationNames(IntContractFixture::class.java, "resolvedByOthers")).containsExactly("1", "2")
        assertThat(invocationNames(MethodLevelFixture::class.java, "resolvedByOthers")).containsExactly("1", "2")
    }

    /** A Boolean parameter is generated without an annotation; a type parameter bound to Boolean isn't. */
    @Test
    fun testATypeParameterBoundToBooleanIsStillLeftToAnotherResolver() {
        assertThat(invocationNames(BooleanContractFixture::class.java, "resolvedByOthers")).containsExactly("1")
    }

    @Test
    fun testANullableTypeParameterOrWithNullAddsANullCase() {
        assertThat(invocationNames(IntContractFixture::class.java, "nullable")).containsExactly("1", "null")
        assertThat(invocationNames(IntContractFixture::class.java, "withNull")).containsExactly("1", "null")
    }

    @Test
    fun testAnUnboundTypeParameterTakesItsUpperBound() {
        assertThat(invocationNames(MethodLevelFixture::class.java, "boundedByInt")).containsExactly("3")
        assertThat(executionFailure(MethodLevelFixture::class.java, "unbounded"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [value] with type 'kotlin.Any': " +
                    "@IntSource provides kotlin.Int"
            )
    }

    /** A receiver or a context parameter comes first on the JVM; the value parameters after it are still bound. */
    @Test
    fun testATypeParameterAfterAReceiverOrAContextParameterIsBound() {
        assertThat(invocationNames(LeadingFixture::class.java, "receiver")).containsExactly("1", "2")
        assertThat(invocationNames(LeadingFixture::class.java, "inContext")).containsExactly("1", "2")
    }

    @Test
    fun testAnUnannotatedTypeParameterAfterAReceiverIsStillLeftToAnotherResolver() {
        assertThat(invocationNames(LeadingFixture::class.java, "flagAfterReceiver")).containsExactly("1", "2")
    }

    /** `F` is bound to Boolean, but a receiver or a context parameter is never generated, whatever its type. */
    @Test
    fun testAReceiverOrAContextParameterTypedByATypeParameterIsNotGenerated() {
        assertThat(invocationNames(LeadingFixture::class.java, "typedReceiver")).containsExactly("1", "2")
        assertThat(invocationNames(LeadingFixture::class.java, "typedContext")).containsExactly("1", "2")
    }

    class ObjectResolver : ParameterResolver {
        override fun supportsParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext) =
            parameterContext.parameter.type == Any::class.java

        override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Any =
            "resolved"
    }

    abstract class Contract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun generated(@IntSource([1, 2]) value: T) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun fromFunction(@ValuesFrom("values") value: T) {
        }

        @ExtendWith(ObjectResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun resolvedByOthers(@IntSource([1, 2]) count: Int, other: T) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullable(@IntSource([1]) value: T?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun withNull(@WithNull @IntSource([1]) value: T) {
        }
    }

    class IntContractFixture : Contract<Int>() {
        companion object {
            @JvmStatic
            fun values(): List<Int> = listOf(7, 8)
        }
    }

    abstract class Middle<U> : Contract<U>()

    class IntThroughMiddleFixture : Middle<Int>()

    @ExtendWith(ObjectResolver::class)
    abstract class FlagContract<T> {
        @GeneratedParametersTest(name = "{index}")
        fun resolvedByOthers(flag: T) {
        }
    }

    class BooleanContractFixture : FlagContract<Boolean>()

    abstract class LeadingContract<V, F> {
        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun String.receiver(@IntSource([1, 2]) value: V) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        context(greeting: String)
        @GeneratedParametersTest(name = "{arguments}")
        fun inContext(@IntSource([1, 2]) value: V) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class, ObjectResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun String.flagAfterReceiver(@IntSource([1, 2]) count: Int, flag: F) {
        }

        @ExtendWith(ObjectResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun F.typedReceiver(@IntSource([1, 2]) count: Int) {
        }

        @ExtendWith(ObjectResolver::class)
        context(flag: F)
        @GeneratedParametersTest(name = "{arguments}")
        fun typedContext(@IntSource([1, 2]) count: Int) {
        }
    }

    class LeadingFixture : LeadingContract<Int, Boolean>()

    class MethodLevelFixture {
        @ExtendWith(ObjectResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun <T> resolvedByOthers(@IntSource([1, 2]) count: Int, other: T) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Int> boundedByInt(@IntSource([3]) value: T) {
        }

        @GeneratedParametersTest
        fun <T> unbounded(@IntSource([3]) value: T) {
        }
    }
}
