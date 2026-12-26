package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.defaultimpls.Amount
import com.wesleyhome.test.jupiter.defaultimpls.Bodies
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsContract
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsOverride
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsPairs
import com.wesleyhome.test.jupiter.nobridge.NoBridgeOverloaded
import com.wesleyhome.test.jupiter.nobridge.NoBridgeOverridden
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.RepeatedTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver
import org.junit.platform.engine.DiscoverySelector
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectClass
import org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod
import org.junit.platform.testkit.engine.EngineTestKit
import org.junit.platform.testkit.engine.Event
import kotlin.reflect.KClass

/**
 * Tests inherited from a generic interface. The class that binds the type parameter gets a bridge to
 * each, such as `f(int)` to `f(Object)`, which JUnit discovers beside the interface's method or
 * instead of it. These run whole classes, since which of the two JUnit finds is the point.
 */
class InterfaceBridgeTest {

    /** JUnit takes `f(String)` to override `f(Object)`, so it finds the bridge alone. */
    @Test
    fun testABridgeFoundAloneRunsTheTest() {
        for (fixture in listOf(StringFixture::class, ThroughStringsFixture::class, SharedParentFixture::class)) {
            assertRan(fixture, "default a", "default b", "defaultImpls a", "defaultImpls b")
        }
        for (fixture in listOf(NullableIntFixture::class, ThroughNumbersFixture::class)) {
            assertRan(fixture, "default 1", "default 2", "defaultImpls 1", "defaultImpls 2")
        }
        assertRan(ArrayFixture::class, "default [a]", "defaultImpls [a]")
        assertRan(PriceThroughComparableFixture::class, "default Price(cents=1)", "defaultImpls Price(cents=1)")
    }

    /** JUnit finds the interface's method beside `f(int)`, except when it's compiled to an abstract one. */
    @Test
    fun testABridgeBesideTheInterfacesMethodLeavesTheTestToIt() {
        val ints = arrayOf("default 1", "default 2", "defaultImpls 1", "defaultImpls 2")
        assertRan(IntFixture::class, *ints, besides = "IntFixture.fromDefault(int)")
        assertRan(ThroughIntsFixture::class, *ints, besides = "Ints.fromDefault(int)")
        assertRan(NumbersAndContractFixture::class, *ints, besides = "Numbers.fromDefault(java.lang.Number)")
        assertRan(OuterFixture.InnerFixture::class, *ints, besides = "OuterFixture\$InnerFixture.fromDefault(int)")
    }

    /** The bridge takes what the value class wraps, and the body still receives the value class. */
    @Test
    fun testATestBoundToAValueClassReceivesIt() {
        assertRan(AmountFixture::class, "default Amount(cents=1)", "defaultImpls Amount(cents=1)", besides = "AmountFixture.fromDefault-")
        assertRan(NullableAmountFixture::class, "default Amount(cents=1)", "defaultImpls Amount(cents=1)", besides = "NullableAmountFixture.fromDefault-")
        assertRan(AnyBoxFixture::class, "default AnyBox(value=a)", "defaultImpls AnyBox(value=a)", besides = "AnyBoxFixture.fromDefault-")
    }

    /** The body would get a box in a box where the value class compiles to `Object`, and the test would still pass. */
    @Test
    fun testATestBoundToATypeParameterOfAValueClassReceivesIt() {
        assertRan(BoundedBoxFixture::class, "default Box(value=a)", "defaultImpls Box(value=a)", besides = "BoundedBox.fromDefault-")
        assertRan(BoundedWeightFixture::class, "default Weight(grams=1)", "defaultImpls Weight(grams=1)", besides = "BoundedWeight.fromDefault-")
        assertRan(NullableBoundFixture::class, "defaultImpls Weight(grams=1)")
    }

    /** The class's method has the interface's signature, so Kotlin reflection describes it and nothing changes. */
    @Test
    fun testATestBoundToTheTypeParametersUpperBoundRunsAsBefore() {
        assertRan(AnyFixture::class, "default 1", "default a", "defaultImpls 1", "defaultImpls a")
    }

