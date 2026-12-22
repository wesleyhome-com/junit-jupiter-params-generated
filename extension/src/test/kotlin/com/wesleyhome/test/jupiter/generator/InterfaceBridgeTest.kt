package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.defaultimpls.Amount
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsContract
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsHyphenated
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsOverride
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsShapes
import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsWithNull
import com.wesleyhome.test.jupiter.defaultimpls.FilteredBooleanReceiver
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.RepeatedTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolver
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectClass
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.testkit.engine.EngineExecutionResults
import org.junit.platform.testkit.engine.EngineTestKit
import kotlin.reflect.KClass

/**
 * Tests inherited from a generic interface. The class that binds the type parameter gets a bridge to
 * each, such as `f(int)` to `f(Object)`, which JUnit discovers beside the interface's method or
 * instead of it. These run whole classes, since which of the two JUnit finds is the point.
 */
class InterfaceBridgeTest {

    @Test
    fun testATestBoundToAPrimitiveRunsOnce() {
        assertRunsOnce(IntFixture::class, "1", "2")
        assertRunsOnce(LongFixture::class, "1", "2")
        assertRunsOnce(DoubleFixture::class, "1.5")
        assertRunsOnce(FloatFixture::class, "1.5")
        assertRunsOnce(BooleanFixture::class, "false", "true")
        assertRunsOnce(CharFixture::class, "a")
        assertRunsOnce(ShortFixture::class, "1")
        assertRunsOnce(ByteFixture::class, "1")
    }

    @Test
    fun testATestBoundToAReferenceTypeRunsOnce() {
        assertRunsOnce(StringFixture::class, "a", "b")
        assertRunsOnce(NullableIntFixture::class, "1", "2")
        assertRunsOnce(EnumFixture::class, "LONG")
        assertRunsOnce(ArrayFixture::class, "[a]")
    }

    /** The class's method has the interface's signature, so Kotlin reflection describes it and it needs no resolving. */
    @Test
    fun testATestBoundToTheTypeParametersUpperBoundRunsOnce() {
        assertRunsOnce(AnyFixture::class, "1", "a")
    }

    /** The bridge takes what the value class wraps, and the test body still receives the value class. */
    @Test
    fun testATestBoundToAValueClassRunsOnce() {
        assertRunsOnce(AmountFixture::class, "Amount(cents=1)", "Amount(cents=2)")
        assertRunsOnce(NullableAmountFixture::class, "Amount(cents=1)")
        assertRunsOnce(LabelFixture::class, "Label(text=a)")
        assertRunsOnce(AnyBoxFixture::class, "AnyBox(value=a)")
        assertRunsOnce(NestedBoxFixture::class, "NestedBox(amount=Amount(cents=1))")
        assertRunsOnce(UIntFixture::class, "1")
    }

    @Test
    fun testATestInheritedThroughAnotherClassRunsOnce() {
        assertRunsOnce(ThroughBoundMiddleFixture::class, "1", "2")
        assertRunsOnce(ThroughNumberMiddleFixture::class, "1", "2")
        assertRunsOnce(NumberMiddleAndInterfaceFixture::class, "1", "2")
        assertRunsOnce(OuterFixture.InnerFixture::class, "1", "2")
        assertThat(ranIn(NumberOverrideFixture::class)).isEqualTo(mapOf("fromDefault" to listOf("overridden 1", "overridden 2")))
    }

    @Test
    fun testFiltersApplyToAnInheritedTest() {
        assertRunsOnce(FilteredFixture::class, "2")
        assertRunsOnce(FilteredAmountFixture::class, "Amount(cents=2)")
        assertThat(ranIn(SeveralFixture::class)).isEqualTo(mapOf("several" to listOf("count=1, first=1, second=a", "count=2, first=1, second=b")))
    }

    /** `Boolean` would be generated if the test declared it, and isn't through a type parameter (#135). */
    @Test
    fun testAnUnannotatedTypeParameterIsLeftToAnotherResolver() {
        assertThat(ranIn(ShapesFixture::class)).isEqualTo(
            mapOf("unannotated" to listOf("count=1", "count=2"), "receiver" to listOf("Amount(cents=4)", "null"))
        )
    }

