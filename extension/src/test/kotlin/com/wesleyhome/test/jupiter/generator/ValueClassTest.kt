package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import com.wesleyhome.test.jupiter.InvalidFilterException
import com.wesleyhome.test.jupiter.InvalidParameterException
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.GenerationStrategy
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongRangeSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.testkit.executeFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationCounts
import com.wesleyhome.test.jupiter.testkit.invocationNames
import com.wesleyhome.test.jupiter.testkit.reportEntries
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.TestReporter
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.InvocationInterceptor
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolutionException
import org.junit.jupiter.api.extension.ParameterResolver
import org.junit.jupiter.api.extension.ReflectiveInvocationContext
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mock
import org.mockito.Mockito.mockingDetails
import org.mockito.junit.jupiter.MockitoExtension
import java.lang.reflect.Method
import java.nio.file.Path
import java.util.UUID

/**
 * A value-class parameter compiles to a method taking the underlying type - `amount: Money` is a
 * `long` - so the generated box has to be unwrapped before JUnit will accept it.
 */
class ValueClassTest {

    @Test
    fun testLongSourceGeneratesAValueClassOverLong() {
        assertThat(invocationNames(Fixture::class.java, "overLong"))
            .isEqualTo(listOf("Money(cents=0)", "Money(cents=1)"))
    }

    @Test
    fun testEverySourceOnAValueClassGeneratesIt() {
        assertThat(invocationNames(Fixture::class.java, "overLongFromTwoSources"))
            .isEqualTo(listOf("Money(cents=1)", "Money(cents=2)", "Money(cents=5)"))
    }

    @Test
    fun testIntSourceGeneratesAValueClassOverInt() {
        assertThat(invocationNames(Fixture::class.java, "overInt")).isEqualTo(listOf("Count(value=3)", "Count(value=4)"))
    }

    @Test
    fun testStringSourceGeneratesAValueClassOverString() {
        assertThat(invocationNames(Fixture::class.java, "overString")).isEqualTo(listOf("Name(value=a)", "Name(value=b)"))
    }

    @Test
    fun testCustomProviderOfAValueClassOverLong() {
        assertThat(invocationNames(Fixture::class.java, "customMoney"))
            .isEqualTo(listOf("Money(cents=100)", "Money(cents=250)"))
    }

    @Test
    fun testCustomProviderOfAValueClassOverUuid() {
        assertThat(invocationNames(Fixture::class.java, "customHouseholdId")).isEqualTo(
            listOf("HouseholdId(value=$FIRST_HOUSEHOLD)", "HouseholdId(value=$SECOND_HOUSEHOLD)")
        )
    }

    @Test
    fun testValueClassWithAPrivateConstructor() {
        assertThat(invocationNames(Fixture::class.java, "privateConstructor"))
            .isEqualTo(listOf("PrivatelyConstructed(cents=1)", "PrivatelyConstructed(cents=2)"))
    }

    @Test
    fun testValueClassWithAPrivateProperty() {
        assertThat(invocationNames(Fixture::class.java, "privateProperty"))
            .isEqualTo(listOf("PrivatelyHeld(cents=1)", "PrivatelyHeld(cents=2)"))
    }

    /** One bad value must not stop the others from running, nor be skipped where nobody sees it. */
    @Test
    fun testValueRejectedByInitFailsOnlyItsOwnInvocation() {
        assertThat(invocationCounts(Fixture::class.java, "rejected")).isEqualTo(3L to 2L)
        assertThat(invocationNames(Fixture::class.java, "rejected"))
            .isEqualTo(listOf("Money(cents=0)", "Money(cents=1)"))
    }

    @Test
    fun testRejectedValueNamesTheParameterTheValueAndTheCause() {
        val failure = executionFailure(Fixture::class.java, "rejected")
        assertThat(failure).isInstanceOf(ParameterResolutionException::class)
            .hasMessage(
                "Generated value [-1] for parameter [amount] was rejected by Money: " +
                    "IllegalArgumentException: cents must be >= 0"
            )
        assertThat(failure.cause!!).isInstanceOf(IllegalArgumentException::class)
    }

    @Test
    fun testRejectedValueIsNamedInTheDisplayName() {
        val displayNames = executeFixture(Fixture::class.java, "rejected")
            .testEvents().failed().list().map { it.testDescriptor.displayName }
        assertThat(displayNames).isEqualTo(listOf("Money(-1) rejected"))
    }

    /** `Money?` over a primitive stays boxed in the signature; `Name?` over a reference is a `String`. */
    @Test
    fun testNullableValueClassOverAPrimitiveIsPassedBoxed() {
        assertThat(invocationNames(Fixture::class.java, "nullableOverLong")).isEqualTo(listOf("Money(cents=5)", "null"))
    }

    @Test
    fun testNullableValueClassOverAReferenceIsPassedUnboxed() {
        assertThat(invocationNames(Fixture::class.java, "nullableOverString")).isEqualTo(listOf("Name(value=a)", "null"))
    }

    @Test
    fun testValueClassMixedWithOrdinaryParameters() {
        assertThat(invocationNames(Fixture::class.java, "mixed")).isEqualTo(
            listOf(
                "1, Money(cents=0), true", "1, Money(cents=0), false",
                "1, Money(cents=1), true", "1, Money(cents=1), false",
                "2, Money(cents=0), true", "2, Money(cents=0), false",
                "2, Money(cents=1), true", "2, Money(cents=1), false"
            )
        )
    }

