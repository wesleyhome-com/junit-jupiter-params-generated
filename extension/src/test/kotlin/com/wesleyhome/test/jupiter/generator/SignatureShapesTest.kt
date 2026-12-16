package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver
import org.junit.platform.commons.PreconditionViolationException
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod
import org.junit.platform.testkit.engine.EngineTestKit
import org.junit.platform.testkit.engine.Events

/**
 * Test functions whose JVM parameters aren't their Kotlin value parameters: an extension receiver or
 * a context parameter comes first, and `@JvmOverloads` adds methods Kotlin reflection doesn't know.
 */
class SignatureShapesTest {

    @Test
    fun testAnExtensionReceiverIsLeftToAnotherResolver() {
        assertThat(invocationNames(Fixture::class.java, "receiver")).containsExactly("1", "2")
    }

    @Test
    fun testWithNullAfterAReceiverChecksTheParameterItIsOn() {
        assertThat(invocationNames(Fixture::class.java, "receiverWithNull")).containsExactly("1", "null")
        assertThat(failure(Fixture::class.java, "receiverThenPrimitive", "java.lang.String,int"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [v]: int cannot hold null")
    }

    /** It ran before, as nothing was generated, and still does, though `Boolean` would be generated as a value parameter. */
    @Test
    fun testABooleanReceiverIsNotGenerated() {
        assertThat(invocationNames(Fixture::class.java, "booleanReceiver")).containsExactly("[1]")
    }

    @Test
    fun testAContextParameterIsLeftToAnotherResolver() {
        assertThat(invocationNames(Fixture::class.java, "contextParameter")).containsExactly("1", "2")
        assertThat(invocationNames(Fixture::class.java, "contextWithNull")).containsExactly("1", "null")
    }

    @Test
    fun testAContextParameterAndAReceiverTogether() {
        assertThat(events("contextAndReceiver", "java.lang.String,int,int").succeeded().list().map { it.testDescriptor.displayName })
            .containsExactly("1", "2")
    }

    @Test
    fun testAnOverloadFromJvmOverloadsIsRefusedWithAReason() {
        assertThat(failure(Fixture::class.java, "overloaded", "int"))
            .isInstanceOf(PreconditionViolationException::class)
            .hasMessage(
                "@GeneratedParametersTest can't run [public final void " +
                    "com.wesleyhome.test.jupiter.generator.SignatureShapesTest\$Fixture.overloaded(int)]: Kotlin " +
                    "reflection doesn't describe it, as happens for the overloads @JvmOverloads adds. Remove " +
                    "@JvmOverloads from the test."
            )
    }

    @Test
    fun testTheFullOverloadStillRuns() {
        assertThat(events("overloaded", "int,int").succeeded().list().map { it.testDescriptor.displayName })
            .containsExactly("1, 3", "2, 3")
    }

    private fun events(methodName: String, parameterTypes: String): Events =
        EngineTestKit.engine("junit-jupiter")
            .selectors(selectMethod(Fixture::class.java, methodName, parameterTypes))
            .execute()
            .testEvents()

    private fun failure(fixture: Class<*>, methodName: String, parameterTypes: String): Throwable =
        EngineTestKit.engine("junit-jupiter")
            .selectors(selectMethod(fixture, methodName, parameterTypes))
            .execute()
            .allEvents()
            .failed()
            .list()
            .first()
            .getPayload(TestExecutionResult::class.java).get().throwable.get()

    /** Supplies the leading JVM parameter, where a receiver or a context parameter goes. */
    class LeadingResolver : ParameterResolver {
        override fun supportsParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext) =
            parameterContext.index == 0

        override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Any =
            when (parameterContext.parameter.type) {
                Int::class.javaPrimitiveType -> 42
                Boolean::class.javaPrimitiveType -> true
                else -> "hello"
            }
    }

    class Fixture {
        @ExtendWith(LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.receiver(@IntSource([1, 2]) v: Int) {
        }

        @ExtendWith(LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.receiverWithNull(@WithNull @IntSource([1]) v: Int?) {
        }

        @ExtendWith(LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun String.receiverThenPrimitive(@WithNull @IntSource([1]) v: Int) {
        }

        @ExtendWith(LeadingResolver::class)
        @GeneratedParametersTest
        fun Boolean.booleanReceiver(info: TestInfo) {
        }

        @ExtendWith(LeadingResolver::class)
        context(greeting: String)
        @GeneratedParametersTest(name = "{arguments}")
        fun contextParameter(@IntSource([1, 2]) v: Int) {
        }

        @ExtendWith(LeadingResolver::class)
        context(n: Int)
        @GeneratedParametersTest(name = "{arguments}")
        fun contextWithNull(@WithNull @IntSource([1]) v: Int?) {
        }

        /** The resolver takes the context parameter; the receiver after it is the second. */
        @ExtendWith(LeadingResolver::class, SecondResolver::class)
        context(greeting: String)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.contextAndReceiver(@IntSource([1, 2]) v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        @JvmOverloads
        fun overloaded(@IntSource([1, 2]) v: Int, @IntSource([3]) w: Int = 3) {
        }
    }

    class SecondResolver : ParameterResolver {
        override fun supportsParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext) =
            parameterContext.index == 1

        override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Any = 7
    }
}