    /** A build tool or an IDE can select one method, and nothing but the bridge says that the test didn't run then. */
    @Test
    fun testABridgeSelectedWithoutTheInterfacesMethodDoesNotPass() {
        val run = Run(selectMethod(IntFixture::class.java, "fromDefault", Int::class.javaPrimitiveType!!))

        assertThat(run.bodies).isEmpty()
        assertThat(run.passed).isEmpty()
        assertThat(run.aborted).containsExactly(
            "JUnit runs this test as [public default void $OWNER\$DefaultContract.fromDefault(java.lang.Object)]. " +
                "[public void $OWNER\$IntFixture.fromDefault(int)] is skipped, because it's only a bridge Kotlin " +
                "adds to call that method."
        )
    }

    /** `high_low` is declared the other way around, so it binds by name, which only the interface's method has. */
    @Test
    fun testFiltersApplyToAnInheritedTest() {
        assertRan(FilteredFixture::class, "defaultImpls Amount(cents=2)")
        assertRan(PairsFixture::class, "pair 1, 2")
    }

    @Test
    fun testANullReachesAnInheritedTest() {
        assertRan(WithNullFixture::class, "withNull a", "withNull null")
    }

    /**
     * What a bridge runs isn't clear when the hierarchy declares the test twice. Whatever JUnit runs
     * beside it stays as it was.
     */
    @Test
    fun testABridgeIsRefusedWhenAnInterfaceOverridesTheTest() {
        assertRefused(OverriddenStringFixture::class, "fromDefault", listOf("DefaultContract", "DefaultOverride"))
        assertRefused(OverriddenIntFixture::class, "fromDefault", listOf("DefaultContract", "DefaultOverride"), "override 1")
        assertRefused(DiamondFixture::class, "fromDefault", listOf("DefaultContract", "DefaultOverride"))
        assertRefused(SuperclassAndOverrideFixture::class, "fromDefault", listOf("DefaultContract", "DefaultOverride"))
        assertRefused(
            OverriddenDefaultImplsFixture::class, "fromDefaultImpls",
            listOf("DefaultImplsContract", "DefaultImplsOverride"), owner = "com.wesleyhome.test.jupiter.defaultimpls."
        )
    }

    /** `Numbers` has `f(Number)`, which the subclass's `f(int)` doesn't override for JUnit but does for Kotlin. */
    @Test
    fun testABridgeIsRefusedWhenASubclassOverridesTheTest() {
        assertRefused(PlainOverrideFixture::class, "fromDefault", listOf("DefaultContract", "PlainOverrideFixture"))
        assertRefused(
            AnnotatedOverrideFixture::class, "fromDefault", listOf("AnnotatedOverrideFixture", "DefaultContract"), "own 7"
        )
    }

    @Test
    fun testABridgeIsRefusedBesideAnotherTestOfItsName() {
        assertRefused(OverloadedFixture::class, "fromDefault", listOf("DefaultContract", "OverloadedFixture"), "overload 7")
        assertRefused(TwoContractsFixture::class, "fromDefault", listOf("DefaultContract", "NumberContract"), "number 8")
    }

    /** An overload with more parameters, or a test whose name only starts the same, can't be what the bridge calls. */
    @Test
    fun testABridgeIsClearBesideATestItCannotStandFor() {
        assertRan(OtherCountFixture::class, "default a", "more 7, 8")
        assertRan(
            HyphenatedFixture::class, "adds Amount(cents=1)", "adds-one Amount(cents=1)",
            besides = "HyphenatedFixture.adds"
        )
    }

    /** What the message advises. */
    @Test
    fun testWithoutBridgesTheUnclearTestsRun() {
        assertRan(NoBridgeOverridden::class, "override a", "override b")
        assertRan(NoBridgeOverloaded::class, "contract a", "contract b", "overload 7")
    }

    /** The class overrides the test itself and gets no bridge. An override without annotations runs for the interface's. */
    @Test
    fun testATestTheClassOverridesRunsAsBefore() {
        val run = Run(selectClass(OwnOverrideFixture::class.java))

        assertThat(run.bodies).containsExactly("own 1", "own 2", "own 7")
        assertThat(run.passed).containsExactly("default 1", "default 2", "own 7")
        assertThat(run.failures + run.aborted).isEmpty()
    }

