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

    /** Each compiles to a type Kotlin doesn't check for null, so the null reaches the test. */
    @Test
    fun testOnAValueClassOverANullableTypeOrATypeParameterStillGeneratesItsNull() {
        assertThat(invocationNames(Fixture::class.java, "onWrappedNullable"))
            .containsExactly("[1] value=OuterName(inner=Name(value=a))", "[2] value=null")
        assertThat(invocationNames(Fixture::class.java, "onGenericBox")).containsExactly("[1] value=Box(value=1)", "[2] value=null")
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
            fun intBoxes(): List<Box<Int>> = listOf(Box(1))
        }
    }
}
