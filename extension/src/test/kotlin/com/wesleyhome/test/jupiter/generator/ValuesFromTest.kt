package com.wesleyhome.test.jupiter.generator

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import com.wesleyhome.test.jupiter.InvalidValuesFromException
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.GenerationStrategy
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.generator.otherpackage.HOLDERS
import com.wesleyhome.test.jupiter.generator.otherpackage.ValuesHoldersFixture
import com.wesleyhome.test.jupiter.java.values.JavaValuesFromFixture
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.provider.ValuesFromDataProvider
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationCounts
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.platform.commons.PreconditionViolationException
import java.io.Serializable
import kotlin.reflect.full.companionObjectInstance

class ValuesFromTest {

    @Test
    fun testDataClassValuesCombineWithOtherParameters() {
        assertThat(invocationNames(Fixture::class.java, "withOthers")).isEqualTo(
            listOf("Point(x=0, y=0), 1", "Point(x=0, y=0), 2", "Point(x=1, y=2), 1", "Point(x=1, y=2), 2")
        )
    }

    @Test
    fun testTwoParametersFromOneFunctionFormTheirProduct() {
        assertThat(invocationNames(Fixture::class.java, "pairOfPoints")).isEqualTo(
            listOf(
                "Point(x=0, y=0), Point(x=0, y=0)", "Point(x=0, y=0), Point(x=1, y=2)",
                "Point(x=1, y=2), Point(x=0, y=0)", "Point(x=1, y=2), Point(x=1, y=2)"
            )
        )
    }

    @Test
    fun testNestedDataClasses() {
        assertThat(invocationNames(Fixture::class.java, "nested"))
            .isEqualTo(listOf("Segment(from=Point(x=0, y=0), to=Point(x=1, y=2))"))
    }

    @Test
    fun testValueClassValuesAreUnwrappedForTheCompiledMethod() {
        assertThat(invocationNames(Fixture::class.java, "valueClass")).isEqualTo(listOf("Money(cents=5)", "Money(cents=7)"))
    }

    @Test
    fun testSequenceArrayAndPrimitiveArrayAreAccepted() {
        assertThat(invocationNames(Fixture::class.java, "sequence")).isEqualTo(listOf("Point(x=3, y=4)"))
        assertThat(invocationNames(Fixture::class.java, "array")).isEqualTo(listOf("Point(x=5, y=6)"))
        assertThat(invocationNames(Fixture::class.java, "primitiveArray")).isEqualTo(listOf("8", "9"))
    }

    @Test
    fun testFunctionWithoutJvmStaticOnTheCompanion() {
        assertThat(invocationNames(Fixture::class.java, "notJvmStatic")).isEqualTo(listOf("Point(x=7, y=7)"))
    }

    @Test
    fun testFullyQualifiedFunctionOnAnObject() {
        assertThat(invocationNames(Fixture::class.java, "onAnObject")).isEqualTo(listOf("Point(x=10, y=10)"))
    }

    @Test
    fun testFullyQualifiedTopLevelFunction() {
        assertThat(invocationNames(Fixture::class.java, "topLevel")).isEqualTo(listOf("Point(x=20, y=20)"))
    }

    @Test
    fun testFunctionInANestedObject() {
        assertThat(invocationNames(ValuesHoldersFixture::class.java, "nested")).isEqualTo(listOf("2, 2, 3, 3"))
        assertThat(executionFailure(ValuesHoldersFixture::class.java, "missingNested"))
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage(
                "@ValuesFrom(\"$HOLDERS.ValuesHolder.Missing #ints\") on [value]: no class named [$HOLDERS.ValuesHolder.Missing]"
            )
    }

    @Test
    fun testSpacesAroundTheClassAndTheFunctionAreIgnored() {
        assertThat(invocationNames(ValuesHoldersFixture::class.java, "spaces")).isEqualTo(listOf("2, 1"))
    }

    @Test
    fun testFunctionOnAPrivateObject() {
        assertThat(invocationNames(ValuesHoldersFixture::class.java, "privateObjects")).isEqualTo(listOf("7, 5"))
    }

    @Test
    fun testFunctionOnACompanionObjectNamedAsAClass() {
        assertThat(invocationNames(ValuesHoldersFixture::class.java, "companions")).isEqualTo(listOf("6, 4"))
    }