    /** The test's JVM name is mangled to `byConvention-<hash>`, which must not hide its filter. */
    @Test
    fun testConventionalFilterAppliesToATestTakingAValueClass() {
        assertThat(invocationNames(Fixture::class.java, "byConvention"))
            .isEqualTo(listOf("Money(cents=0), 1", "Money(cents=0), 2", "Money(cents=1), 2"))
    }

    /** The default argument compiles to `withDefault_filter_small-<hash>$default`, which is not a filter. */
    @Test
    fun testConventionalFilterTakingAValueClassWithADefaultArgumentApplies() {
        assertThat(invocationNames(Fixture::class.java, "withDefault")).isEqualTo(listOf("Money(cents=1)"))
    }

    @Test
    fun testFilterDeclaringAValueClassReceivesIt() {
        assertThat(invocationNames(Fixture::class.java, "explicitFilter")).isEqualTo(listOf("Money(cents=2)"))
    }

    @Test
    fun testFilterCannotHideARejectedValue() {
        assertThat(invocationCounts(Fixture::class.java, "rejectedThroughFilter")).isEqualTo(1L to 0L)
        assertThat(executionFailure(Fixture::class.java, "rejectedThroughFilter"))
            .isInstanceOf(ParameterResolutionException::class)
    }

    /** Both compile to `long`, so only the Kotlin declaration shows the filter asked for the wrong type. */
    @Test
    fun testFilterDeclaringTheUnderlyingTypeIsRejected() {
        assertThat(executionFailure(Fixture::class.java, "underlyingTypeFilter"))
            .isInstanceOf(InvalidFilterException::class)
            .hasMessage(
                "Filter [underlyingTypeFilter_filter] declares [amount] as long, but the generated parameter is Money"
            )
    }

    /** A context parameter is a JVM parameter but not a value parameter, so the Kotlin types don't line up and can't be used. */
    @Test
    fun testFilterWhoseKotlinParametersDoNotLineUpIsJudgedByItsSignature() {
        assumeKotlinReflectReadsContextParameters()
        assertThat(executionFailure(ContextParameterFixture::class.java, "contextParameter"))
            .isInstanceOf(InvalidFilterException::class)
            .hasMessage("Filter [contextRule] declares [amount] as long, but the generated parameter is Money")
    }

    @Test
    fun testPairwiseCoversValueClassParameters() {
        assertThat(invocationCounts(Fixture::class.java, "pairwise")).isEqualTo(4L to 4L)
    }

