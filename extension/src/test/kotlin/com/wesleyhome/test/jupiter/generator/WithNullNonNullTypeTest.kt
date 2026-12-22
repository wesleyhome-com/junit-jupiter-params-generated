package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.messageContains
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.testkit.executeFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ParameterResolutionException
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod
import org.junit.platform.testkit.engine.EngineTestKit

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

    @Test
    fun testOnADefinitelyNonNullTypeParameterIsRefusedBeforeAnythingRuns() {
        assertRefused(DefinitelyNonNullFixture::class.java, "onT", "T & Any")
        assertThat(executeFixture(DefinitelyNonNullFixture::class.java, "onT").testEvents().started().count()).isEqualTo(0)
    }

    @Test
    fun testOnADefinitelyNonNullTypeParameterIsRefusedWhateverItsBoundOrBinding() {
        assertRefused(DefinitelyNonNullBoundToNullableFixture::class.java, "onT", "T & Any")
        assertRefused(DefinitelyNonNullWithNullableBoundFixture::class.java, "onT", "T & Any")
        assertRefused(TypeParametersFixture::class.java, "onMethodLevel", "M & Any")
    }

    @Test
    fun testOnADefinitelyNonNullTypeParameterOfAnInterfaceIsRefused() {
        assertRefused(InterfaceFixture::class.java, "onDefinitelyNonNull", "T & Any")
        assertRefused(InterfaceThroughAnAbstractClassFixture::class.java, "onDefinitelyNonNull", "U & Any")
    }

    @Test
    fun testOtherTypeParametersOfAnInterfaceStillGenerateTheirNull() {
        for (fixture in listOf(InterfaceFixture::class.java, InterfaceThroughAnAbstractClassFixture::class.java)) {
            assertThat(invocationNames(fixture, "onT")).containsExactly("a", "null")
            assertThat(invocationNames(fixture, "onNullable")).containsExactly("a", "null")
        }
    }

    /**
     * Kotlin gives each of these classes a copy of the interface's tests, typed by what the class binds
     * `T` to, but the copies check nothing: the interface's method takes the null as it's declared to.
     * How kotlin-reflect writes the copy's type varies: `V` before Kotlin 2.5, and `V & Any` since.
     */
    @Test
    fun testAnInheritedInterfaceTestIsJudgedByTheTypesTheInterfaceDeclares() {
        val fixtures = listOf(
            BoundToDefinitelyNonNullFixture::class.java,
            BoundToATypeParameterBoundedByDefinitelyNonNullFixture::class.java,
            BoundToDefinitelyNonNullByAnInterfaceFixture::class.java,
            BoundToANonNullTypeParameterFixture::class.java
        )
        for (fixture in fixtures) {
            assertThat(invocationNames(fixture, "onT"), fixture.simpleName).containsExactly("a", "null")
            assertThat(invocationNames(fixture, "onNullable"), fixture.simpleName).containsExactly("a", "null")
            assertThat(executionFailure(fixture, "onDefinitelyNonNull"), fixture.simpleName)
                .isInstanceOf(IllegalArgumentException::class)
                .messageContains("@WithNull cannot be applied to [value]")
        }
        assertThat(invocationNames(BoundToAnyFixture::class.java, "onT")).containsExactly("a", "null")
    }

    @Test
    fun testAnOverriddenInterfaceTestIsJudgedByTheOverride() {
        assertRefused(OverriddenInTheClassFixture::class.java, "onT", "U & Any")
        assertRefused(OverriddenInAnInterfaceFixture::class.java, "onT", "U & Any")
        assertRefused(OverriddenBesideTheOriginalFixture::class.java, "onT", "U & Any")
        assertThat(invocationNames(OverriddenBesideASuperclassFixture::class.java, "onT")).containsExactly("a", "null")
    }

    /** The class inherits the annotations of the interface it lists first, and the body of the other one. */
    @Test
    fun testAnInheritedInterfaceTestIsJudgedByTheInterfaceWithItsBody() {
        assertThat(invocationNames(NullableBodyFixture::class.java, "onT")).containsExactly("a", "null")
        assertRefused(DefinitelyNonNullBodyFixture::class.java, "onT", "U & Any")
    }

    /** Selected by its signature, as `executeFixture` takes whichever overload it finds first. */
    @Test
    fun testAnInheritedInterfaceTestIsToldFromItsOverloads() {
        val overload = selectMethod(SignaturesFixture::class.java, "overloaded", Any::class.java)
        val succeeded = EngineTestKit.engine("junit-jupiter").selectors(overload).execute().testEvents().succeeded().list()
        assertThat(succeeded.map { it.testDescriptor.displayName }).containsExactly("a", "null")
    }

    @Test
    fun testAnInheritedInterfaceTestAfterAnExtensionReceiverNamesTheParameterItRefuses() {
        assertThat(executionFailure(SignaturesFixture::class.java, "afterAReceiver"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [other]: S & Any cannot hold null")
    }

    @Test
    fun testTheDefinitelyNonNullTypeParameterIsNamedAmongOthers() {
        assertThat(executionFailure(TypeParametersFixture::class.java, "definitelyNonNullLast"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [other]: U & Any cannot hold null")
        assertThat(invocationNames(TypeParametersFixture::class.java, "definitelyNonNullWithoutANull"))
            .containsExactly("a, b", "null, b")
    }

    /** `V : T & Any` isn't nullable although `T` is. */
    @Test
    fun testOnATypeParameterBoundedByADefinitelyNonNullOneIsRefused() {
        assertRefused(TypeParametersFixture::class.java, "boundedByDefinitelyNonNull", "V")
    }

    /** The container holds the null or not, whatever its elements are. */
    @Test
    fun testOnAContainerOfADefinitelyNonNullTypeParameterDependsOnTheContainer() {
        assertRefused(TypeParametersFixture::class.java, "list", "kotlin.collections.List<T & Any>")
        assertThat(invocationNames(TypeParametersFixture::class.java, "nullableList")).containsExactly("[a]", "null")
    }

    @Test
    fun testAFilterThatDropsTheNullOfADefinitelyNonNullTypeParameterStillRuns() {
        assertThat(invocationNames(TypeParametersFixture::class.java, "definitelyNonNullFilteredOut")).containsExactly("a")
    }

    @Test
    fun testANullAFilterKeepsForADefinitelyNonNullTypeParameterFailsItsOwnInvocationWithTheReason() {
        val events = executeFixture(TypeParametersFixture::class.java, "definitelyNonNullFilteredIn").testEvents()
        assertThat(events.succeeded().list().map { it.testDescriptor.displayName }).containsExactly("a")
        val failure = events.failed().list().single().getPayload(TestExecutionResult::class.java).get().throwable.get()
        assertThat(failure)
            .isInstanceOf(ParameterResolutionException::class)
            .hasMessage("@WithNull cannot be applied to [value]: T & Any cannot hold null")
    }

    /** Kotlin doesn't check any of these for null, so the null reaches the test, which passes. */
    @Test
    fun testADefinitelyNonNullTypeParameterKotlinDoesNotCheckStillGeneratesItsNull() {
        assertThat(invocationNames(UncheckedFixture::class.java, "boundedByAValueClass"))
            .containsExactly("Nickname(value=a)", "null")
        assertThat(invocationNames(UncheckedFixture::class.java, "boundedByAValueClassIndirectly"))
            .containsExactly("Nickname(value=a)", "null")
        assertThat(invocationNames(UncheckedFixture::class.java, "boundedByAValueClassAndItsInterface"))
            .containsExactly("Label(text=a)", "null")
        assertThat(invocationNames(UncheckedFixture::class.java, "insideAValueClass"))
            .containsExactly("DefinitelyNonNullBox(value=a)", "null")
        assertThat(invocationNames(UncheckedFixture::class.java, "suspending")).containsExactly("a", "null")
    }

    /** `N : Box<String>` isn't nullable, but it compiles to what the box holds, which can be. */
    @Test
    fun testOnATypeParameterWithANonNullValueClassBoundStillGeneratesItsNull() {
        assertThat(invocationNames(UncheckedFixture::class.java, "boundedByANonNullValueClass"))
            .containsExactly("Box(value=a)", "null")
    }

    /** Kotlin doesn't check a suspending function's parameters, so the null reaches the test, which passes. */
    @Test
    fun testOnANonNullTypeInASuspendingTestStillGeneratesItsNull() {
        Received.values.clear()
        assertThat(invocationNames(SuspendingFixture::class.java, "onString")).containsExactly("a", "null")
        assertThat(Received.values).containsExactly("a", null)
        assertThat(invocationNames(SuspendingFixture::class.java, "onEnum")).containsExactly("ONE", "null")
        assertThat(invocationNames(SuspendingFixture::class.java, "onValueClass")).containsExactly("AnyBox(value=a)", "null")
        assertThat(invocationNames(SuspendingFixture::class.java, "onBoundedT")).containsExactly("a", "null")
        assertThat(invocationNames(SuspendingFixture::class.java, "onInheritedString")).containsExactly("a", "null")
        assertThat(invocationNames(SuspendingFixture::class.java, "onInheritedT")).containsExactly("a", "null")
    }

    @Test
    fun testANullAFilterKeepsReachesASuspendingTest() {
        assertThat(invocationNames(SuspendingFixture::class.java, "filteredIn")).containsExactly("a", "null")
    }

    /** The compiled method takes an `int` or a `long`, so there is no null to pass it. */
    @Test
    fun testOnATypeThatCompilesToAPrimitiveInASuspendingTestIsRefused() {
        assertRefused(SuspendingFixture::class.java, "onInt", "int")
        assertRefused(SuspendingFixture::class.java, "onValueClassOverAPrimitive", "long")
    }

    private fun assertRefused(fixture: Class<*>, methodName: String, type: String) {
        assertThat(executionFailure(fixture, methodName))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("@WithNull cannot be applied to [value]: $type cannot hold null")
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

    abstract class DefinitelyNonNullContract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T & Any) {
        }
    }

    abstract class DefinitelyNonNullWithNullableBoundContract<T : CharSequence?> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T & Any) {
        }
    }

    class DefinitelyNonNullFixture : DefinitelyNonNullContract<String>()

    class DefinitelyNonNullBoundToNullableFixture : DefinitelyNonNullContract<String?>()

    class DefinitelyNonNullWithNullableBoundFixture : DefinitelyNonNullWithNullableBoundContract<String>()

    interface InterfaceContract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onDefinitelyNonNull(@WithNull @StringSource(["a"]) value: T & Any) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun onNullable(@WithNull @StringSource(["a"]) value: T?) {
        }
    }

    /** Runs the interface's own methods: the annotation leaves out the bridges Kotlin would add here. */
    @JvmDefaultWithoutCompatibility
    class InterfaceFixture : InterfaceContract<String>

    abstract class InterfaceImplementation<U> : InterfaceContract<U>

    class InterfaceThroughAnAbstractClassFixture : InterfaceImplementation<String>()

    abstract class BoundToDefinitelyNonNull<U> : InterfaceContract<U & Any>

    class BoundToDefinitelyNonNullFixture : BoundToDefinitelyNonNull<String?>()

    abstract class BoundToATypeParameterBoundedByDefinitelyNonNull<U, V : U & Any> : InterfaceContract<V>

    class BoundToATypeParameterBoundedByDefinitelyNonNullFixture :
        BoundToATypeParameterBoundedByDefinitelyNonNull<String?, String>()

    interface DefinitelyNonNullInterface<X> : InterfaceContract<X & Any>

    abstract class BoundToDefinitelyNonNullByAnInterface<Z> : DefinitelyNonNullInterface<Z>

    class BoundToDefinitelyNonNullByAnInterfaceFixture : BoundToDefinitelyNonNullByAnInterface<String?>()

    abstract class BoundToANonNullTypeParameter<V : Any> : InterfaceContract<V>

    class BoundToANonNullTypeParameterFixture : BoundToANonNullTypeParameter<String>()

    interface ValuesContract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @ValuesFrom("strings") value: T) {
        }
    }

    class BoundToAnyFixture : ValuesContract<Any> {
        companion object {
            @JvmStatic
            fun strings(): List<String> = listOf("a")
        }
    }

    abstract class OverriddenInTheClass<U> : InterfaceContract<U & Any> {
        @GeneratedParametersTest(name = "{arguments}")
        override fun onT(@WithNull @StringSource(["a"]) value: U & Any) {
        }
    }

    class OverriddenInTheClassFixture : OverriddenInTheClass<String>()

    interface DefinitelyNonNullOverride<X> : InterfaceContract<X & Any> {
        @GeneratedParametersTest(name = "{arguments}")
        override fun onT(@WithNull @StringSource(["a"]) value: X & Any) {
        }
    }

    abstract class OverriddenInAnInterface<U> : DefinitelyNonNullOverride<U>

    class OverriddenInAnInterfaceFixture : OverriddenInAnInterface<String>()

    abstract class OverriddenBesideTheOriginal<U> : InterfaceContract<U & Any>, DefinitelyNonNullOverride<U>

    class OverriddenBesideTheOriginalFixture : OverriddenBesideTheOriginal<String>()

    interface NullableOverride<X> : InterfaceContract<X> {
        @GeneratedParametersTest(name = "{arguments}")
        override fun onT(@WithNull @StringSource(["a"]) value: X) {
        }
    }

    abstract class OverriddenBesideASuperclass<U> : BoundToDefinitelyNonNull<U>(), NullableOverride<U & Any>

    class OverriddenBesideASuperclassFixture : OverriddenBesideASuperclass<String>()

    interface NonNullDeclaration<T : Any> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T)
    }

    interface NullableBody<T> {
        fun onT(value: T) {
        }
    }

    abstract class NullableBodyImplementation<U> : NonNullDeclaration<U & Any>, NullableBody<U & Any>

    class NullableBodyFixture : NullableBodyImplementation<String>()

    interface NullableDeclaration<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun onT(@WithNull @StringSource(["a"]) value: T)
    }

    interface DefinitelyNonNullBody<T> {
        fun onT(value: T & Any) {
        }
    }

    abstract class DefinitelyNonNullBodyImplementation<U> : NullableDeclaration<U & Any>, DefinitelyNonNullBody<U>

    class DefinitelyNonNullBodyFixture : DefinitelyNonNullBodyImplementation<String>()

    interface SignaturesContract<T, S> {
        fun overloaded(value: T & Any, count: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun overloaded(@WithNull @StringSource(["a"]) value: T) {
        }

        fun overloaded(value: List<T>) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun Int.afterAReceiver(@WithNull @StringSource(["a"]) value: T, @WithNull @StringSource(["b"]) other: S & Any) {
        }
    }

    abstract class SignaturesImplementation<U, S> : SignaturesContract<U & Any, S>

    class SignaturesFixture : SignaturesImplementation<String, String>()

    abstract class TypeParametersContract<T, U : CharSequence?, V : T & Any> {
        @GeneratedParametersTest(name = "{arguments}")
        fun definitelyNonNullLast(@WithNull @StringSource(["a"]) value: T, @WithNull @StringSource(["b"]) other: U & Any) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun definitelyNonNullWithoutANull(@WithNull @StringSource(["a"]) value: T, @StringSource(["b"]) other: U & Any) {
        }

        @GeneratedParametersTest
        fun boundedByDefinitelyNonNull(@WithNull @StringSource(["a"]) value: V) {
        }

        @GeneratedParametersTest
        fun <M> onMethodLevel(@WithNull @ValuesFrom("strings") value: M & Any) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun list(@WithNull @ValuesFrom("lists") value: List<T & Any>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableList(@WithNull @ValuesFrom("lists") value: List<T & Any>?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun definitelyNonNullFilteredOut(@WithNull @StringSource(["a"]) value: T & Any) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun definitelyNonNullFilteredIn(@WithNull @StringSource(["a"]) value: T & Any) {
        }
    }

    class TypeParametersFixture : TypeParametersContract<String, String, String>() {
        companion object {
            @JvmStatic
            fun strings(): List<String> = listOf("a")

            @JvmStatic
            fun lists(): List<List<String>> = listOf(listOf("a"))

            @JvmStatic
            fun definitelyNonNullFilteredOut_filter(value: String?): Boolean = value != null

            @JvmStatic
            fun definitelyNonNullFilteredIn_filter(value: String?): Boolean = true
        }
    }

    abstract class UncheckedContract<T, N : Nickname?, M : N> {
        @GeneratedParametersTest(name = "{arguments}")
        fun boundedByAValueClass(@WithNull @ValuesFrom("nicknames") value: N & Any) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun boundedByAValueClassIndirectly(@WithNull @ValuesFrom("nicknames") value: M & Any) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <L> boundedByAValueClassAndItsInterface(
            @WithNull @ValuesFrom("labels") value: L & Any
        ) where L : CharSequence?, L : Label? {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <B : Box<String>> boundedByANonNullValueClass(@WithNull @ValuesFrom("stringBoxes") value: B) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun insideAValueClass(@WithNull @ValuesFrom("boxes") value: DefinitelyNonNullBox<T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun suspending(@WithNull @StringSource(["a"]) value: T & Any) {
        }
    }

    class UncheckedFixture : UncheckedContract<String, Nickname?, Nickname?>() {
        companion object {
            @JvmStatic
            fun nicknames(): List<Nickname> = listOf(Nickname("a"))

            @JvmStatic
            fun labels(): List<Label> = listOf(Label("a"))

            @JvmStatic
            fun stringBoxes(): List<Box<String>> = listOf(Box("a"))

            @JvmStatic
            fun boxes(): List<DefinitelyNonNullBox<String>> = listOf(DefinitelyNonNullBox("a"))
        }
    }

    interface SuspendingInterface<S : Any> {
        @GeneratedParametersTest(name = "{arguments}")
        suspend fun onInheritedString(@WithNull @StringSource(["a"]) value: String) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun onInheritedT(@WithNull @StringSource(["a"]) value: S) {
        }
    }

    abstract class SuspendingContract<T : Any> : SuspendingInterface<T> {
        @GeneratedParametersTest(name = "{arguments}")
        suspend fun onBoundedT(@WithNull @StringSource(["a"]) value: T) {
        }
    }

    enum class Choice { ONE }

    class SuspendingFixture : SuspendingContract<String>() {
        @GeneratedParametersTest(name = "{arguments}")
        suspend fun onString(@WithNull @StringSource(["a"]) value: String) {
            Received.values += value
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun onEnum(@WithNull value: Choice) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun onValueClass(@WithNull @ValuesFrom("anyBoxes") value: AnyBox) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        suspend fun filteredIn(@WithNull @StringSource(["a"]) value: String) {
        }

        @GeneratedParametersTest
        suspend fun onInt(@WithNull @IntSource([1]) value: Int) {
        }

        @GeneratedParametersTest
        suspend fun onValueClassOverAPrimitive(@WithNull @LongSource([1]) value: Money) {
        }

        companion object {
            @JvmStatic
            fun filteredIn_filter(value: String?): Boolean = true

            @JvmStatic
            fun anyBoxes(): List<AnyBox> = listOf(AnyBox("a"))
        }
    }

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

@JvmInline
value class DefinitelyNonNullBox<T>(val value: T & Any)