    @Test
    fun testAnOverloadFromJvmOverloadsIsStillRefusedAsOne() {
        val run = Run(selectClass(JvmOverloadsFixture::class.java))

        assertThat(run.bodies).containsExactly("overload 5")
        assertThat(run.failures).containsExactly(
            "@GeneratedParametersTest can't run [public final void $OWNER\$JvmOverloadsFixture.overloaded(int)]: Kotlin " +
                "reflection doesn't describe it, as happens for the overloads @JvmOverloads adds. Remove " +
                "@JvmOverloads from the test."
        )
    }

    /** Neither the interface's method nor the bridge may run the repetitions, which have no values. */
    @Test
    fun testRepetitionsOfAnInheritedTestAreStillRefused() {
        val refusal = "Test annotated with @GeneratedParametersTest cannot be annotated with @RepeatedTest: its " +
            "repetitions can't resolve the generated parameters [value]"
        for (fixture in listOf(RepeatedStringFixture::class, RepeatedIntFixture::class)) {
            val run = Run(selectClass(fixture.java))

            assertThat(run.bodies, fixture.simpleName).isEmpty()
            assertThat(run.passed, fixture.simpleName).isEmpty()
            assertThat(run.failures, fixture.simpleName).containsExactly(refusal)
        }
    }

    /** Each of [names] is both an invocation that passed and a body that ran, once. Only the bridge in [besides] did nothing. */
    private fun assertRan(fixture: KClass<*>, vararg names: String, besides: String? = null) {
        val run = Run(selectClass(fixture.java))
        assertThat(run.failures, fixture.simpleName).isEmpty()
        assertThat(run.bodies, fixture.simpleName).isEqualTo(names.toList())
        assertThat(run.passed, fixture.simpleName).isEqualTo(names.toList())
        assertThat(run.aborted.all { "$OWNER\$$besides" in it.substringAfter("]. [") }, "${run.aborted}").isEqualTo(true)
        assertThat(run.aborted.isEmpty(), "${run.aborted}").isEqualTo(besides == null)
    }

    private fun assertRefused(
        fixture: KClass<*>, test: String, declaredIn: List<String>, vararg ran: String, owner: String = "$OWNER\$"
    ) {
        val run = Run(selectClass(fixture.java))
        assertThat(run.bodies, fixture.simpleName).isEqualTo(ran.toList())
        assertThat(run.passed, fixture.simpleName).isEqualTo(ran.toList())
        assertThat(run.aborted, fixture.simpleName).isEmpty()
        assertThat(run.failures.map { it.substringAfter("]: ") }.distinct(), fixture.simpleName).containsExactly(
            "it's a bridge Kotlin adds for a test inherited from an interface, and which of these it stands for " +
                "isn't clear: ${declaredIn.map { "$owner$it.$test" }}. Give them different names, or compile the " +
                "interfaces and the classes that implement them with -jvm-default=no-compatibility, which adds no bridges."
        )
    }

    private class Run(selector: DiscoverySelector) {
        private val events = EngineTestKit.engine("junit-jupiter").selectors(selector).execute().allEvents()

        /** Sorted, like the rest, because the order of methods isn't what's tested. */
        val bodies: List<String> = Bodies.drain().sorted()
        val passed = events.succeeded().list().filter { it.testDescriptor.isTest }.map { it.testDescriptor.displayName }.sorted()
        val failures = events.failed().list().map(::messageOf)
        val aborted = events.aborted().list().map(::messageOf)

        private fun messageOf(event: Event): String =
            event.getRequiredPayload(TestExecutionResult::class.java).throwable.get().message!!
    }

    interface DefaultContract<T> {
        @GeneratedParametersTest(name = "default {arguments}")
        fun fromDefault(@ValuesFrom("values") value: T) = Bodies.ran("default", value)
    }

    class StringFixture : DefaultContract<String>, DefaultImplsContract<String> {
        companion object {
            fun values() = listOf("a", "b")
        }
    }

    abstract class Strings : DefaultContract<String>, DefaultImplsContract<String>

    class ThroughStringsFixture : Strings() {
        companion object {
            fun values() = listOf("a", "b")
        }
    }

    interface OneParent<T> : DefaultContract<T>, DefaultImplsContract<T>