    @Test
    fun testWithNullOnANonNullValueClassOverAPrimitiveIsRejected() {
        assertThat(executionFailure(Fixture::class.java, "withNullOnNonNull"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [amount]: long cannot hold null")
    }

    @Test
    fun testSourceForAnotherUnderlyingTypeIsStillMisapplied() {
        assertThat(executionFailure(Fixture::class.java, "wrongUnderlying"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [name] with type '${Name::class.qualifiedName}': " +
                    "@LongSource provides kotlin.Long"
            )
    }

    /** No annotation means not ours, even though Boolean values would be generated for the underlying type. */
    @Test
    fun testUnannotatedValueClassIsLeftToOtherResolvers() {
        assertThat(executionFailure(Fixture::class.java, "unannotated"))
            .isInstanceOf(ParameterResolutionException::class)
            .messageContains("No ParameterResolver registered")
    }

    /** A type parameter has no class to look a source up by, which must not surface as a ClassCastException. */
    @Test
    fun testGenericValueClassIsReportedAsMisapplied() {
        assertThat(executionFailure(Fixture::class.java, "generic"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [box] with type '${Box::class.qualifiedName}': " +
                    "@LongSource provides kotlin.Long"
            )
    }

    /** The second null is the one every nullable parameter gets, added after the source's own. */
    @Test
    fun testNullFromTheUnderlyingSourceIsNotWrapped() {
        assertThat(invocationNames(Fixture::class.java, "nullFromUnderlyingSource"))
            .isEqualTo(listOf("Money(cents=7)", "null", "null"))
    }

    @Test
    fun testConventionalFilterNameMustMatchExactlyOrBySuffix() {
        assertThat(invocationNames(Fixture::class.java, "lookalike")).isEqualTo(listOf("Money(cents=1)"))
    }

    @Test
    fun testFilterNameThatIsOnlyAPrefixOfAFunctionDoesNotMatchIt() {
        assertThat(executionFailure(Fixture::class.java, "prefixOnly"))
            .isInstanceOf(InvalidFilterException::class)
            .hasMessage("No filter named [onlyTw] on ${Fixture::class.java.name}")
    }

    @Test
    fun testSourceForTheInnermostTypeGeneratesAValueClassOverAValueClass() {
        assertThat(invocationNames(Fixture::class.java, "overValueClass"))
            .isEqualTo(listOf("Wallet(money=Money(cents=1))", "Wallet(money=Money(cents=2))"))
        assertThat(invocationNames(Fixture::class.java, "nullableOverValueClass"))
            .isEqualTo(listOf("Handle(name=Name(value=a))", "null"))
    }

    @Test
    fun testValueRejectedByAnInnerValueClassFailsOnlyItsOwnInvocation() {
        assertThat(invocationCounts(Fixture::class.java, "rejectedInside")).isEqualTo(2L to 1L)
        assertThat(executionFailure(Fixture::class.java, "rejectedInside"))
            .isInstanceOf(ParameterResolutionException::class)
            .hasMessage(
                "Generated value [-1] for parameter [wallet] was rejected by Money: " +
                    "IllegalArgumentException: cents must be >= 0"
            )
    }

    /**
     * Each of these value classes compiles to `Object`, or to an interface it implements, so the
     * box is itself a value of the compiled type. The filter has to be given what's inside.
     */
    @Test
    fun testFilterOverAValueClassWhoseBoxFitsTheCompiledTypeGetsTheWrappedValue() {
        assertThat(invocationNames(FilterFixture::class.java, "anyBox")).isEqualTo(listOf("AnyBox(value=x)"))
        assertThat(invocationNames(FilterFixture::class.java, "anyBoxByName")).isEqualTo(listOf("AnyBox(value=x)"))
        assertThat(invocationNames(FilterFixture::class.java, "label")).isEqualTo(listOf("Label(text=a)"))
        assertThat(invocationNames(FilterFixture::class.java, "nested")).isEqualTo(listOf("Tagged(box=AnyBox(value=x))"))
    }

    @Test
    fun testFilterOverAGenericValueClassGetsTheWrappedValue() {
        assertThat(invocationNames(FilterFixture::class.java, "box")).isEqualTo(listOf("Box(value=2)", "Box(value=3)"))
        assertThat(invocationNames(FilterFixture::class.java, "boxByName")).isEqualTo(listOf("Box(value=2)", "Box(value=3)"))
        assertThat(invocationNames(FilterFixture::class.java, "twoBoxes"))
            .isEqualTo(listOf("Box(value=2), Box(value=b)", "Box(value=3), Box(value=b)"))
        assertThat(invocationNames(FilterFixture::class.java, "boxOfValueClass"))
            .isEqualTo(listOf("Box(value=Money(cents=2))"))
    }

    /**
     * `AnyBoxBox<T : AnyBox>` compiles to `Object`, holding its `T` as an `AnyBox` holds its value. The
     * filter is given what the box holds, the inner `AnyBox("y")`, not that unwrapped again.
     */
    @Test
    fun testFilterOverAValueClassOverABoundedTypeParameterGetsWhatTheBoxHolds() {
        assertThat(invocationNames(FilterFixture::class.java, "boundedBox"))
            .isEqualTo(listOf("AnyBoxBox(value=AnyBox(value=y))"))
    }

    /** `Result` is a value class over `Any?`: given the box, every `Result` was a success. */
    @Test
    fun testFilterOverAResultGetsTheResult() {
        assertThat(invocationNames(FilterFixture::class.java, "result")).isEqualTo(listOf("Success(1)"))
    }

    /** A context parameter is a JVM parameter but not a value parameter, so, as for a Java filter, the box goes as it is. */
    @Test
    fun testFilterWithAContextParameterIsGivenTheBox() {
        assumeKotlinReflectReadsContextParameters()
        assertThat(invocationNames(ContextParameterFilterFixture::class.java, "contextAnyBox"))
            .isEqualTo(listOf("1, AnyBox(value=x)", "1, AnyBox(value=y)"))
    }

    /** The filter used to see the box where it expected the value, so its rule turned away every value but null. */
    @Test
    fun testNullableFilterParameterOverAValueClassOfAnyGetsTheWrappedValue() {
        assertThat(invocationNames(FilterFixture::class.java, "nullableAnyBox")).isEqualTo(listOf("AnyBox(value=x)", "null"))
    }

    @Test
    fun testFilterOverAValueClassOverAValueClassGetsTheInnermostValue() {
        assertThat(invocationNames(FilterFixture::class.java, "wallet")).isEqualTo(listOf("Wallet(money=Money(cents=2))"))
        assertThat(invocationNames(FilterFixture::class.java, "nullableHandle"))
            .isEqualTo(listOf("Handle(name=Name(value=a))", "null"))
    }

    /**
     * A generated null reaches the test and the filter as each one's declared type reads it, as it
     * always has: `Nickname?` reads null, and `Nickname`, over `String?`, reads `Nickname(null)`.
     * Making the filter agree with the test would change which combinations such a test runs.
     */
    @Test
    fun testAGeneratedNullReachesAFilterAsItsOwnDeclaredTypeReadsIt() {
        assertThat(invocationNames(FilterFixture::class.java, "nullableNickname")).isEqualTo(listOf("null"))
        assertThat(invocationNames(FilterFixture::class.java, "nonNullNickname")).isEqualTo(listOf("null"))
    }

    /** `cents: Long` and `amount: Money` both compile to `long`, so a generated Long has always reached a Money filter. */
    @Test
    fun testFilterDeclaringAValueClassStillTakesAGeneratedValueOfItsUnderlyingType() {
        assertThat(invocationNames(FilterFixture::class.java, "underlyingValue")).isEqualTo(listOf("2"))
    }

    /**
     * Each fixture checks it was given what its Kotlin declaration says. JUnit 6.0 calls the test
     * with `Method.invoke`, so a box that fits the compiled type used to arrive as the value.
     */
    @Test
    fun testTestMethodOverAValueClassWhoseBoxFitsTheCompiledTypeGetsTheWrappedValue() {
        assertThat(invocationNames(TestMethodFixture::class.java, "anyBox"))
            .isEqualTo(listOf("AnyBox(value=x)", "AnyBox(value=y)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "anyBoxOfAnyBox"))
            .isEqualTo(listOf("AnyBox(value=AnyBox(value=x))"))
        assertThat(invocationNames(TestMethodFixture::class.java, "nullableAnyBox"))
            .isEqualTo(listOf("AnyBox(value=x)", "AnyBox(value=y)", "null"))
        assertThat(invocationNames(TestMethodFixture::class.java, "label")).isEqualTo(listOf("Label(text=a)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "tagged")).isEqualTo(listOf("Tagged(box=AnyBox(value=x))"))
    }

    @Test
    fun testTestMethodOverAGenericValueClassGetsTheWrappedValue() {
        assertThat(invocationNames(TestMethodFixture::class.java, "box")).isEqualTo(listOf("Box(value=1)", "Box(value=2)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "boxOfValueClass"))
            .isEqualTo(listOf("Box(value=Money(cents=1))"))
        assertThat(invocationNames(TestMethodFixture::class.java, "boundedBox"))
            .isEqualTo(listOf("AnyBoxBox(value=AnyBox(value=y))"))
    }

    @Test
    fun testTestMethodOverAResultGetsTheResult() {
        assertThat(invocationNames(TestMethodFixture::class.java, "result"))
            .isEqualTo(listOf("Success(1)", "Failure(java.lang.IllegalStateException: none)"))
    }

    @Test
    fun testNullableValueClassOverAValueClassOverAPrimitiveReachesTheTestMethod() {
        assertThat(invocationNames(TestMethodFixture::class.java, "nullableWallet"))
            .isEqualTo(listOf("Wallet(money=Money(cents=1))", "null"))
    }

    /** One argument passed boxed and one unboxed, which kotlin-reflect can't take together. */
    @Test
    fun testTestMethodTakingValueClassesBothBoxedAndUnboxedGetsEach() {
        assertThat(invocationNames(TestMethodFixture::class.java, "moneyAndAnyBox"))
            .isEqualTo(listOf("Money(cents=1), AnyBox(value=x)", "Money(cents=1), AnyBox(value=y)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "moneyAndNullableMoney"))
            .isEqualTo(listOf("Money(cents=1), Money(cents=2)", "Money(cents=1), null"))
    }

    @Test
    fun testValueClassOverANullableTypeHoldingNullReachesTheTestMethod() {
        assertThat(invocationNames(TestMethodFixture::class.java, "nickname"))
            .isEqualTo(listOf("Nickname(value=a)", "Nickname(value=null)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "outerMoney"))
            .isEqualTo(listOf("OuterMoney(inner=Money(cents=1))", "OuterMoney(inner=null)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "outerName"))
            .isEqualTo(listOf("OuterName(inner=Name(value=a))", "OuterName(inner=null)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "outerBox"))
            .isEqualTo(listOf("OuterBox(inner=Box(value=1))", "OuterBox(inner=null)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "suspendingOuterName"))
            .isEqualTo(listOf("OuterName(inner=null)"))
    }

    @Test
    fun testFailureOfATestMethodTakingAValueClassIsWhatItThrew() {
        assertThat(executionFailure(TestMethodFixture::class.java, "throwing"))
            .isInstanceOf(IllegalStateException::class)
            .hasMessage("thrown by the test")
    }

    @Test
    fun testFailedAssumptionInATestMethodTakingAValueClassAbortsIt() {
        val tests = executeFixture(TestMethodFixture::class.java, "assuming").testEvents()
        assertThat(tests.aborted().count() to tests.failed().count()).isEqualTo(2L to 0L)
    }

    @Test
    fun testExceptionHandlerGetsWhatATestMethodTakingAValueClassThrew() {
        assertThat(invocationCounts(HandledFixture::class.java, "handled")).isEqualTo(2L to 2L)
    }

    /** Without a box among the arguments, JUnit calls the test as it always has. */
    @Test
    fun testTestMethodIsCalledByTheExtensionOnlyWithABoxAmongItsArguments() {
        assertThat(invocationNames(TestMethodFixture::class.java, "plain")).isEqualTo(listOf("1, (1, 2)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "unboxedOnly")).isEqualTo(listOf("Money(cents=1)"))
        assertThat(invocationNames(TestMethodFixture::class.java, "boxedOrNull")).isEqualTo(listOf("Money(cents=1)", "null"))
    }

    @Test
    fun testInterceptorOfTheUsersOwnRunsAroundTheCallAndSeesTheCompiledArguments() {
        val entries = reportEntries(InterceptedFixture::class.java, "intercepted")
            .filter { it.keys.any { key -> key in setOf("before", "body", "after") } }
        assertThat(entries).isEqualTo(
            listOf(
                mapOf("before" to "Money(cents=1), x"), mapOf("body" to "ran"), mapOf("after" to "done"),
                mapOf("before" to "null, x"), mapOf("body" to "ran"), mapOf("after" to "done")
            )
        )
    }

    @Test
    fun testTestMethodTakingAValueClassRunsOnTheTimeoutThread() {
        assertThat(invocationNames(InterceptedFixture::class.java, "separateThread"))
            .isEqualTo(listOf("Money(cents=1), AnyBox(value=x)", "null, AnyBox(value=x)"))
    }

    /**
     * JUnit calls a suspending test through kotlin-reflect on 6.0 too, with kotlinx-coroutines,
     * which mockk brings onto the test classpath. It's given the box, as kotlin-reflect expects.
     */
    @Test
    fun testSuspendingTestMethodIsLeftForJUnitToCall() {
        assertThat(invocationNames(TestMethodFixture::class.java, "suspending"))
            .isEqualTo(listOf("AnyBox(value=x)", "AnyBox(value=y)"))
    }

    @Test
    fun testValueClassesAlongsideOtherResolvers() {
        assertThat(invocationNames(OtherResolversFixture::class.java, "alongsideOtherResolvers"))
            .isEqualTo(listOf("Money(cents=1), Money(cents=2), AnyBox(value=x)", "Money(cents=1), null, AnyBox(value=x)"))
    }

    /** JUnit 6.1 has kotlin-reflect unbox a box another resolver gives, so the test is still given what's inside. */
    @Test
    fun testValueClassBoxFromAnotherResolverIsUnboxed() {
        assertThat(invocationNames(OtherResolversFixture::class.java, "alongsideAResolvedBox")).isEqualTo(listOf("1"))
    }

    class TestMethodFixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun anyBox(@ValuesFrom("anyBoxes") box: AnyBox) {
            check(box.value == "x" || box.value == "y")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun anyBoxOfAnyBox(@ValuesFrom("anyBoxesOfAnyBoxes") box: AnyBox) {
            check(box.value == AnyBox("x"))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableAnyBox(@ValuesFrom("anyBoxes") @WithNull box: AnyBox?) {
            check(box == null || box.value == "x" || box.value == "y")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun label(@ValuesFrom("labels") label: Label) {
            check(label.text == "a")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun tagged(@ValuesFrom("taggedBoxes") tagged: Tagged) {
            check(tagged.box.value == "x")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun box(@ValuesFrom("intBoxes") box: Box<Int>) {
            check(box.value in 1..2)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun boxOfValueClass(@ValuesFrom("moneyBoxes") box: Box<Money>) {
            check(box.value.cents == 1L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun boundedBox(@ValuesFrom("boundedBoxes") box: AnyBoxBox<AnyBox>) {
            check(box.value == AnyBox(AnyBox("y")))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun result(@ValuesFrom("results") result: Result<Int>) {
            check(result.getOrNull() == 1 || result.exceptionOrNull() is IllegalStateException)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableWallet(@LongSource([1]) @WithNull wallet: Wallet?) {
            check(wallet == null || wallet.money.cents == 1L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun moneyAndAnyBox(@LongSource([1]) amount: Money, @ValuesFrom("anyBoxes") box: AnyBox) {
            check(amount.cents == 1L && (box.value == "x" || box.value == "y"))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun moneyAndNullableMoney(@LongSource([1]) amount: Money, @LongSource([2]) @WithNull other: Money?) {
            check(amount.cents == 1L && (other == null || other.cents == 2L))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outerMoney(@ValuesFrom("outerMoneys") outer: OuterMoney) {
            check(outer.inner == null || outer.inner.cents == 1L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outerName(@ValuesFrom("outerNames") outer: OuterName) {
            check(outer.inner == null || outer.inner.value == "a")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outerBox(@ValuesFrom("outerBoxes") outer: OuterBox) {
            check(outer.inner == null || outer.inner.value == 1)
        }

        @GeneratedParametersTest
        fun throwing(@LongSource([1]) amount: Money?) {
            throw IllegalStateException("thrown by the test")
        }

        @GeneratedParametersTest
        fun assuming(@LongSource([1]) amount: Money?) {
            assumeTrue(false)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun plain(@IntSource([1]) n: Int, @ValuesFrom("pairs") pair: Pair<Int, Int>) {
            check(calledByJupiterEngine())
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun unboxedOnly(@LongSource([1]) amount: Money) {
            check(calledByJupiterEngine())
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun boxedOrNull(@LongSource([1]) amount: Money?) {
            check(calledByJupiterEngine() == (amount == null))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nickname(@ValuesFrom("nicknames") nickname: Nickname) {
            check(nickname.value == null || nickname.value == "a")
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun suspending(@ValuesFrom("anyBoxes") box: AnyBox) {
            check(box.value == "x" || box.value == "y")
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun suspendingOuterName(@ValuesFrom("nullOuterNames") outer: OuterName) {
            check(outer.inner == null)
        }

        companion object {
            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("x"), AnyBox("y"))

            @JvmStatic
            fun anyBoxesOfAnyBoxes(): List<AnyBox> = listOf(AnyBox(AnyBox("x")))

            @JvmStatic
            fun labels(): List<Label> = listOf(Label("a"))

            @JvmStatic
            fun taggedBoxes(): List<Tagged> = listOf(Tagged(AnyBox("x")))

            @JvmStatic
            fun intBoxes(): List<Box<Int>> = listOf(Box(1), Box(2))

            @JvmStatic
            fun moneyBoxes(): List<Box<Money>> = listOf(Box(Money(1)))

            @JvmStatic
            fun boundedBoxes(): List<AnyBoxBox<AnyBox>> = listOf(AnyBoxBox(AnyBox(AnyBox("y"))))

            @JvmStatic
            fun results(): List<Result<Int>> = listOf(Result.success(1), Result.failure(IllegalStateException("none")))

            @JvmStatic
            fun outerMoneys(): List<OuterMoney> = listOf(OuterMoney(Money(1)), OuterMoney(null))

            @JvmStatic
            fun outerNames(): List<OuterName> = listOf(OuterName(Name("a")), OuterName(null))

            @JvmStatic
            fun outerBoxes(): List<OuterBox> = listOf(OuterBox(Box(1)), OuterBox(null))

            @JvmStatic
            fun nullOuterNames(): List<OuterName> = listOf(OuterName(null))

            @JvmStatic
            fun nicknames(): List<Nickname> = listOf(Nickname("a"), Nickname(null))

            @JvmStatic
            fun pairs(): List<Pair<Int, Int>> = listOf(1 to 2)
        }
    }

    /** Arguments that other resolvers own, beside generated ones passed both boxed and unboxed. */
    @ExtendWith(MockitoExtension::class)
    class OtherResolversFixture(private val constructorInfo: TestInfo) {

        private lateinit var lifecycleInfo: TestInfo

        @BeforeEach
        fun setUp(info: TestInfo) {
            lifecycleInfo = info
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun alongsideOtherResolvers(
            testInfo: TestInfo,
            @LongSource([1]) amount: Money,
            @LongSource([2]) @WithNull other: Money?,
            @TempDir dir: Path,
            @ValuesFrom("anyBoxes") box: AnyBox,
            @Mock names: MutableList<String>
        ) {
            check(amount.cents == 1L && (other == null || other.cents == 2L) && box.value == "x")
            check(testInfo.displayName == lifecycleInfo.displayName && constructorInfo.testMethod.isPresent)
            check(dir.toFile().isDirectory && mockingDetails(names).isMock)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun alongsideAResolvedBox(@IntSource([1]) n: Int, @ResolvedBox resolved: AnyBox) {
            check(resolved.value == "resolved" && !calledByJupiterEngine())
        }

        companion object {
            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("x"))

            @JvmStatic
            @RegisterExtension
            val boxResolver: ParameterResolver = object : ParameterResolver {
                override fun supportsParameter(
                    parameterContext: ParameterContext,
                    extensionContext: ExtensionContext
                ): Boolean = parameterContext.isAnnotated(ResolvedBox::class.java)

                override fun resolveParameter(
                    parameterContext: ParameterContext,
                    extensionContext: ExtensionContext
                ): Any = AnyBox("resolved")
            }
        }
    }

    @ExtendWith(SwallowingHandler::class)
    class HandledFixture {

        @GeneratedParametersTest
        fun handled(@LongSource([1]) amount: Money?) {
            throw IllegalStateException("handled")
        }
    }

    class SwallowingHandler : TestExecutionExceptionHandler {
        override fun handleTestExecutionException(context: ExtensionContext, throwable: Throwable) {
            if (throwable !is IllegalStateException) throw throwable
        }
    }

    /** Arguments other than the reporter, as an interceptor of the user's own sees them. */
    class RecordingInterceptor : InvocationInterceptor {
        override fun interceptTestTemplateMethod(
            invocation: InvocationInterceptor.Invocation<Void?>,
            invocationContext: ReflectiveInvocationContext<Method>,
            extensionContext: ExtensionContext
        ) {
            extensionContext.publishReportEntry("before", invocationContext.arguments.take(2).joinToString())
            invocation.proceed()
            extensionContext.publishReportEntry("after", "done")
        }
    }

    @ExtendWith(RecordingInterceptor::class)
    class InterceptedFixture {

        private lateinit var lifecycleThread: Thread

        @BeforeEach
        fun setUp() {
            lifecycleThread = Thread.currentThread()
        }

        @GeneratedParametersTest
        fun intercepted(@LongSource([1]) amount: Money?, @ValuesFrom("anyBoxes") box: AnyBox, reporter: TestReporter) {
            reporter.publishEntry("body", "ran")
        }

        @GeneratedParametersTest(name = "{arguments}")
        @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
        fun separateThread(@LongSource([1]) amount: Money?, @ValuesFrom("anyBoxes") box: AnyBox) {
            check(Thread.currentThread() !== lifecycleThread)
            check((amount == null || amount.cents == 1L) && box.value == "x")
        }

        companion object {
            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("x"))
        }
    }

    class FilterFixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun anyBox(@ValuesFrom("anyBoxes") box: AnyBox) {
        }

        @GeneratedParametersTest(name = "{arguments}", filters = ["onlyX"])
        fun anyBoxByName(@ValuesFrom("anyBoxes") box: AnyBox) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun label(@ValuesFrom("labels") label: Label) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nested(@ValuesFrom("taggedBoxes") tagged: Tagged) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun boundedBox(@ValuesFrom("boundedBoxes") box: AnyBoxBox<AnyBox>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun result(@ValuesFrom("results") result: Result<Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun box(@ValuesFrom("intBoxes") box: Box<Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}", filters = ["moreThanOne"])
        fun boxByName(@ValuesFrom("intBoxes") box: Box<Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}", filters = ["countAndLabel"])
        fun twoBoxes(@ValuesFrom("intBoxes") count: Box<Int>, @ValuesFrom("stringBoxes") label: Box<String>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun boxOfValueClass(@ValuesFrom("moneyBoxes") box: Box<Money>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableAnyBox(@ValuesFrom("anyBoxes") @WithNull box: AnyBox?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun wallet(@LongSource([1, 2]) wallet: Wallet) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableHandle(@StringSource(["a", "b"]) @WithNull handle: Handle?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableNickname(@StringSource(["a"]) @WithNull nickname: Nickname?) {
            check(nickname == null)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nonNullNickname(@StringSource(["a"]) @WithNull nickname: Nickname) {
            check(nickname.value == null)
        }

        @GeneratedParametersTest(name = "{arguments}", filters = ["moreThanOneCent"])
        fun underlyingValue(@LongSource([1, 2]) cents: Long) {
        }

        companion object {
            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("x"), AnyBox("y"))

            @JvmStatic
            fun anyBox_filter(box: AnyBox): Boolean = box.value == "x"

            fun onlyX(box: AnyBox): Boolean = box.value == "x"

            @JvmStatic
            fun labels(): List<Label> = listOf(Label("a"), Label("b"))

            @JvmStatic
            fun label_filter(label: Label): Boolean = label.text == "a"

            @JvmStatic
            fun taggedBoxes(): List<Tagged> = listOf(Tagged(AnyBox("x")), Tagged(AnyBox("y")))

            fun nested_filter(tagged: Tagged): Boolean = tagged.box.value == "x"

            @JvmStatic
            fun boundedBoxes(): List<AnyBoxBox<AnyBox>> =
                listOf(AnyBoxBox(AnyBox(AnyBox("y"))), AnyBoxBox(AnyBox(AnyBox("z"))))

            @JvmStatic
            fun boundedBox_filter(box: AnyBoxBox<AnyBox>): Boolean = box.value.value == AnyBox("y")

            @JvmStatic
            fun results(): List<Result<Int>> = listOf(Result.success(1), Result.failure(IllegalStateException("none")))

            @JvmStatic
            fun result_filter(result: Result<Int>): Boolean = result.isSuccess

            @JvmStatic
            fun intBoxes(): List<Box<Int>> = listOf(Box(1), Box(2), Box(3))

            @JvmStatic
            fun stringBoxes(): List<Box<String>> = listOf(Box("a"), Box("b"))

            @JvmStatic
            fun moneyBoxes(): List<Box<Money>> = listOf(Box(Money(1)), Box(Money(2)))

            @JvmStatic
            fun box_filter(box: Box<Int>): Boolean = box.value > 1

            fun moreThanOne(box: Box<Int>): Boolean = box.value > 1

            @JvmStatic
            fun countAndLabel(count: Box<Int>, label: Box<String>): Boolean = count.value > 1 && label.value.startsWith("b")

            @JvmStatic
            fun boxOfValueClass_filter(box: Box<Money>): Boolean = box.value.cents > 1

            @JvmStatic
            fun nullableAnyBox_filter(box: AnyBox?): Boolean = box == null || box.value == "x"

            @JvmStatic
            fun wallet_filter(wallet: Wallet): Boolean = wallet.money.cents > 1

            @JvmStatic
            fun nullableHandle_filter(handle: Handle?): Boolean = handle == null || handle.name.value == "a"

            @JvmStatic
            fun nullableNickname_filter(nickname: Nickname): Boolean = nickname.value == null

            @JvmStatic
            fun nonNullNickname_filter(nickname: Nickname?): Boolean = nickname == null

            @JvmStatic
            fun moreThanOneCent(cents: Money): Boolean = cents.cents > 1
        }
    }

    class Fixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun overValueClass(@LongSource([1, 2]) wallet: Wallet) {
            check(wallet.money.cents in 1L..2L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableOverValueClass(@StringSource(["a"]) @WithNull handle: Handle?) {
            check(handle == null || handle.name.value == "a")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun rejectedInside(@LongSource([1, -1]) wallet: Wallet) {
        }

        @GeneratedParametersTest
        fun generic(@LongSource([1]) box: Box<Long>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullFromUnderlyingSource(@SevenOrNullSource amount: Money?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun lookalike(@LongSource([1]) amount: Money) {
        }

        @GeneratedParametersTest(filters = ["onlyTw"])
        fun prefixOnly(@LongSource([1]) amount: Money) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun overLong(@LongSource([0, 1]) amount: Money) {
            check(amount.cents in 0L..1L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun overLongFromTwoSources(@LongRangeSource(min = 1, max = 2) @LongSource([5]) amount: Money) {
            check(amount.cents in setOf(1L, 2L, 5L))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun overInt(@IntSource([3, 4]) count: Count) {
            check(count.value in 3..4)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun overString(@StringSource(["a", "b"]) name: Name) {
            check(name.value in setOf("a", "b"))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun customMoney(@MoneySource amount: Money) {
            check(amount.cents in setOf(100L, 250L))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun customHouseholdId(@HouseholdIdSource id: HouseholdId) {
            check(id.value in setOf(FIRST_HOUSEHOLD, SECOND_HOUSEHOLD))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun privateConstructor(@LongSource([1, 2]) amount: PrivatelyConstructed) {
            check(amount.cents in 1L..2L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun privateProperty(@LongSource([1, 2]) amount: PrivatelyHeld) {
            check(amount == PrivatelyHeld(1) || amount == PrivatelyHeld(2))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun rejected(@LongSource([0, 1, -1]) amount: Money) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableOverLong(@LongSource([5]) @WithNull amount: Money?) {
            check(amount == null || amount.cents == 5L)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableOverString(@StringSource(["a"]) @WithNull name: Name?) {
            check(name == null || name.value == "a")
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun mixed(@IntSource([1, 2]) n: Int, @LongSource([0, 1]) amount: Money, flag: Boolean) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun byConvention(@LongSource([0, 1, 2]) amount: Money, @IntSource([1, 2]) n: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}", filters = ["onlyTwo"])
        fun explicitFilter(@LongSource([1, 2, 3]) amount: Money) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun withDefault(@LongSource([1, 2, 3]) amount: Money) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun rejectedThroughFilter(@LongSource([1, -1]) amount: Money) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun underlyingTypeFilter(@LongSource([1]) amount: Money) {
        }

        @GeneratedParametersTest(name = "{arguments}", strategy = GenerationStrategy.PAIRWISE)
        fun pairwise(@LongSource([0, 1]) amount: Money, @IntSource([1, 2]) count: Count, flag: Boolean) {
        }

        @GeneratedParametersTest
        fun withNullOnNonNull(@LongSource([1]) @WithNull amount: Money) {
        }

        @GeneratedParametersTest
        fun wrongUnderlying(@LongSource([1]) name: Name) {
        }

        @GeneratedParametersTest
        fun unannotated(@IntSource([1]) n: Int, flag: Flag) {
        }

        companion object {
            @JvmStatic
            fun byConvention_filter(amount: Money, n: Int): Boolean = amount.cents < n

            @JvmStatic
            fun onlyTwo(amount: Money): Boolean = amount.cents == 2L

            @JvmStatic
            fun withDefault_filter_small(amount: Money = Money(1)): Boolean = amount.cents < 2

            @JvmStatic
            fun rejectedThroughFilter_filter(amount: Money): Boolean = amount.cents > 5

            @JvmStatic
            fun underlyingTypeFilter_filter(amount: Long): Boolean = amount > 0

            /** Shares the `lookalike_filter` prefix without being a filter for it; applied, it would reject everything. */
            @JvmStatic
            fun lookalike_filtering(amount: Money): Boolean = false
        }
    }

    /*
     * The context-parameter fixtures have classes of their own: kotlin-reflect before 2.4 fails when a
     * lookup in a class reaches one, which under -PkotlinRuntime took other tests of that class with it.
     */
    class ContextParameterFixture {

        @GeneratedParametersTest(filters = ["contextRule"])
        fun contextParameter(@IntSource([1]) n: Int, @LongSource([1]) amount: Money) {
        }

        companion object {
            context(n: Int)
            @JvmStatic
            fun contextRule(amount: Money): Boolean = amount.cents < n
        }
    }

    class ContextParameterFilterFixture {

        @GeneratedParametersTest(name = "{arguments}", filters = ["boxedInContext"])
        fun contextAnyBox(@IntSource([1]) n: Int, @ValuesFrom("anyBoxes") box: AnyBox) {
        }

        companion object {
            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("x"), AnyBox("y"))

            context(n: Int)
            @JvmStatic
            fun boxedInContext(box: AnyBox): Boolean = box.value is AnyBox
        }
    }

    private fun assumeKotlinReflectReadsContextParameters() {
        assumeTrue(
            KotlinVersion.CURRENT.isAtLeast(2, 4),
            "kotlin-reflect ${KotlinVersion.CURRENT} can't read context parameters"
        )
    }
}

private val FIRST_HOUSEHOLD: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")
private val SECOND_HOUSEHOLD: UUID = UUID.fromString("00000000-0000-0000-0000-000000000002")

@JvmInline
value class Money(val cents: Long) {
    init {
        require(cents >= 0) { "cents must be >= 0" }
    }
}

@JvmInline
value class PrivatelyConstructed private constructor(val cents: Long)

@JvmInline
value class PrivatelyHeld(private val cents: Long)

@JvmInline
value class Count(val value: Int)

@JvmInline
value class Name(val value: String)

@JvmInline
value class HouseholdId(val value: UUID)

@JvmInline
value class Flag(val value: Boolean)

@JvmInline
value class Box<T>(val value: T)

@JvmInline
value class AnyBox(val value: Any)

@JvmInline
value class AnyBoxBox<T : AnyBox>(val value: T)

@JvmInline
value class Label(val text: CharSequence) : CharSequence by text

@JvmInline
value class Tagged(val box: AnyBox)

@JvmInline
value class Wallet(val money: Money)

@JvmInline
value class Handle(val name: Name)

@JvmInline
value class OuterMoney(val inner: Money?)

@JvmInline
value class OuterName(val inner: Name?)

@JvmInline
value class OuterBox(val inner: Box<Int>?)

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class ResolvedBox

/**
 * Whether JUnit's engine called the running test, rather than this extension. The engine's frames
 * sit between the test and the extension's interceptor only when the interceptor let JUnit go ahead.
 */
private fun calledByJupiterEngine(): Boolean {
    val frames = Thread.currentThread().stackTrace
    val interceptor = frames.indexOfFirst { it.className == GeneratedParametersTestInvocationContext::class.java.name }
    return frames.take(interceptor).any { it.className.startsWith("org.junit.jupiter.engine.") }
}

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(SevenOrNullSourceDataProvider::class)
annotation class SevenOrNullSource

class SevenOrNullSourceDataProvider : AbstractAnnotatedParameterDataProvider<Long, SevenOrNullSource>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Long?> = listOf(7L, null)
}

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(MoneySourceDataProvider::class)
annotation class MoneySource

class MoneySourceDataProvider : AbstractAnnotatedParameterDataProvider<Money, MoneySource>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Money> = listOf(Money(100), Money(250))
}

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(HouseholdIdSourceDataProvider::class)
annotation class HouseholdIdSource

class HouseholdIdSourceDataProvider : AbstractAnnotatedParameterDataProvider<HouseholdId, HouseholdIdSource>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<HouseholdId> =
        listOf(HouseholdId(FIRST_HOUSEHOLD), HouseholdId(SECOND_HOUSEHOLD))
}
