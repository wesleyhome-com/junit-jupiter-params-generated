package com.wesleyhome.test.jupiter.generator

import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.each
import assertk.assertions.hasClass
import assertk.assertions.hasMessage
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.prop
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.testkit.executeFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.InvocationInterceptor
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver
import org.junit.jupiter.api.extension.ReflectiveInvocationContext
import org.junit.platform.commons.JUnitException
import org.junit.platform.commons.PreconditionViolationException
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod
import org.junit.platform.testkit.engine.EngineTestKit
import org.junit.platform.testkit.engine.Events
import java.lang.reflect.Method
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext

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

    @Test
    fun testASuspendingTestRuns() {
        assertThat(invocationNames(Fixture::class.java, "suspending")).containsExactly("1", "2")
        assertThat(invocationNames(Fixture::class.java, "suspendingWithReceiver")).containsExactly("1", "2")
    }

    @Test
    fun testASuspendingTestWithAContextParameterSaysWhyJUnitCannotCallIt() {
        val failed = executeFixture(SuspendingContextFixture::class.java, "suspendingInContext").testEvents().failed().list()
        assertThat(failed.map { it.testDescriptor.displayName }).containsExactly("1", "2")
        assertThat(failed.map { it.getPayload(TestExecutionResult::class.java).get().throwable.get() }).each {
            it.hasClass(JUnitException::class)
            it.hasMessage(
                "@GeneratedParametersTest can't run [public final java.lang.Object " +
                    "com.wesleyhome.test.jupiter.generator.SignatureShapesTest\$SuspendingContextFixture" +
                    ".suspendingInContext(java.lang.String,int,kotlin.coroutines.Continuation)]: JUnit can't call a " +
                    "suspend function that has context parameters. Remove suspend from the test and wrap its body in " +
                    "runBlocking<Unit>."
            )
            it.prop(Throwable::cause).isNotNull().hasMessage("Unsupported parameter kind: CONTEXT")
        }
    }

    @Test
    fun testASuspendingTestWithAContextParameterRunsWhenAnInterceptorCallsIt() {
        assertThat(invocationNames(InterceptedSuspendingContextFixture::class.java, "calledByAnInterceptor"))
            .containsExactly("1", "2")
    }

    @Test
    fun testAJUnitExceptionFromTheTestItselfIsLeftAsItIs() {
        for (fixture in listOf(ThrowingSuspendingFixture::class, ThrowingContextFixture::class)) {
            assertThat(executionFailure(fixture.java, "throwing"), fixture.simpleName).all {
                hasMessage("Unsupported parameter kind: CONTEXT")
                prop(Throwable::cause).isNull()
            }
        }
    }

    @Test
    fun testAnotherReasonJUnitCannotCallASuspendingTestIsLeftAsItIs() {
        val method = SuspendingContextFixture::class.java.declaredMethods.single { it.name == "suspendingInContext" }
        val layout = GeneratedParameterLayout(arrayOf("v"), arrayOf(Int::class), booleanArrayOf(false), intArrayOf(1))
        val template = GeneratedParametersTemplate(
            method, InvocationDisplayNameFormatter.compile("{arguments}", method.name, layout), layout
        )
        val failure = JUnitException("requires org.jetbrains.kotlinx:kotlinx-coroutines-core to be on the classpath")
        assertThat(template.explained(failure)).isSameInstanceAs(failure)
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

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun suspending(@IntSource([1, 2]) v: Int) {
        }

        @ExtendWith(LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        suspend fun Int.suspendingWithReceiver(@IntSource([1, 2]) v: Int) {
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

    class SuspendingContextFixture {
        @ExtendWith(LeadingResolver::class)
        context(greeting: String)
        @GeneratedParametersTest(name = "{arguments}")
        suspend fun suspendingInContext(@IntSource([1, 2]) v: Int) {
        }
    }

    class InterceptedSuspendingContextFixture {
        @ExtendWith(LeadingResolver::class, CallingInterceptor::class)
        context(greeting: String)
        @GeneratedParametersTest(name = "{arguments}")
        suspend fun calledByAnInterceptor(@IntSource([1, 2]) v: Int) {
            check(greeting == "hello")
        }
    }

    /** Calls the suspending test in place of JUnit, as an extension for coroutines would. */
    class CallingInterceptor : InvocationInterceptor {
        override fun interceptTestTemplateMethod(
            invocation: InvocationInterceptor.Invocation<Void?>,
            invocationContext: ReflectiveInvocationContext<Method>,
            extensionContext: ExtensionContext
        ) {
            invocation.skip()
            val completion = Continuation<Unit>(EmptyCoroutineContext) { it.getOrThrow() }
            invocationContext.executable.invoke(
                invocationContext.target.get(), *invocationContext.arguments.toTypedArray(), completion
            )
        }
    }

    class ThrowingSuspendingFixture {
        @GeneratedParametersTest
        suspend fun throwing(@IntSource([1]) v: Int) {
            throw JUnitException("Unsupported parameter kind: CONTEXT")
        }
    }

    class ThrowingContextFixture {
        @ExtendWith(LeadingResolver::class)
        context(greeting: String)
        @GeneratedParametersTest
        fun throwing(@IntSource([1]) v: Int) {
            throw JUnitException("Unsupported parameter kind: CONTEXT")
        }
    }
}