    interface OtherParent<T> : DefaultContract<T>, DefaultImplsContract<T>

    class SharedParentFixture : OneParent<String>, OtherParent<String> {
        companion object {
            fun values() = listOf("a", "b")
        }
    }

    class NullableIntFixture : DefaultContract<Int?>, DefaultImplsContract<Int?> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    /** Its bridges take a `Number`, and what the type parameter is bound to is up to its subclass. */
    abstract class Numbers<N : Number> : DefaultContract<N>, DefaultImplsContract<N>

    class ThroughNumbersFixture : Numbers<Int>() {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    /** Naming the interface again makes JUnit find its method beside the one that takes a `Number`. */
    class NumbersAndContractFixture : Numbers<Int>(), DefaultContract<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class ArrayFixture : DefaultContract<Array<String>>, DefaultImplsContract<Array<String>> {
        companion object {
            fun values() = listOf(arrayOf("a"))
        }
    }

    @JvmInline
    value class Price(val cents: Long) : Comparable<Price> {
        override fun compareTo(other: Price): Int = cents.compareTo(other.cents)
    }

    /** Its bridges take a `Comparable`, so a value class stays in its box. */
    abstract class Comparables<C : Comparable<C>> : DefaultContract<C>, DefaultImplsContract<C>

    class PriceThroughComparableFixture : Comparables<Price>() {
        companion object {
            fun values() = listOf(Price(1))
        }
    }

    class IntFixture : DefaultContract<Int>, DefaultImplsContract<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    abstract class Ints : DefaultContract<Int>, DefaultImplsContract<Int>

    class ThroughIntsFixture : Ints() {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class OuterFixture {
        @Nested
        inner class InnerFixture : DefaultContract<Int>, DefaultImplsContract<Int>

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class AmountFixture : DefaultContract<Amount>, DefaultImplsContract<Amount> {
        companion object {
            fun values() = listOf(Amount(1))
        }
    }

    class NullableAmountFixture : DefaultContract<Amount?>, DefaultImplsContract<Amount?> {
        companion object {
            fun values() = listOf(Amount(1))
        }
    }

    @JvmInline
    value class AnyBox(val value: Any)

    class AnyBoxFixture : DefaultContract<AnyBox>, DefaultImplsContract<AnyBox> {
        companion object {
            fun values() = listOf(AnyBox("a"))
        }
    }

    @JvmInline
    value class Box<T>(val value: T)

    abstract class BoundedBox<B : Box<String>, P : B> : DefaultContract<P>, DefaultImplsContract<P>

    class BoundedBoxFixture : BoundedBox<Box<String>, Box<String>>() {
        companion object {
            fun values() = listOf(Box("a"))
        }
    }

    interface Sized

    @JvmInline
    value class Weight(val grams: Long) : Sized

    abstract class BoundedWeight<P> : DefaultContract<P>, DefaultImplsContract<P> where P : Sized, P : Weight

    class BoundedWeightFixture : BoundedWeight<Weight>() {
        companion object {
            fun values() = listOf(Weight(1))
        }
    }

    abstract class NullableBound<P : Weight> : DefaultImplsContract<P?>

    class NullableBoundFixture : NullableBound<Weight>() {
        companion object {
            fun values() = listOf(Weight(1))
        }
    }

    class AnyFixture : DefaultContract<Any>, DefaultImplsContract<Any> {
        companion object {
            fun values() = listOf<Any>(1, "a")
        }
    }

    class FilteredFixture : DefaultImplsContract<Amount> {
        companion object {
            fun values() = listOf(Amount(1), Amount(2))

            fun fromDefaultImpls_filter(value: Amount) = value.cents > 1
        }
    }

    class LongResolver : ParameterResolver {
        override fun supportsParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext) =
            parameterContext.index == 2

        override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Any = 3
    }

    @ExtendWith(LongResolver::class)
    class PairsFixture : DefaultImplsPairs<Int> {
        companion object {
            fun pair_filter(high: Int, low: Int) = low < high
        }
    }

    interface WithNullContract<T> {
        @GeneratedParametersTest(name = "withNull {arguments}")
        fun withNull(@WithNull @ValuesFrom("values") value: T) = Bodies.ran("withNull", value)
    }