    /** Without `-java-parameters`, the interface's class file doesn't name these parameters, and the bridge's does. */
    @Test
    fun testAFilterNamesTheParametersOfAnInheritedTestWithAReceiver() {
        assertThat(ranIn(FilteredReceiverFixture::class)).isEqualTo(mapOf("filteredReceiver" to listOf("low=1, high=2")))
    }

    @Test
    fun testTheMostSpecificInterfaceDeclaresTheTest() {
        assertThat(ranIn(DiamondFixture::class)).isEqualTo(mapOf("fromDefaultImpls" to listOf("overridden 1", "overridden 2")))
        assertThat(ranIn(ReversedDiamondFixture::class)).isEqualTo(ranIn(DiamondFixture::class))
    }

    /** JUnit finds a method with the interface's signature here, but it isn't a test and runs nothing. */
    @Test
    fun testAMethodWithTheInterfacesSignatureThatIsNoTestDoesNotReplaceIt() {
        assertThat(ranIn(SameSignatureFixture::class)).isEqualTo(mapOf("fromDefaultImpls" to listOf("1", "2")))
    }

    @Test
    fun testInheritedTestsWithTheSameNameAreToldApartByTheirTypes() {
        assertThat(ranIn(SameNameFixture::class)).isEqualTo(mapOf("fromDefault" to listOf("8", "a", "b")))
    }

    @Test
    fun testInheritedTestsAreToldApartByTheirNamesWhenOneStartsWithTheOther() {
        assertThat(ranIn(HyphenatedFixture::class).values.flatten())
            .containsExactlyInAnyOrder("adds Amount(cents=1)", "adds-one Amount(cents=1)")
    }

    @Test
    fun testABridgeThatFitsSeveralInheritedTestsIsRefusedAsABridge() {
        val results = execute(AmbiguousFixture::class)

        assertThat(ranIn(results)).isEqualTo(mapOf("fromDefault" to listOf("Amount(cents=1)", "Price(cents=8)")))
        val bridges = AmbiguousFixture::class.java.declaredMethods.filter { it.name.startsWith("fromDefault-") }
        assertThat(failuresOf(results)).containsExactlyInAnyOrder(
            *bridges.map {
                "@GeneratedParametersTest can't run [$it]: it's a bridge Kotlin adds for a test inherited from an " +
                    "interface, and more than one inherited function could be that test. Give the inherited " +
                    "functions different names."
            }.toTypedArray()
        )
        assertThat(bridges.size).isEqualTo(2)
    }

    /** An override runs in place of the interface's body, for the annotations of both, as it always has. */
    @Test
    fun testAnOverriddenTestRunsAsBefore() {
        assertThat(ranIn(OverridingFixture::class)).isEqualTo(mapOf("fromDefault" to listOf("1", "2")))
        assertThat(ranIn(AnnotatedOverrideFixture::class)).isEqualTo(mapOf("fromDefault" to listOf("1", "2", "7")))
    }

    @Test
    fun testAnOverloadTheClassDeclaresIsNotABridge() {
        assertThat(ranIn(OverloadedFixture::class)).isEqualTo(
            mapOf("fromDefault" to listOf("1", "2", "5, 6", "7", "8", "null"), "fromDefaultImpls" to listOf("1", "2"))
        )
    }

    @Test
    fun testAnOverloadFromJvmOverloadsIsStillRefusedAsOne() {
        val results = execute(JvmOverloadsFixture::class)

        assertThat(ranIn(results)).isEqualTo(
            mapOf("fromDefault" to listOf("1", "2", "5, 6"), "fromDefaultImpls" to listOf("1", "2"))
        )
        assertThat(failuresOf(results)).containsExactly(
            "@GeneratedParametersTest can't run [public final void " +
                "com.wesleyhome.test.jupiter.generator.InterfaceBridgeTest\$JvmOverloadsFixture.fromDefault(int)]: " +
                "Kotlin reflection doesn't describe it, as happens for the overloads @JvmOverloads adds. Remove " +
                "@JvmOverloads from the test."
        )
    }