    @Test
    fun testAReferenceThatUsedASupertypesCompanionStillDoes() {
        assertThat(invocationNames(ValuesHoldersFixture::class.java, "sameNameOnASupertypesCompanion"))
            .isEqualTo(listOf("10, 10"))
    }

    @Test
    fun testOnlyAJavaSingletonIsSearchedAsAnObject() {
        assertThat(invocationNames(ValuesHoldersFixture::class.java, "javaSingleton")).isEqualTo(listOf("9"))
        assertThat(executionFailure(ValuesHoldersFixture::class.java, "singleton"))
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage(
                "@ValuesFrom(\"$HOLDERS.Singleton#ints\") on [value]: [ints] must be static or declared in an object " +
                    "or companion object, because values are generated before the test instance exists"
            )
    }

    @Test
    fun testFunctionInheritedFromABaseClass() {
        assertThat(invocationNames(SubclassFixture::class.java, "inherited")).isEqualTo(listOf("Point(x=30, y=30)"))
    }

    @Test
    fun testFunctionInANamedCompanion() {
        assertThat(invocationNames(NamedCompanionFixture::class.java, "named")).isEqualTo(listOf("1", "2"))
    }

    /** An `internal` function's JVM name is mangled to `<name>$<module>`. */
    @Test
    fun testInternalFunction() {
        assertThat(invocationNames(InternalFixture::class.java, "fromInternal")).isEqualTo(listOf("3", "4"))
        assertThat(invocationNames(InternalFixture::class.java, "fromInternalJvmStatic")).isEqualTo(listOf("5", "6"))
        assertThat(invocationNames(InternalFixture::class.java, "byCompiledName")).isEqualTo(listOf("3", "4"))
    }

    /** The `internal` overload was never a candidate before, so the public one is still chosen. */
    @Test
    fun testAPublicOverloadIsChosenOverAnInternalOne() {
        assertThat(invocationNames(InternalFixture::class.java, "overloaded")).isEqualTo(listOf("1", "2"))
    }

    @Test
    fun testTheOverloadTakingNoArgumentsIsChosen() {
        for (fixture in OVERLOAD_ORDERS) {
            assertThat(invocationNames(fixture, "overloaded")).isEqualTo(listOf("1", "2"))
            assertThat(invocationNames(fixture, "jvmStaticTakesArguments")).isEqualTo(listOf("3", "4"))
        }
    }

    @Test
    fun testOverloadsThatAllTakeArgumentsReportTheFewest() {
        for (fixture in OVERLOAD_ORDERS) {
            assertThat(executionFailure(fixture, "noneWithoutArguments"))
                .isInstanceOf(InvalidValuesFromException::class)
                .hasMessage("@ValuesFrom(\"counted\") on [value]: [counted] must take no arguments, but takes 1")
        }
    }

    /** An override with a narrower return type gets a bridge of the same name returning the wider one. */
    @Test
    fun testTheOverrideIsUsedRatherThanItsBridge() {
        for (fixture in BRIDGED) {
            assertThat(invocationNames(fixture, "fromOverride")).isEqualTo(listOf("1", "2"))
        }
    }

    /** Which comes first in reflection changes between runs, so this gives the bridge first. */
    @Test
    fun testABridgeNeverDisplacesTheMethodItBridgesTo() {
        for (fixture in BRIDGED) {
            val companion = fixture.kotlin.companionObjectInstance!!
            val bridgeFirst = companion.javaClass.declaredMethods.filter { it.name == "pts" }.sortedBy { !it.isBridge }
            assertThat(bridgeFirst.map { it.isBridge }).containsExactly(true, false)
            val ranked = rankOverloads("pts", listOf(emptyList(), emptyList(), bridgeFirst.map { StaticFunction(it, companion) }))
            assertThat(ranked.flatten().map { it.method }).containsExactly(bridgeFirst.last())
        }
    }

    @Test
    fun testANestedClassUsesFunctionsFromItsEnclosingClasses() {
        assertThat(invocationNames(OuterFixture.Inner::class.java, "fromOuter")).isEqualTo(listOf("7", "8"))
        assertThat(invocationNames(JavaValuesFromFixture.Inner::class.java, "fromOuter"))
            .isEqualTo(listOf("Point(x=40, y=40)"))
    }

