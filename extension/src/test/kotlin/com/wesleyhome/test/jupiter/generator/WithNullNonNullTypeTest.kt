package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.testkit.executeFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ParameterResolutionException
import org.junit.platform.engine.TestExecutionResult

/** `@WithNull` on a Kotlin type that isn't nullable, whose null Kotlin refuses on entry to the test. */
class WithNullNonNullTypeTest {

    @Test
    fun testOnANonNullStringIsRefusedBeforeAnythingRuns() {
        assertThat(executionFailure(Fixture::class.java, "onString"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: kotlin.String cannot hold null")
        assertThat(executeFixture(Fixture::class.java, "onString").testEvents().started().count()).isEqualTo(0)
    }

    @Test
    fun testOnANonNullValueClassOverStringIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "onValueClass"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: ${Name::class.qualifiedName} cannot hold null")
    }

    @Test
    fun testTheRefusedParameterIsNamedAmongOthers() {
        assertThat(executionFailure(Fixture::class.java, "secondOfTwo"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [other]: kotlin.String cannot hold null")
    }

    /** The filter keeps the test passing today, so it keeps running. */
    @Test
    fun testAFilterThatDropsTheNullStillRuns() {
        assertThat(invocationNames(Fixture::class.java, "filteredOut")).containsExactly("[1] value=a")
    }

    @Test
    fun testANullAFilterKeepsFailsItsOwnInvocationWithTheReason() {
        val events = executeFixture(Fixture::class.java, "filteredIn").testEvents()
        assertThat(events.succeeded().list().map { it.testDescriptor.displayName }).containsExactly("[1] value=a")
        val failure = events.failed().list().single().getPayload(TestExecutionResult::class.java).get().throwable.get()
        assertThat(failure)
            .isInstanceOf(ParameterResolutionException::class)
            .hasMessage("@WithNull cannot be applied to [value]: kotlin.String cannot hold null")
    }

    /** No value is generated for it, so the annotation never had a null to give. */
    @Test
    fun testOnAParameterThatIsNotGeneratedIsIgnored() {
        assertThat(invocationNames(Fixture::class.java, "notGenerated")).containsExactly("[1] value=a")
    }

    @Test
    fun testOnANullableTypeStillGeneratesItsNull() {
        assertThat(invocationNames(Fixture::class.java, "onNullable")).containsExactly("[1] value=a", "[2] value=null")
    }

    @Test
    fun testOnAValueClassOverANonNullTypeIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "onAnyBox"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: ${AnyBox::class.qualifiedName} cannot hold null")
    }

    /** Its `T` is bounded by a non-null value class, so Kotlin checks the box for null. */
    @Test
    fun testOnAValueClassOverATypeParameterWithANonNullBoundIsRefused() {
        assertThat(executionFailure(Fixture::class.java, "onBoundedBox"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(
                "@WithNull cannot be applied to [value]: ${AnyBoxBox::class.qualifiedName}<${AnyBox::class.qualifiedName}> " +
                    "cannot hold null"
            )
    }

    /** Each compiles to a type Kotlin doesn't check for null, so the null reaches the test. */
    @Test
    fun testOnAValueClassOverANullableTypeOrATypeParameterStillGeneratesItsNull() {
        assertThat(invocationNames(Fixture::class.java, "onWrappedNullable"))
            .containsExactly("[1] value=OuterName(inner=Name(value=a))", "[2] value=null")
        assertThat(invocationNames(Fixture::class.java, "onGenericBox")).containsExactly("[1] value=Box(value=1)", "[2] value=null")
    }

    /** The receiver is the first JVM parameter, so the value parameters' positions start after it. */
    @Test
    fun testAfterAnExtensionReceiver() {
        assertThat(invocationNames(ReceiverFixture::class.java, "nullable")).containsExactly("a", "null")
        assertThat(executionFailure(ReceiverFixture::class.java, "nonNull"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: kotlin.String cannot hold null")
    }

    @Test
    fun testAfterAnExtensionReceiverANullAFilterKeepsFailsTheInvocationOfItsOwnParameter() {
        val events = executeFixture(ReceiverFixture::class.java, "filteredIn").testEvents()
        assertThat(events.succeeded().list().map { it.testDescriptor.displayName }).containsExactly("a, b", "null, b")
        val failures = events.failed().list()
        assertThat(failures.map { it.testDescriptor.displayName }).containsExactly("a, null", "null, null")
        failures.forEach {
            assertThat(it.getPayload(TestExecutionResult::class.java).get().throwable.get())
                .isInstanceOf(ParameterResolutionException::class)
                .hasMessage("@WithNull cannot be applied to [other]: kotlin.String cannot hold null")
        }
    }

    @Test
    fun testAfterAContextParameter() {
        assertThat(invocationNames(ContextFixture::class.java, "nullable")).containsExactly("a", "null")
        assertThat(executionFailure(ContextFixture::class.java, "nonNull"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: kotlin.String cannot hold null")
    }

    /**
     * A `T` whose bound is nullable can hold null, so Kotlin doesn't check it, whatever the subclass
     * binds it to. The null reaches the test, which passed before, and still does.
     */
    @Test
    fun testOnATypeParameterThatCanHoldNullStillGeneratesItsNull() {
        Received.values.clear()
        assertThat(invocationNames(UnboundedStringFixture::class.java, "onT")).containsExactly("a", "null")
        assertThat(invocationNames(NullableBoundStringFixture::class.java, "onT")).containsExactly("a", "null")
        assertThat(Received.values).containsExactly("a", null, "a", null)
    }

    @Test
    fun testOnATypeParameterWithANonNullBoundIsRefused() {
        assertThat(executionFailure(NonNullBoundStringFixture::class.java, "onT"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: T cannot hold null")
    }

    object Received {
        val values = mutableListOf<Any?>()
    }

    abstract class UnboundedContract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T) {
            Received.values += value
        }
    }

    abstract class NullableBoundContract<T : CharSequence?> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T) {
            Received.values += value
        }
    }

    abstract class NonNullBoundContract<T : Any> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T) {
        }
    }

    class UnboundedStringFixture : UnboundedContract<String>()

    class NullableBoundStringFixture : NullableBoundContract<String>()

    class NonNullBoundStringFixture : NonNullBoundContract<String>()

    class ReceiverFixture {
        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.nullable(@WithNull @StringSource(["a"]) value: String?) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.nonNull(@WithNull @StringSource(["a"]) value: String) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.filteredIn(@WithNull @StringSource(["a"]) value: String?, @WithNull @StringSource(["b"]) other: String) {
        }

        companion object {
            @JvmStatic
            fun filteredIn_filter(value: String?, other: String?): Boolean = true
        }
    }

    /** Its own class: kotlin-reflect before 2.4 fails on a class whose lookup reaches a context parameter. */
    class ContextFixture {
        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        context(n: Int)
        @GeneratedParametersTest(name = "{arguments}")
        fun nullable(@WithNull @StringSource(["a"]) value: String?) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        context(n: Int)
        @GeneratedParametersTest(name = "{arguments}")
        fun nonNull(@WithNull @StringSource(["a"]) value: String) {
        }
    }

    class Fixture {
        @GeneratedParametersTest
        fun onString(@WithNull @StringSource(["a"]) value: String) {
        }

        @GeneratedParametersTest
        fun onValueClass(@WithNull @StringSource(["a"]) value: Name) {
        }

        @GeneratedParametersTest
        fun secondOfTwo(@WithNull @StringSource(["a"]) value: String?, @WithNull @StringSource(["b"]) other: String) {
        }

        @GeneratedParametersTest
        fun filteredOut(@WithNull @StringSource(["a"]) value: String) {
        }

        @GeneratedParametersTest
        fun filteredIn(@WithNull @StringSource(["a"]) value: String) {
        }

        @GeneratedParametersTest
        fun notGenerated(@WithNull info: TestInfo, @StringSource(["a"]) value: String) {
        }

        @GeneratedParametersTest
        fun onAnyBox(@WithNull @ValuesFrom("anyBoxes") value: AnyBox) {
        }

        @GeneratedParametersTest
        fun onBoundedBox(@WithNull @ValuesFrom("boundedBoxes") value: AnyBoxBox<AnyBox>) {
        }

        @GeneratedParametersTest
        fun onGenericBox(@WithNull @ValuesFrom("intBoxes") value: Box<Int>) {
        }

        @GeneratedParametersTest
        fun onWrappedNullable(@WithNull @StringSource(["a"]) value: OuterName) {
        }

        @GeneratedParametersTest
        fun onNullable(@WithNull @StringSource(["a"]) value: String?) {
        }

        companion object {
            @JvmStatic
            fun filteredOut_filter(value: String?): Boolean = value != null

            @JvmStatic
            fun filteredIn_filter(value: String?): Boolean = true

            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("a"))

            @JvmStatic
            fun boundedBoxes(): List<AnyBoxBox<AnyBox>> = listOf(AnyBoxBox(AnyBox("a")))

            @JvmStatic
            fun intBoxes(): List<Box<Int>> = listOf(Box(1))
        }
    }
}