    @Test
    fun testRepetitionsOfAnInheritedTestAreRefusedOnTheBridgeToo() {
        val results = execute(RepeatedFixture::class)

        assertThat(results.testEvents().started().list()).isEmpty()
        assertThat(failuresOf(results).distinct()).containsExactly(
            "Test annotated with @GeneratedParametersTest cannot be annotated with @RepeatedTest: its repetitions " +
                "can't resolve the generated parameters [value]"
        )
    }

    /** Only the bridge may run nothing: a source with no values still fails the test it's on. */
    @Test
    fun testATestWithNoValuesStillFails() {
        assertThat(failuresOf(execute(NoValuesFixture::class))).containsExactly(
            "Provider [GeneratedParametersTestExtension] did not provide any invocation contexts, but was expected " +
                "to do so. You may override mayReturnZeroTestTemplateInvocationContexts() to allow this."
        )
    }

    @Test
    fun testWithNullIsCheckedAgainstTheTypeTheBridgeTakes() {
        assertThat(failuresOf(execute(WithNullFixture::class)))
            .containsExactly("@WithNull cannot be applied to [value]: int cannot hold null")
    }

    private fun assertRunsOnce(fixture: KClass<*>, vararg names: String) =
        assertThat(ranIn(fixture), fixture.simpleName)
            .isEqualTo(mapOf("fromDefault" to names.toList(), "fromDefaultImpls" to names.toList()))

    private fun execute(fixture: KClass<*>): EngineExecutionResults =
        EngineTestKit.engine("junit-jupiter").selectors(selectClass(fixture.java)).execute()

    /** The sorted invocations of each test function, by the name it's declared with, once nothing in the class failed. */
    private fun ranIn(fixture: KClass<*>): Map<String, List<String>> {
        val results = execute(fixture)
        assertThat(failuresOf(results), fixture.simpleName).isEmpty()
        return ranIn(results)
    }

    private fun ranIn(results: EngineExecutionResults): Map<String, List<String>> =
        results.testEvents().succeeded().list().map { it.testDescriptor }.groupBy(
            { (it.source.get() as MethodSource).methodName.replace(VALUE_CLASS_HASH, "") },
            { it.displayName }
        ).mapValues { (_, names) -> names.sorted() }

    private fun failuresOf(results: EngineExecutionResults): List<String?> =
        results.allEvents().failed().list()
            .map { it.getRequiredPayload(TestExecutionResult::class.java).throwable.get().message }

    interface DefaultContract<T> {
        val expected: List<T>

        @GeneratedParametersTest(name = "{arguments}")
        fun fromDefault(@ValuesFrom("values") value: T) {
            check(value in expected) { "received $value" }
        }
    }

    abstract class Expecting<T>(val expected: List<T>)

    class IntFixture : Expecting<Int>(values()), DefaultContract<Int>, DefaultImplsContract<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class LongFixture : Expecting<Long>(values()), DefaultContract<Long>, DefaultImplsContract<Long> {
        companion object {
            fun values() = listOf(1L, 2L)
        }
    }

    class DoubleFixture : Expecting<Double>(values()), DefaultContract<Double>, DefaultImplsContract<Double> {
        companion object {
            fun values() = listOf(1.5)
        }
    }

    class FloatFixture : Expecting<Float>(values()), DefaultContract<Float>, DefaultImplsContract<Float> {
        companion object {
            fun values() = listOf(1.5f)
        }
    }

    class BooleanFixture : Expecting<Boolean>(values()), DefaultContract<Boolean>, DefaultImplsContract<Boolean> {
        companion object {
            fun values() = listOf(true, false)
        }
    }

    class CharFixture : Expecting<Char>(values()), DefaultContract<Char>, DefaultImplsContract<Char> {
        companion object {
            fun values() = listOf('a')
        }
    }

    class ShortFixture : Expecting<Short>(values()), DefaultContract<Short>, DefaultImplsContract<Short> {
        companion object {
            fun values() = listOf(1.toShort())
        }
    }

    class ByteFixture : Expecting<Byte>(values()), DefaultContract<Byte>, DefaultImplsContract<Byte> {
        companion object {
            fun values() = listOf(1.toByte())
        }
    }

    class StringFixture : Expecting<String>(values()), DefaultContract<String>, DefaultImplsContract<String> {
        companion object {
            fun values() = listOf("a", "b")
        }
    }