    /** An enclosing class's instance function says why it can't be used, rather than that it's missing. */
    @Test
    fun testAnInstanceFunctionOnAnEnclosingClassIsReported() {
        assertThat(executionFailure(OuterFixture.Inner::class.java, "fromOuterInstance"))
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage(
                "@ValuesFrom(\"outerInstanceInts\") on [value]: [outerInstanceInts] must be static or declared in " +
                    "an object or companion object, because values are generated before the test instance exists"
            )
    }

    @Test
    fun testFunctionOnAnInterface() {
        assertThat(invocationNames(ImplementingFixture::class.java, "fromInterface")).isEqualTo(listOf("9"))
        assertThat(invocationNames(JavaValuesFromFixture.Implementing::class.java, "fromInterface"))
            .isEqualTo(listOf("Point(x=50, y=50)"))
    }

    @Test
    fun testFilterAppliesToValuesFromAFunction() {
        assertThat(invocationNames(Fixture::class.java, "filtered"))
            .isEqualTo(listOf("Point(x=0, y=0), Point(x=1, y=2)", "Point(x=1, y=2), Point(x=0, y=0)"))
    }

    @Test
    fun testPairwiseSelectsFromValuesFromAFunction() {
        assertThat(invocationCounts(Fixture::class.java, "pairwise")).isEqualTo(4L to 4L)
    }

    @Test
    fun testWithNullAddsANullCase() {
        assertThat(invocationNames(Fixture::class.java, "withNull"))
            .isEqualTo(listOf("Point(x=0, y=0)", "Point(x=1, y=2)", "null"))
    }

    @Test
    fun testNullableElementsIntoANullableParameter() {
        assertThat(invocationNames(Fixture::class.java, "nullableElements"))
            .isEqualTo(listOf("Point(x=0, y=0)", "null", "null"))
    }

    @Test
    fun testAFunctionReturningNoValuesIsReported() {
        for (method in listOf("noValues", "noValuesFiltered", "noValuesPairwise")) {
            assertFails(method, "@ValuesFrom(\"none\") on [a]: [none] returned no values. Return at least one.")
        }
        assertFails("noValuesSecond", "@ValuesFrom(\"none\") on [b]: [none] returned no values. Return at least one.")
    }

    @Test
    fun testAFunctionReturningNoValuesIsReportedWhenTheOtherSourceHasNoneEither() {
        assertFails("noValuesAtAll", "@ValuesFrom(\"none\") on [n]: [none] returned no values. Return at least one.")
    }

    /** There's no function to name, so JUnit's own error stands. */
    @Test
    fun testNoValuesWithoutAFunctionAreReportedAsBefore() {
        assertThat(executionFailure(Fixture::class.java, "noValuesWithoutAFunction"))
            .isInstanceOf(PreconditionViolationException::class)
    }

    @Test
    fun testAFunctionMayReturnNoValuesWhenTheParameterHasOthers() {
        assertThat(invocationNames(Fixture::class.java, "noValuesOrNull")).isEqualTo(listOf("null, true", "null, false"))
        assertThat(invocationNames(Fixture::class.java, "noValuesOrNullFiltered")).isEqualTo(listOf("null, true"))
        assertThat(invocationNames(Fixture::class.java, "noValuesOrNullPairwise"))
            .isEqualTo(listOf("null, true", "null, false"))
        assertThat(invocationNames(Fixture::class.java, "noValuesNullable")).isEqualTo(listOf("null"))
        assertThat(invocationNames(Fixture::class.java, "noValuesThenOthers")).isEqualTo(listOf("1", "2"))
        assertThat(invocationNames(Fixture::class.java, "othersThenNoValues")).isEqualTo(listOf("1", "2"))
    }

    @Test
    fun testMissingFunction() {
        assertFails("missing", "@ValuesFrom(\"nope\") on [point]: no function named [nope] on Fixture or its companion object")
    }

    @Test
    fun testInstanceFunction() {
        assertFails(
            "instance",
            "@ValuesFrom(\"instancePoints\") on [point]: [instancePoints] must be static or declared in an object " +
                "or companion object, because values are generated before the test instance exists"
        )
    }

    @Test
    fun testFunctionTakingArguments() {
        assertFails("takesArguments", "@ValuesFrom(\"pointsFor\") on [point]: [pointsFor] must take no arguments, but takes 1")
    }

    @Test
    fun testFunctionReturningASingleValue() {
        assertFails(
            "singleValue",
            "@ValuesFrom(\"onePoint\") on [point]: [onePoint] must return an Iterable, Sequence or array, but returns Point"
        )
    }