    class WithNullFixture : WithNullContract<String> {
        companion object {
            fun values() = listOf("a")
        }
    }

    interface DefaultOverride<T> : DefaultContract<T> {
        @GeneratedParametersTest(name = "override {arguments}")
        override fun fromDefault(@ValuesFrom("values") value: T) = Bodies.ran("override", value)
    }

    class OverriddenStringFixture : DefaultOverride<String> {
        companion object {
            fun values() = listOf("a")
        }
    }

    class OverriddenIntFixture : DefaultOverride<Int> {
        companion object {
            fun values() = listOf(1)
        }
    }

    class DiamondFixture : DefaultContract<String>, DefaultOverride<String> {
        companion object {
            fun values() = listOf("a")
        }
    }

    abstract class DefaultStrings : DefaultContract<String>

    /** The class calls the interface's override, and the superclass's bridge the test it overrides. */
    class SuperclassAndOverrideFixture : DefaultStrings(), DefaultOverride<String> {
        companion object {
            fun values() = listOf("a")
        }
    }

    class OverriddenDefaultImplsFixture : DefaultImplsOverride<Int> {
        companion object {
            fun values() = listOf(1)
        }
    }

    abstract class DefaultNumbers<N : Number> : DefaultContract<N>

    class PlainOverrideFixture : DefaultNumbers<Int>() {
        override fun fromDefault(value: Int) = Bodies.ran("own", value)

        companion object {
            fun values() = listOf(1)
        }
    }

    class AnnotatedOverrideFixture : DefaultNumbers<Int>() {
        @GeneratedParametersTest(name = "own {arguments}")
        override fun fromDefault(@IntSource([7]) value: Int) = Bodies.ran("own", value)

        companion object {
            fun values() = listOf(1)
        }
    }

    class OverloadedFixture : DefaultContract<String> {
        @GeneratedParametersTest(name = "overload {arguments}")
        fun fromDefault(@LongSource([7]) value: Long) = Bodies.ran("overload", value)

        companion object {
            fun values() = listOf("a")
        }
    }

    interface NumberContract<N : Number> {
        @GeneratedParametersTest(name = "number {arguments}")
        fun fromDefault(@IntSource([8]) value: N) = Bodies.ran("number", value)
    }

    class TwoContractsFixture : DefaultContract<String>, NumberContract<Int> {
        companion object {
            fun values() = listOf("a")
        }
    }

    class OtherCountFixture : DefaultContract<String> {
        @GeneratedParametersTest(name = "more {arguments}")
        fun fromDefault(@IntSource([7]) value: Int, @IntSource([8]) other: Int) = Bodies.ran("more", "$value, $other")

        companion object {
            fun values() = listOf("a")
        }
    }

    interface HyphenatedContract<T> {
        @GeneratedParametersTest(name = "adds {arguments}")
        fun adds(@LongSource([1]) value: T) = Bodies.ran("adds", value)

        @GeneratedParametersTest(name = "adds-one {arguments}")
        fun `adds-one`(@LongSource([1]) value: T) = Bodies.ran("adds-one", value)
    }

    class HyphenatedFixture : HyphenatedContract<Amount>

    class OwnOverrideFixture : DefaultContract<Int> {
        @GeneratedParametersTest(name = "own {arguments}")
        override fun fromDefault(@IntSource([7]) value: Int) = Bodies.ran("own", value)

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class JvmOverloadsFixture {
        @GeneratedParametersTest(name = "overload {arguments}")
        @JvmOverloads
        fun overloaded(@IntSource([5]) value: Int, @IntSource([6]) other: Int = 6) = Bodies.ran("overload", value)
    }

    interface RepeatedContract<T> {
        @RepeatedTest(2)
        @GeneratedParametersTest
        fun repeated(@ValuesFrom("values") value: T) = Bodies.ran("repeated", value)
    }

    class RepeatedStringFixture : RepeatedContract<String> {
        companion object {
            fun values() = listOf("a")
        }
    }

    class RepeatedIntFixture : RepeatedContract<Int> {
        companion object {
            fun values() = listOf(1)
        }
    }

    private companion object {
        const val OWNER = "com.wesleyhome.test.jupiter.generator.InterfaceBridgeTest"
    }
}