    class AnyFixture : Expecting<Any>(values()), DefaultContract<Any>, DefaultImplsContract<Any> {
        companion object {
            fun values() = listOf<Any>(1, "a")
        }
    }

    class NullableIntFixture : Expecting<Int?>(values()), DefaultContract<Int?>, DefaultImplsContract<Int?> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class EnumFixture : Expecting<Size>(values()), DefaultContract<Size>, DefaultImplsContract<Size> {
        companion object {
            fun values() = listOf(Size.LONG)
        }
    }

    enum class Size { SHORT, LONG }

    class ArrayFixture :
        Expecting<Array<String>>(values()), DefaultContract<Array<String>>, DefaultImplsContract<Array<String>> {
        companion object {
            private val array = arrayOf("a")

            fun values() = listOf(array)
        }
    }

    class AmountFixture : Expecting<Amount>(values()), DefaultContract<Amount>, DefaultImplsContract<Amount> {
        companion object {
            fun values() = listOf(Amount(1), Amount(2))
        }
    }

    class NullableAmountFixture : Expecting<Amount?>(values()), DefaultContract<Amount?>, DefaultImplsContract<Amount?> {
        companion object {
            fun values() = listOf(Amount(1))
        }
    }

    @JvmInline
    value class Label(val text: String)

    class LabelFixture : Expecting<Label>(values()), DefaultContract<Label>, DefaultImplsContract<Label> {
        companion object {
            fun values() = listOf(Label("a"))
        }
    }

    @JvmInline
    value class AnyBox(val value: Any)

    class AnyBoxFixture : Expecting<AnyBox>(values()), DefaultContract<AnyBox>, DefaultImplsContract<AnyBox> {
        companion object {
            fun values() = listOf(AnyBox("a"))
        }
    }

    @JvmInline
    value class NestedBox(val amount: Amount)

    class NestedBoxFixture : Expecting<NestedBox>(values()), DefaultContract<NestedBox>, DefaultImplsContract<NestedBox> {
        companion object {
            fun values() = listOf(NestedBox(Amount(1)))
        }
    }

    class UIntFixture : Expecting<UInt>(values()), DefaultContract<UInt>, DefaultImplsContract<UInt> {
        companion object {
            fun values() = listOf(1u)
        }
    }

    abstract class BoundMiddle : Expecting<Int>(listOf(1, 2)), DefaultContract<Int>, DefaultImplsContract<Int>

    class ThroughBoundMiddleFixture : BoundMiddle() {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    /** Its bridges take a `Number`, and what the type parameter is bound to is up to its subclass. */
    abstract class NumberMiddle<N : Number>(expected: List<N>) :
        Expecting<N>(expected), DefaultContract<N>, DefaultImplsContract<N>

    class ThroughNumberMiddleFixture : NumberMiddle<Int>(values()) {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    /** Naming the interface again makes JUnit discover its method beside the one that takes a `Number`. */
    class NumberMiddleAndInterfaceFixture :
        NumberMiddle<Int>(values()), DefaultContract<Int>, DefaultImplsContract<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    interface NumberOverride<N : Number> : DefaultContract<N> {
        @GeneratedParametersTest(name = "overridden {arguments}")
        override fun fromDefault(@ValuesFrom("values") value: N) {
        }
    }

    class NumberOverrideFixture : Expecting<Int>(values()), NumberOverride<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class OuterFixture {
        @Nested
        inner class InnerFixture : Expecting<Int>(values()), DefaultContract<Int>, DefaultImplsContract<Int>

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class FilteredFixture : Expecting<Int>(values()), DefaultContract<Int>, DefaultImplsContract<Int> {
        companion object {
            fun values() = listOf(1, 2)

            fun fromDefault_filter(value: Int) = value > 1

            fun fromDefaultImpls_filter(value: Int) = value > 1
        }
    }

    class FilteredAmountFixture : Expecting<Amount>(values()), DefaultContract<Amount>, DefaultImplsContract<Amount> {
        companion object {
            fun values() = listOf(Amount(1), Amount(2))

            fun fromDefault_filter(value: Amount) = value.cents > 1

            fun fromDefaultImpls_filter(value: Amount) = value.cents > 1
        }
    }