    @Test
    fun testFunctionReturningTheWrongElementType() {
        assertFails("wrongElements", "@ValuesFrom(\"names\") on [point]: [names] returns String values, but [point] is Point")
    }

    @Test
    fun testNullableElementsIntoANonNullParameter() {
        assertFails(
            "nullsIntoNonNull",
            "@ValuesFrom(\"pointsAndNull\") on [point]: [pointsAndNull] may return null, but [point] is not nullable. " +
                "Declare it nullable or annotate it @WithNull"
        )
    }

    /** A generic function declares nothing checkable, so each value is checked as it arrives. */
    @Test
    fun testGenericFunctionReturningTheWrongType() {
        assertFails(
            "genericWrongType",
            "@ValuesFrom(\"anything\") on [point]: [anything] returned String at position 0, but [point] is Point"
        )
    }

    @Test
    fun testAValueOfAnAnonymousClassIsNamedByItsSupertype() {
        for ((method, name) in listOf(
            "anonymousImplementation" to "anonymous Runnable",
            "anonymousSubclass" to "anonymous Thread",
            "anonymousObject" to "anonymous Any",
            "anonymousArray" to "Array<anonymous Runnable>"
        )) {
            assertFails(method, "@ValuesFrom(\"$method\") on [point]: [$method] returned $name at position 0, but [point] is Point")
        }
    }

    /** A private function without a declared type returns the anonymous class itself. */
    @Test
    fun testAFunctionReturningAnAnonymousClassNamesItsSupertype() {
        assertFails(
            "anonymousElements",
            "@ValuesFrom(\"anonymousElements\") on [point]: [anonymousElements] returns anonymous Runnable values, " +
                "but [point] is Point"
        )
        assertFails(
            "anonymousArrays",
            "@ValuesFrom(\"anonymousArrays\") on [point]: [anonymousArrays] returns Array<anonymous Runnable> values, " +
                "but [point] is Point"
        )
        assertFails(
            "anonymousReturned",
            "@ValuesFrom(\"anonymousReturned\") on [point]: [anonymousReturned] must return an Iterable, Sequence or " +
                "array, but returns anonymous Runnable"
        )
    }

    @Test
    fun testGenericFunctionReturningNull() {
        assertFails(
            "genericNull",
            "@ValuesFrom(\"nothingButNull\") on [point]: [nothingButNull] returned null at position 0, but [point] is not nullable"
        )
    }

    @Test
    fun testFunctionReturningNull() {
        assertFails(
            "returnsNull",
            "@ValuesFrom(\"noList\") on [point]: [noList] must return an Iterable, Sequence or array, but returns null"
        )
    }

    @Test
    fun testFunctionThatThrows() {
        val failure = executionFailure(Fixture::class.java, "throws")
        assertThat(failure).isInstanceOf(InvalidValuesFromException::class)
            .hasMessage("@ValuesFrom(\"broken\") on [point]: [broken] threw IllegalStateException: no fixtures today")
        assertThat(failure.cause!!).isInstanceOf(IllegalStateException::class)
    }

    @Test
    fun testMalformedReference() {
        assertFails(
            "malformed",
            "@ValuesFrom(\"a#b#c\") on [point]: expected a function name, or a class and a function as " +
                "\"com.example.Fixtures#values\""
        )
    }

    @Test
    fun testMissingClass() {
        assertFails("missingClass", "@ValuesFrom(\"com.example.Missing#points\") on [point]: no class named [com.example.Missing]")
    }

    @Test
    fun testMoreValuesThanTheCeilingAllows() {
        assertThat(executionFailure(Fixture::class.java, "tooMany", MAX_PERMUTATIONS_PROPERTY to "3"))
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage(
                "@ValuesFrom(\"fivePoints\") on [point]: [fivePoints] returned more than 3 values, the most one " +
                    "test may generate. Return fewer, or raise $MAX_PERMUTATIONS_PROPERTY."
            )
    }

