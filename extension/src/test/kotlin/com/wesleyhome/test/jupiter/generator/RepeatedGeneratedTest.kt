package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.testkit.executeFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.RepeatedTest
import org.junit.jupiter.api.RepetitionInfo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.platform.commons.PreconditionViolationException

/** `@RepeatedTest` alongside `@GeneratedParametersTest`: refused only where the repetitions can't run. */
class RepeatedGeneratedTest {

    @Test
    fun testRepeatedWithASourceAnnotatedParameterIsRefusedBeforeAnythingRuns() {
        assertRefused("generatedInt", "[v]")
        assertThat(executeFixture(RepeatedFixture::class.java, "generatedInt").testEvents().started().count())
            .isEqualTo(0)
    }

    @Test
    fun testRepeatedWithADefaultGeneratedParameterIsRefused() {
        assertRefused("repetitionInfoAndBoolean", "[flag]")
    }

    @Test
    fun testRepeatedThroughAComposedAnnotationIsRefused() {
        assertRefused("metaRepeated", "[v]")
    }

    @Test
    fun testEveryGeneratedParameterIsNamed() {
        assertRefused("twoGenerated", "[v, flag]")
    }

    @Test
    fun testRepeatedWithNothingGeneratedStillRunsAsBefore() {
        assertThat(invocationNames(RepeatedFixture::class.java, "noParameters"))
            .containsExactly("repetition 1 of 2", "repetition 2 of 2", "[3]")
        assertThat(invocationNames(RepeatedFixture::class.java, "testInfoOnly"))
            .containsExactly("repetition 1 of 2", "repetition 2 of 2", "[3]")
    }

    /** A receiver or a context parameter, even a `Boolean` one, is never generated: it neither refuses nor is named. */
    @Test
    fun testALeadingParameterIsNotCountedAsGenerated() {
        assertRefused("receiverAndGenerated", "[v]")
        assertRefused("contextAndGenerated", "[v]")
        assertThat(invocationNames(RepeatedFixture::class.java, "booleanReceiverOnly"))
            .containsExactly("repetition 1 of 2", "repetition 2 of 2", "[3]")
        assertThat(invocationNames(RepeatedFixture::class.java, "booleanContextOnly"))
            .containsExactly("repetition 1 of 2", "repetition 2 of 2", "[3]")
    }

    private fun assertRefused(methodName: String, parameters: String) {
        assertThat(executionFailure(RepeatedFixture::class.java, methodName))
            .isInstanceOf(PreconditionViolationException::class)
            .hasMessage(
                "Test annotated with @GeneratedParametersTest cannot be annotated with @RepeatedTest: its " +
                    "repetitions can't resolve the generated parameters $parameters"
            )
    }

    class RepeatedFixture {
        @GeneratedParametersTest
        @RepeatedTest(2)
        fun generatedInt(@IntSource([1, 2, 3]) v: Int) {
        }

        @GeneratedParametersTest
        @RepeatedTest(2)
        fun repetitionInfoAndBoolean(info: RepetitionInfo, flag: Boolean) {
        }

        @GeneratedParametersTest
        @TwiceRepeated
        fun metaRepeated(@IntSource([1]) v: Int) {
        }

        @GeneratedParametersTest
        @RepeatedTest(2)
        fun twoGenerated(@IntSource([1]) v: Int, info: TestInfo, flag: Boolean) {
        }

        @GeneratedParametersTest
        @RepeatedTest(2)
        fun noParameters() {
        }

        @GeneratedParametersTest
        @RepeatedTest(2)
        fun testInfoOnly(info: TestInfo) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest
        @RepeatedTest(2)
        fun Boolean.receiverAndGenerated(@IntSource([1]) v: Int) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        context(flag: Boolean)
        @GeneratedParametersTest
        @RepeatedTest(2)
        fun contextAndGenerated(@IntSource([1]) v: Int) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest
        @RepeatedTest(2)
        fun Boolean.booleanReceiverOnly() {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        context(flag: Boolean)
        @GeneratedParametersTest
        @RepeatedTest(2)
        fun booleanContextOnly() {
        }
    }

    @Target(AnnotationTarget.FUNCTION)
    @Retention(AnnotationRetention.RUNTIME)
    @RepeatedTest(2)
    annotation class TwiceRepeated
}