    interface SeveralContract<T, U> {
        @GeneratedParametersTest(name = "{argumentsWithNames}")
        fun several(@IntSource([1, 2]) count: Int, @IntSource([1]) first: T, info: TestInfo, @StringSource(["a", "b"]) second: U) {
        }

        companion object {
            fun several_filter(second: String, count: Int) = (second == "a") == (count == 1)
        }
    }

    class SeveralFixture : SeveralContract<Int, String>

    class LeadingFlagResolver : ParameterResolver {
        override fun supportsParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext) =
            parameterContext.parameter.type == Boolean::class.javaPrimitiveType

        override fun resolveParameter(parameterContext: ParameterContext, extensionContext: ExtensionContext): Any = true
    }

    @ExtendWith(LeadingFlagResolver::class)
    class ShapesFixture : DefaultImplsShapes<Boolean>

    @ExtendWith(LeadingFlagResolver::class)
    class FilteredReceiverFixture : FilteredBooleanReceiver()

    class DiamondFixture : Expecting<Int>(values()), DefaultImplsContract<Int>, DefaultImplsOverride<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class ReversedDiamondFixture : Expecting<Int>(values()), DefaultImplsOverride<Int>, DefaultImplsContract<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    abstract class SameSignature : Expecting<Int>(listOf(1, 2)) {
        open fun fromDefaultImpls(value: Any?): Unit = error("not the test")
    }

    class SameSignatureFixture : SameSignature(), DefaultImplsContract<Int> {
        companion object {
            fun values() = listOf(1, 2)
        }
    }

    interface NumberContract<N : Number> {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromDefault(@IntSource([8]) value: N) {
        }
    }

    class SameNameFixture : Expecting<String>(values()), DefaultContract<String>, NumberContract<Int> {
        companion object {
            fun values() = listOf("a", "b")
        }
    }

    class HyphenatedFixture : DefaultImplsHyphenated<Amount>

    @JvmInline
    value class Price(val cents: Long) : Comparable<Price> {
        override fun compareTo(other: Price): Int = cents.compareTo(other.cents)
    }

    interface ComparableContract<C : Comparable<C>> {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromDefault(@LongSource([8]) value: C) {
        }
    }

    /** Both bridges take a `long`, and only the hashes in their names differ. */
    class AmbiguousFixture : Expecting<Amount>(values()), DefaultContract<Amount>, ComparableContract<Price> {
        companion object {
            fun values() = listOf(Amount(1))
        }
    }

    class OverridingFixture : Expecting<Int>(values()), DefaultContract<Int> {
        override fun fromDefault(value: Int) {
        }

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class AnnotatedOverrideFixture : Expecting<Int>(values()), DefaultContract<Int> {
        @GeneratedParametersTest(name = "{arguments}")
        override fun fromDefault(@IntSource([7]) value: Int) {
        }

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    class OverloadedFixture : Expecting<Int>(values()), DefaultContract<Int>, DefaultImplsContract<Int> {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromDefault(@IntSource([5]) value: Int, @IntSource([6]) other: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun fromDefault(@IntSource([7]) value: Int?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun fromDefault(@LongSource([8]) value: Long) {
        }

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    /** The overload `fromDefault(int)` overrides the bridge the class inherits, and isn't one itself. */
    class JvmOverloadsFixture : BoundMiddle() {
        @GeneratedParametersTest(name = "{arguments}")
        @JvmOverloads
        fun fromDefault(@IntSource([5]) value: Int, @IntSource([6]) other: Int = 6) {
        }

        companion object {
            fun values() = listOf(1, 2)
        }
    }

    interface RepeatedContract<T> {
        @RepeatedTest(2)
        @GeneratedParametersTest
        fun repeated(@IntSource([4]) value: T) {
        }
    }

    class RepeatedFixture : RepeatedContract<Int>

    interface NoValuesContract<T> {
        @GeneratedParametersTest
        fun noValues(@IntSource([]) value: T) {
        }
    }

    class NoValuesFixture : NoValuesContract<Int>

    class WithNullFixture : DefaultImplsWithNull<Int>

    private companion object {
        val VALUE_CLASS_HASH = Regex("-.{7}$")
    }
}