    @Test
    fun testANegativeCeilingIsReportedBeforeTheValuesAreRead() {
        assertThat(executionFailure(Fixture::class.java, "tooMany", MAX_PERMUTATIONS_PROPERTY to "-5"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage("$MAX_PERMUTATIONS_PROPERTY must be at least 1, but was [-5]")
    }

    /** Reading stops at the ceiling, so an endless sequence fails instead of hanging the test run. */
    @Test
    fun testEndlessSequenceStopsAtTheCeiling() {
        assertThat(executionFailure(Fixture::class.java, "endless", MAX_PERMUTATIONS_PROPERTY to "3"))
            .isInstanceOf(InvalidValuesFromException::class)
    }

    /** A star projection declares no element type, so each value is checked as it arrives. */
    @Test
    fun testStarProjectedListIsCheckedValueByValue() {
        assertThat(invocationNames(Fixture::class.java, "starProjected")).isEqualTo(listOf("Point(x=0, y=0)"))
    }

    @Test
    fun testFullyQualifiedObjectWithoutTheFunction() {
        assertFails(
            "objectWithoutFunction",
            "@ValuesFrom(\"com.wesleyhome.test.jupiter.generator.SharedPoints#nope\") on [point]: no function named " +
                "[nope] on SharedPoints or its companion object"
        )
    }

    /** A top-level function's class is a file facade, which has no companion object to look in. */
    @Test
    fun testFullyQualifiedFileWithoutTheFunction() {
        assertFails(
            "fileWithoutFunction",
            "@ValuesFrom(\"com.wesleyhome.test.jupiter.generator.ValuesFromTestKt#nope\") on [point]: no function " +
                "named [nope] on ValuesFromTestKt or its companion object"
        )
    }

    @Test
    fun testJavaStaticMethod() {
        assertThat(invocationNames(JavaValuesFromFixture::class.java, "fromStatic")).isEqualTo(listOf("Point(x=40, y=40)"))
    }

    /** Kotlin reads a raw `List` as a list of `Any`, which is no more a list of points than `List<Object>` is. */
    @Test
    fun testJavaRawListIsRejected() {
        assertThat(executionFailure(JavaValuesFromFixture::class.java, "fromRawList"))
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage("@ValuesFrom(\"rawList\") on [point]: [rawList] returns Any values, but [point] is Point")
    }

    @Test
    fun testAFunctionEveryClassInheritsIsNotTheTestClassOwn() {
        assertFails(
            "inheritedFromAny",
            "@ValuesFrom(\"hashCode\") on [point]: no function named [hashCode] on Fixture or its companion object"
        )
    }

    @Test
    fun testAPrimitiveArrayOfAnotherTypeIsRefusedByItsDeclaredType() {
        assertFails(
            "underlyingType",
            "@ValuesFrom(\"longs\") on [amount]: [longs] returns Long values, but [amount] is Money"
        )
    }

    @Test
    fun testAsManyValuesAsTheCeilingAllows() {
        assertThat(invocationCounts(Fixture::class.java, "tooMany", MAX_PERMUTATIONS_PROPERTY to "5")).isEqualTo(5L to 5L)
    }

    @Test
    fun testOnlyAnAnnotatedParameterTakesItsValuesFromAFunction() {
        val provider = ValuesFromDataProvider()
        assertThat(provider.providesDataFor(TestParameter("n", Int::class, annotations = listOf(ValuesFrom("ints"))))).isTrue()
        assertThat(provider.providesDataFor(TestParameter("n", Int::class, annotations = listOf(IntSource(intArrayOf(1)))))).isFalse()
    }

    @Test
    fun testProviderCannotBeCalledWithoutTheTestClass() {
        val parameter = TestParameter("point", Point::class, annotations = listOf(ValuesFrom("points")))
        assertFailure { ValuesFromDataProvider().createParameterOptionsData(parameter) }
            .isInstanceOf(UnsupportedOperationException::class)
    }

    private fun assertFails(method: String, message: String) {
        assertThat(executionFailure(Fixture::class.java, method))
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage(message)
    }

    class Fixture {

        @GeneratedParametersTest(name = "{arguments}")
        fun withOthers(@ValuesFrom("points") point: Point, @IntSource([1, 2]) n: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun pairOfPoints(@ValuesFrom("points") a: Point, @ValuesFrom("points") b: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nested(@ValuesFrom("segments") segment: Segment) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun valueClass(@ValuesFrom("amounts") amount: Money) {
            check(amount.cents in setOf(5L, 7L))
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun sequence(@ValuesFrom("pointSequence") point: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun array(@ValuesFrom("pointArray") point: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun primitiveArray(@ValuesFrom("longs") value: Long) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun notJvmStatic(@ValuesFrom("companionOnly") point: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun onAnObject(@ValuesFrom("com.wesleyhome.test.jupiter.generator.SharedPoints#points") point: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun topLevel(@ValuesFrom("com.wesleyhome.test.jupiter.generator.ValuesFromTestKt#topLevelPoints") point: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun filtered(@ValuesFrom("points") a: Point, @ValuesFrom("points") b: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}", strategy = GenerationStrategy.PAIRWISE)
        fun pairwise(
            @ValuesFrom("points") a: Point,
            @ValuesFrom("points") b: Point,
            @ValuesFrom("points") c: Point
        ) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun withNull(@ValuesFrom("points") @WithNull point: Point?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableElements(@ValuesFrom("pointsAndNull") point: Point?) {
        }

        @GeneratedParametersTest
        fun noValues(@ValuesFrom("none") a: Int, b: Boolean) {
        }

        @GeneratedParametersTest(filters = ["keepAll"])
        fun noValuesFiltered(@ValuesFrom("none") a: Int, b: Boolean) {
        }

        @GeneratedParametersTest(strategy = GenerationStrategy.PAIRWISE)
        fun noValuesPairwise(@ValuesFrom("none") a: Int, b: Boolean) {
        }

        @GeneratedParametersTest
        fun noValuesSecond(@ValuesFrom("points") a: Point, @ValuesFrom("none") b: Int) {
        }

        @GeneratedParametersTest
        fun noValuesAtAll(@IntSource([]) @ValuesFrom("none") n: Int) {
        }

        @GeneratedParametersTest
        fun noValuesWithoutAFunction(@IntSource([]) n: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun noValuesOrNull(@ValuesFrom("none") @WithNull a: Int?, b: Boolean) {
        }

        @GeneratedParametersTest(name = "{arguments}", filters = ["onlyTrue"])
        fun noValuesOrNullFiltered(@ValuesFrom("none") @WithNull a: Int?, b: Boolean) {
        }

        @GeneratedParametersTest(name = "{arguments}", strategy = GenerationStrategy.PAIRWISE)
        fun noValuesOrNullPairwise(@ValuesFrom("none") @WithNull a: Int?, b: Boolean) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun noValuesNullable(@ValuesFrom("none") a: Int?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun noValuesThenOthers(@ValuesFrom("none") @IntSource([1, 2]) n: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun othersThenNoValues(@IntSource([1, 2]) @ValuesFrom("none") n: Int) {
        }

        @GeneratedParametersTest
        fun missing(@ValuesFrom("nope") point: Point) {
        }

        @GeneratedParametersTest
        fun instance(@ValuesFrom("instancePoints") point: Point) {
        }

        @GeneratedParametersTest
        fun takesArguments(@ValuesFrom("pointsFor") point: Point) {
        }

        @GeneratedParametersTest
        fun singleValue(@ValuesFrom("onePoint") point: Point) {
        }

        @GeneratedParametersTest
        fun wrongElements(@ValuesFrom("names") point: Point) {
        }

        @GeneratedParametersTest
        fun nullsIntoNonNull(@ValuesFrom("pointsAndNull") point: Point) {
        }

        @GeneratedParametersTest
        fun genericWrongType(@ValuesFrom("anything") point: Point) {
        }

        @GeneratedParametersTest
        fun genericNull(@ValuesFrom("nothingButNull") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousImplementation(@ValuesFrom("anonymousImplementation") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousSubclass(@ValuesFrom("anonymousSubclass") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousObject(@ValuesFrom("anonymousObject") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousArray(@ValuesFrom("anonymousArray") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousElements(@ValuesFrom("anonymousElements") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousArrays(@ValuesFrom("anonymousArrays") point: Point) {
        }

        @GeneratedParametersTest
        fun anonymousReturned(@ValuesFrom("anonymousReturned") point: Point) {
        }

        @GeneratedParametersTest
        fun returnsNull(@ValuesFrom("noList") point: Point) {
        }

        @GeneratedParametersTest
        fun throws(@ValuesFrom("broken") point: Point) {
        }

        @GeneratedParametersTest
        fun malformed(@ValuesFrom("a#b#c") point: Point) {
        }

        @GeneratedParametersTest
        fun missingClass(@ValuesFrom("com.example.Missing#points") point: Point) {
        }

        @GeneratedParametersTest
        fun tooMany(@ValuesFrom("fivePoints") point: Point) {
        }

        @GeneratedParametersTest
        fun endless(@ValuesFrom("endlessPoints") point: Point) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun starProjected(@ValuesFrom("starPoints") point: Point) {
        }

        @GeneratedParametersTest
        fun objectWithoutFunction(@ValuesFrom("com.wesleyhome.test.jupiter.generator.SharedPoints#nope") point: Point) {
        }

        @GeneratedParametersTest
        fun fileWithoutFunction(@ValuesFrom("com.wesleyhome.test.jupiter.generator.ValuesFromTestKt#nope") point: Point) {
        }

        @GeneratedParametersTest
        fun inheritedFromAny(@ValuesFrom("hashCode") point: Point) {
        }

        @GeneratedParametersTest
        fun underlyingType(@ValuesFrom("longs") amount: Money) {
        }

        fun instancePoints(): List<Point> = listOf(Point(0, 0))

        companion object {
            private val ORIGIN = Point(0, 0)
            private val SECOND = Point(1, 2)

            @JvmStatic
            fun points(): List<Point> = listOf(ORIGIN, SECOND)

            @JvmStatic
            fun segments(): List<Segment> = listOf(Segment(ORIGIN, SECOND))

            @JvmStatic
            fun amounts(): List<Money> = listOf(Money(5), Money(7))

            @JvmStatic
            fun pointSequence(): Sequence<Point> = sequenceOf(Point(3, 4))

            @JvmStatic
            fun pointArray(): Array<Point> = arrayOf(Point(5, 6))

            @JvmStatic
            fun longs(): LongArray = longArrayOf(8, 9)

            fun companionOnly(): List<Point> = listOf(Point(7, 7))

            @JvmStatic
            fun filtered_filter(a: Point, b: Point): Boolean = a != b

            @JvmStatic
            fun none(): List<Int> = emptyList()

            @JvmStatic
            fun keepAll(b: Boolean): Boolean = true

            @JvmStatic
            fun onlyTrue(b: Boolean): Boolean = b

            @JvmStatic
            fun pointsAndNull(): List<Point?> = listOf(ORIGIN, null)

            @JvmStatic
            fun pointsFor(count: Int): List<Point> = List(count) { ORIGIN }

            @JvmStatic
            fun onePoint(): Point = ORIGIN

            @JvmStatic
            fun names(): List<String> = listOf("origin")

            @Suppress("UNCHECKED_CAST")
            @JvmStatic
            fun <T> anything(): List<T> = listOf("not a point" as T)

            @JvmStatic
            fun <T> nothingButNull(): List<T?> = listOf(null)

            private fun runnable() = object : Runnable {
                override fun run() = Unit
            }

            @Suppress("UNCHECKED_CAST")
            private fun <T> untyped(value: Any): List<T> = listOf(value as T)

            private fun <T> anonymousImplementation(): List<T> = untyped(runnable())

            private fun <T> anonymousSubclass(): List<T> = untyped(object : Serializable, Thread() {})

            private fun <T> anonymousObject(): List<T> = untyped(object {})

            private fun <T> anonymousArray(): List<T> = untyped(arrayOf(runnable()))

            private fun anonymousElements() = listOf(runnable())

            private fun anonymousArrays() = listOf(arrayOf(runnable()))

            private fun anonymousReturned() = runnable()

            @JvmStatic
            fun noList(): List<Point>? = null

            @JvmStatic
            fun broken(): List<Point> = error("no fixtures today")

            @JvmStatic
            fun starPoints(): List<*> = listOf(ORIGIN)

            @JvmStatic
            fun fivePoints(): List<Point> = List(5) { Point(it, it) }

            @JvmStatic
            fun endlessPoints(): Sequence<Point> = generateSequence(0) { it + 1 }.map { Point(it, it) }
        }
    }

    open class BaseFixture {
        companion object {
            @JvmStatic
            fun inheritedPoints(): List<Point> = listOf(Point(30, 30))
        }
    }

    class SubclassFixture : BaseFixture() {
        @GeneratedParametersTest(name = "{arguments}")
        fun inherited(@ValuesFrom("inheritedPoints") point: Point) {
        }
    }

    class NamedCompanionFixture {
        @GeneratedParametersTest(name = "{arguments}")
        fun named(@ValuesFrom("namedInts") value: Int) {
        }

        companion object Values {
            fun namedInts(): List<Int> = listOf(1, 2)
        }
    }

    class InternalFixture {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromInternal(@ValuesFrom("internalInts") value: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun fromInternalJvmStatic(@ValuesFrom("internalJvmStaticInts") value: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun byCompiledName(@ValuesFrom("internalInts\$$TEST_MODULE") value: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun overloaded(@ValuesFrom("vals") value: Int) {
        }

        companion object {
            internal fun internalInts(): List<Int> = listOf(3, 4)

            @JvmStatic
            internal fun internalJvmStaticInts(): List<Int> = listOf(5, 6)

            fun vals(): List<Int> = listOf(1, 2)

            @JvmStatic
            internal fun vals(count: Int): List<Int> = List(count) { it }
        }
    }

    class OuterFixture {
        @Nested
        inner class Inner {
            @GeneratedParametersTest(name = "{arguments}")
            fun fromOuter(@ValuesFrom("outerInts") value: Int) {
            }

            @GeneratedParametersTest
            fun fromOuterInstance(@ValuesFrom("outerInstanceInts") value: Int) {
            }
        }

        fun outerInstanceInts(): List<Int> = listOf(1)

        companion object {
            fun outerInts(): List<Int> = listOf(7, 8)
        }
    }

    interface DefaultTestContract {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromInterface(@ValuesFrom("interfaceInts") value: Int) {
        }

        companion object {
            fun interfaceInts(): List<Int> = listOf(9)
        }
    }

    class ImplementingFixture : DefaultTestContract

    /** Overloaded functions, run against [NoArgumentsFirstFixture] and [ArgumentsFirstFixture]. */
    abstract class OverloadedValuesTests {
        @GeneratedParametersTest(name = "{arguments}")
        fun overloaded(@ValuesFrom("ints") value: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun jvmStaticTakesArguments(@ValuesFrom("staticInts") value: Int) {
        }

        @GeneratedParametersTest
        fun noneWithoutArguments(@ValuesFrom("counted") value: Int) {
        }
    }

    /** Reflection lists overloads in no specified order, so each set is declared in both. */
    class NoArgumentsFirstFixture : OverloadedValuesTests() {
        companion object {
            fun ints(): List<Int> = listOf(1, 2)

            fun ints(count: Int): List<Int> = List(count) { it }

            fun staticInts(): List<Int> = listOf(3, 4)

            @JvmStatic
            fun staticInts(count: Int): List<Int> = List(count) { it }

            fun counted(count: Int): List<Int> = List(count) { it }

            fun counted(count: Int, start: Int): List<Int> = List(count) { start + it }
        }
    }

    class ArgumentsFirstFixture : OverloadedValuesTests() {
        companion object {
            fun ints(count: Int): List<Int> = List(count) { it }

            fun ints(): List<Int> = listOf(1, 2)

            @JvmStatic
            fun staticInts(count: Int): List<Int> = List(count) { it }

            fun staticInts(): List<Int> = listOf(3, 4)

            fun counted(count: Int, start: Int): List<Int> = List(count) { start + it }

            fun counted(count: Int): List<Int> = List(count) { it }
        }
    }

    interface ValuesSource<T> {
        fun pts(): T
    }

    abstract class AnyValues {
        abstract fun pts(): Any
    }

    class GenericBridgeFixture {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromOverride(@ValuesFrom("pts") value: Int) {
        }

        companion object : ValuesSource<List<Int>> {
            override fun pts(): List<Int> = listOf(1, 2)
        }
    }

    class CovariantBridgeFixture {
        @GeneratedParametersTest(name = "{arguments}")
        fun fromOverride(@ValuesFrom("pts") value: Int) {
        }

        companion object : AnyValues() {
            override fun pts(): List<Int> = listOf(1, 2)
        }
    }
}

private val BRIDGED = listOf(
    ValuesFromTest.GenericBridgeFixture::class.java,
    ValuesFromTest.CovariantBridgeFixture::class.java
)

private val OVERLOAD_ORDERS = listOf(
    ValuesFromTest.NoArgumentsFirstFixture::class.java,
    ValuesFromTest.ArgumentsFirstFixture::class.java
)

data class Point(val x: Int, val y: Int)

data class Segment(val from: Point, val to: Point)

object SharedPoints {
    fun points(): List<Point> = listOf(Point(10, 10))
}

fun topLevelPoints(): List<Point> = listOf(Point(20, 20))
