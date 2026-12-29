package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.InvalidValuesFromException
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.java.values.JavaArrayValuesFixture
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.Test
import org.junit.platform.engine.discovery.DiscoverySelectors.selectClass
import org.junit.platform.testkit.engine.EngineTestKit
import java.util.AbstractMap.SimpleEntry
import java.util.concurrent.atomic.AtomicInteger

/** An array fits a parameter when Kotlin would accept it as the argument, which its class alone can't say. */
class ArrayValuesFromTest {

    @Test
    fun testElementsOfASubtypeFitAnOutProjection() {
        assertRuns(Fixture::class.java, "outNumbers", "[1]")
        assertRuns(Fixture::class.java, "outNullableNumbers", "[1]")
        assertRuns(Fixture::class.java, "outNullableNumbersFromNullable", "[1, null]")
        assertRuns(Fixture::class.java, "anyArray", "[1]")
        assertRuns(Fixture::class.java, "outAnyFromIntArrays", "[[1]]")
        assertRuns(Fixture::class.java, "orNull", "[1]", "null", "null")
    }

    @Test
    fun testElementsOfASupertypeFitAnInProjection() {
        assertRuns(Fixture::class.java, "inIntsFromNumbers", "[1]")
        assertRuns(Fixture::class.java, "inIntsFromNullableAny", "[a, null]")
        assertRuns(Fixture::class.java, "inIntsFromInts", "[1]")
        assertRuns(Fixture::class.java, "outArraysOfInIntsFromAny", "[[a]]")
    }

    @Test
    fun testNestedArraysFit() {
        assertRuns(Fixture::class.java, "outArraysOfOutNumbers", "[[1]]")
        assertRefused(
            Fixture::class.java, "arraysOfOutNumbers",
            "[nestedInts] returns Array<Array<Int>> values, but [value] is Array<Array<out Number>>"
        )
    }

    @Test
    fun testElementsThatCanNotFitAreRefused() {
        assertRefused(
            Fixture::class.java, "outNumbersFromStrings",
            "[strings] returns Array<String> values, but [value] is Array<out Number>"
        )
        assertRefused(
            Fixture::class.java, "outNumbersFromNullable",
            "[nullableInts] returns Array<Int?> values, but [value] is Array<out Number>"
        )
        assertRefused(
            Fixture::class.java, "outListsOfStrings",
            "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out List<String>>"
        )
        assertRefused(
            Fixture::class.java, "inIntsFromStrings",
            "[strings] returns Array<String> values, but [value] is Array<in Int>"
        )
        assertRefused(
            Fixture::class.java, "inNullableIntsFromNumbers",
            "[numbers] returns Array<Number> values, but [value] is Array<in Int?>"
        )
    }

    /** The test could put another `Number` into it, which an `Integer[]` can't hold. */
    @Test
    fun testElementsOfASubtypeDoNotFitWithoutAProjection() {
        assertRefused(
            Fixture::class.java, "numbersFromInts",
            "[ints] returns Array<Int> values, but [value] is Array<Number>"
        )
        assertRefused(
            NumberContractFixture::class.java, "array",
            "[ints] returns Array<Int> values, but [value] is Array<Number>"
        )
    }

    /** The test could add another `Number` to it. */
    @Test
    fun testAMutableCollectionOfASubtypeDoesNotFit() {
        assertRuns(Fixture::class.java, "outMutableListsOfInts", "[[1]]")
        assertRefused(
            Fixture::class.java, "outMutableListsOfNumbers",
            "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<Number>>"
        )
        for ((method, message) in listOf(
            "list" to "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<T>>",
            "nullableList" to "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<T>?>",
            "listOfNullable" to "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<T?>>",
            "collection" to "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableCollection<T>>",
            "iterable" to "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableIterable<T>>",
            "set" to "[hashSets] returns Array<HashSet<Int>> values, but [value] is Array<out MutableSet<T>>",
            "map" to "[hashMaps] returns Array<HashMap<String, Int>> values, but [value] is Array<out MutableMap<String, T>>",
            "entry" to "[entries] returns Array<SimpleEntry<String, Int>> values, but [value] is Array<out MutableEntry<String, T>>",
            "iterator" to "[listIterators] returns Array<MutableListIterator<Int>> values, but [value] is Array<out MutableIterator<T>>",
            "nested" to "[listsOfArrayLists] returns Array<ArrayList<ArrayList<Int>>> values, but [value] is Array<out List<MutableList<T>>>",
            "nestedArray" to "[nestedArrayLists] returns Array<Array<ArrayList<Int>>> values, but [value] is Array<out Array<out MutableList<T>>>"
        )) {
            assertRefused(MutableContractFixture::class.java, method, message)
        }
        assertRuns(MutableContractFixture::class.java, "readOnlyList", "[[1]]")
        assertRefused(
            StringMutableContractFixture::class.java, "inList",
            "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<in T>>"
        )
    }

    /** To Kotlin, a Java `List<Number>` is read-only as well as mutable. */
    @Test
    fun testAJavaCollectionOfASubtypeDoesNotFit() {
        assertRefused(
            JavaArrayValuesFixture::class.java, "listsOfNumbers",
            "[arrayLists] returns Array<out ArrayList<Int>> values, but [value] is Array<out MutableList<Number>>"
        )
        assertRefused(
            JavaArrayValuesFixture::class.java, "listsWithinABound",
            "[arrayLists] returns Array<out ArrayList<Int>> values, but [value] is Array<out L>"
        )
        assertRefused(
            JavaArrayValuesFixture::class.java, "listsOfListsOfNumbers",
            "[listsOfArrayLists] returns Array<out ArrayList<ArrayList<Int>>> values, but [value] is " +
                "Array<out MutableList<out MutableList<Number>>>"
        )
        assertRefused(
            JavaArrayValuesFixture::class.java, "listsOfSuperStrings",
            "[arrayLists] returns Array<out ArrayList<Int>> values, but [value] is Array<out MutableList<in String>>"
        )
        assertRefused(
            JavaArrayValuesFixture.OfNumbers::class.java, "listsOfTheClass",
            "[arrayLists] returns Array<out ArrayList<Int>> values, but [value] is Array<out MutableList<E>>"
        )
        assertRuns(JavaArrayValuesFixture::class.java, "listsOfSomeNumbers", "[[1]]")
        assertRuns(JavaArrayValuesFixture::class.java, "listsOfAnything", "[[1]]")
    }

    @Test
    fun testAPrimitiveArrayIsNoArrayOfObjects() {
        assertRefused(
            Fixture::class.java, "outNumbersFromIntArrays",
            "[intArrays] returns IntArray values, but [value] is Array<out Number>"
        )
        assertRefused(
            Fixture::class.java, "intArrayFromInts",
            "[ints] returns Array<Int> values, but [value] is IntArray"
        )
        assertRefused(
            Fixture::class.java, "anyArrayFromRawIntArrays",
            "[rawIntArrays] returned IntArray at position 0, but [value] is Array<*>"
        )
    }

    /** Kotlin reflection can't read the function's type, so the message names only the classes around it. */
    @Test
    fun testAnArrayWithATypeThatCanNotBeReadIsRefused() {
        assertRefused(
            Fixture::class.java, "outNumbersFromSuspending",
            "[suspending] returns Array<List> values, but [value] is Array<out Number>"
        )
        assertRefused(
            Fixture::class.java, "listsOfStringsFromSuspending",
            "[suspendingArrayLists] returns Array<ArrayList> values, but [value] is Array<out List<String>>"
        )
        assertRefused(
            Fixture::class.java, "suspendingFromArrayLists",
            "[arrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<List>"
        )
        assertRefused(
            Fixture::class.java, "suspendingFromRaw",
            "[rawInts] returned Array<Int> at position 0, but [value] is Array<List>"
        )
        assertRefused(
            SuspendingContractFixture::class.java, "suspending",
            "[hashMaps] returns Array<HashMap<String, Int>> values, but [value] is Array<Map>"
        )
        assertThat(invocationNames(Fixture::class.java, "suspending").size).isEqualTo(1)
    }

    @Test
    fun testAnArrayIsNamedWithItsElementsNextToAnotherType() {
        assertRefused(Fixture::class.java, "single", "[ints] returns Array<Int> values, but [value] is Int")
        assertRefused(Fixture::class.java, "singles", "[listOfInts] returns Int values, but [value] is Array<Int>")
    }

    @Test
    fun testATypeParameterTheTestClassBinds() {
        assertRuns(IntContractFixture::class.java, "array", "[1]")
        assertRuns(IntContractFixture::class.java, "outArray", "[1]")
        assertRuns(IntContractFixture::class.java, "nestedArray", "[[1]]")
        assertRuns(IntContractFixture::class.java, "nullableElements", "[1, null]")
        assertRuns(NumberContractFixture::class.java, "outArray", "[1]")
        assertRuns(NullableIntContractFixture::class.java, "nonNullElements", "[1]")
        assertRuns(ArrayContractFixture::class.java, "plain", "[1]")
        assertRefused(
            StringContractFixture::class.java, "array",
            "[ints] returns Array<Int> values, but [value] is Array<String>"
        )
        assertRefused(
            StringContractFixture::class.java, "outArray",
            "[ints] returns Array<Int> values, but [value] is Array<out String>"
        )
    }

    /** Kotlin adds a method that takes an `Integer[]` to the class. This runs whole classes, since JUnit may call that one. */
    @Test
    fun testATypeParameterOfAnInterfaceTheTestClassBinds() {
        for (fixture in listOf(IntInterfaceFixture::class.java, NumberInterfaceFixture::class.java)) {
            val tests = EngineTestKit.engine("junit-jupiter").selectors(selectClass(fixture)).execute().testEvents()
            assertThat(tests.failed().list(), fixture.simpleName).isEmpty()
            assertThat(tests.succeeded().list().map { it.testDescriptor.displayName }, fixture.simpleName)
                .isEqualTo(listOf("[1]"))
        }
    }

    @Test
    fun testATypeParameterOfTheFunctionStandsForAnyTypeWithinItsBounds() {
        assertRuns(GenericFixture::class.java, "array", "[1]")
        assertRuns(GenericFixture::class.java, "outArray", "[1]")
        assertRuns(GenericFixture::class.java, "inArray", "[1]")
        assertRuns(GenericFixture::class.java, "nestedArray", "[[1]]")
        assertRuns(GenericFixture::class.java, "nullableElements", "[1, null]")
        assertRuns(GenericFixture::class.java, "projected", "[1]")
        assertRuns(GenericFixture::class.java, "comparable", "[1]")
        assertRuns(GenericFixture::class.java, "boundedByAnother", "[[1]]")
        assertRuns(GenericFixture::class.java, "inBoundedArray", "[a, null]")
        assertRefused(
            GenericFixture::class.java, "comparableNumbers",
            "[atomics] returns Array<AtomicInteger> values, but [value] is Array<T>"
        )
        assertRefused(
            GenericFixture::class.java, "nestedNumbers",
            "[nestedStrings] returns Array<Array<String>> values, but [value] is Array<Array<T>>"
        )
    }

    /** Java's arrays are covariant. */
    @Test
    fun testAJavaArrayTakesElementsOfASubtype() {
        assertRuns(JavaArrayValuesFixture::class.java, "numbers", "[1]")
        assertRuns(JavaArrayValuesFixture::class.java, "generic", "[1]")
        assertRuns(JavaArrayValuesFixture.OfNumbers::class.java, "ofTheClass", "[1]")
        assertRefused(
            JavaArrayValuesFixture.OfStrings::class.java, "ofTheClass",
            "[ints] returns Array<out Int> values, but [value] is Array<out String>"
        )
        assertRefused(
            JavaArrayValuesFixture::class.java, "strings",
            "[ints] returns Array<out Int> values, but [value] is Array<out String>"
        )
    }

    @Test
    fun testAnArrayFromAFunctionThatDeclaresNoTypeIsCheckedByItsClass() {
        assertRuns(Fixture::class.java, "outNumbersFromRaw", "[1]")
        assertRuns(Fixture::class.java, "inIntsFromRaw", "[a]")
        assertRefused(
            Fixture::class.java, "outNumbersFromRawAny",
            "[rawAnys] returned Array<Any> at position 0, but [value] is Array<out Number>"
        )
        assertRefused(
            Fixture::class.java, "inIntsFromRawStrings",
            "[rawStrings] returned Array<String> at position 0, but [value] is Array<in Int>"
        )
        assertRefused(
            Fixture::class.java, "inIntsFromRawString",
            "[rawString] returned String at position 0, but [value] is Array<in Int>"
        )
    }

    /** Kotlin wouldn't accept these, but the test ran with them when only the class was compared. */
    @Test
    fun testAnArrayOfTheParametersClassStillFits() {
        assertRuns(Fixture::class.java, "intsFromNullable", "[1, null]")
        assertRuns(Fixture::class.java, "listsOfStringsFromListsOfInts", "[[1]]")
        assertRuns(AnyValuesContractFixture::class.java, "array", "[1]")
        assertRuns(MutableContractFixture::class.java, "listOfTheClass", "[[1]]")
        assertRuns(JavaArrayValuesFixture::class.java, "listsOfNumbersFromListsOfInts", "[[1]]")
    }

    private fun assertRuns(fixture: Class<*>, method: String, vararg names: String) {
        assertThat(invocationNames(fixture, method), method).isEqualTo(names.toList())
    }

    private fun assertRefused(fixture: Class<*>, method: String, message: String) {
        val function = message.substringAfter('[').substringBefore(']')
        assertThat(executionFailure(fixture, method), method)
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage("@ValuesFrom(\"$function\") on [value]: $message")
    }

    class Fixture : ArrayValues {
        @GeneratedParametersTest(name = "{arguments}")
        fun outNumbers(@ValuesFrom("ints") value: Array<out Number>) {
            check(value.first().toInt() == 1)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outNullableNumbers(@ValuesFrom("ints") value: Array<out Number?>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outNullableNumbersFromNullable(@ValuesFrom("nullableInts") value: Array<out Number?>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun anyArray(@ValuesFrom("ints") value: Array<*>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outAnyFromIntArrays(@ValuesFrom("arraysOfIntArrays") value: Array<out Any>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun orNull(@ValuesFrom("intsOrNull") value: Array<out Number>?) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun inIntsFromNumbers(@ValuesFrom("numbers") value: Array<in Int>) {
            value[0] = 2
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun inIntsFromNullableAny(@ValuesFrom("nullableAnys") value: Array<in Int>) {
            value[0] = 2
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun inIntsFromInts(@ValuesFrom("ints") value: Array<in Int>) {
            value[0] = 2
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outArraysOfInIntsFromAny(@ValuesFrom("nestedAnys") value: Array<out Array<in Int>>) {
            value[0][0] = 2
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outArraysOfOutNumbers(@ValuesFrom("nestedInts") value: Array<out Array<out Number>>) {
            check(value[0][0].toInt() == 1)
        }

        @GeneratedParametersTest
        fun arraysOfOutNumbers(@ValuesFrom("nestedInts") value: Array<Array<out Number>>) {
        }

        @GeneratedParametersTest
        fun outNumbersFromStrings(@ValuesFrom("strings") value: Array<out Number>) {
        }

        @GeneratedParametersTest
        fun outNumbersFromNullable(@ValuesFrom("nullableInts") value: Array<out Number>) {
        }

        @GeneratedParametersTest
        fun outListsOfStrings(@ValuesFrom("arrayLists") value: Array<out List<String>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outMutableListsOfInts(@ValuesFrom("arrayLists") value: Array<out MutableList<Int>>) {
            value[0].add(2)
        }

        @GeneratedParametersTest
        fun outMutableListsOfNumbers(@ValuesFrom("arrayLists") value: Array<out MutableList<Number>>) {
        }

        @GeneratedParametersTest
        fun inIntsFromStrings(@ValuesFrom("strings") value: Array<in Int>) {
        }

        @GeneratedParametersTest
        fun inNullableIntsFromNumbers(@ValuesFrom("numbers") value: Array<in Int?>) {
        }

        @GeneratedParametersTest
        fun numbersFromInts(@ValuesFrom("ints") value: Array<Number>) {
        }

        @GeneratedParametersTest
        fun outNumbersFromIntArrays(@ValuesFrom("intArrays") value: Array<out Number>) {
        }

        @GeneratedParametersTest
        fun intArrayFromInts(@ValuesFrom("ints") value: IntArray) {
        }

        @GeneratedParametersTest
        fun anyArrayFromRawIntArrays(@ValuesFrom("rawIntArrays") value: Array<*>) {
        }

        @GeneratedParametersTest
        fun outNumbersFromSuspending(@ValuesFrom("suspending") value: Array<out Number>) {
        }

        @GeneratedParametersTest
        fun listsOfStringsFromSuspending(@ValuesFrom("suspendingArrayLists") value: Array<out List<String>>) {
        }

        @GeneratedParametersTest
        fun suspendingFromArrayLists(@ValuesFrom("arrayLists") value: Array<out List<suspend () -> Int>>) {
        }

        @GeneratedParametersTest
        fun suspendingFromRaw(@ValuesFrom("rawInts") value: Array<out List<suspend () -> Int>>) {
        }

        @GeneratedParametersTest
        fun suspending(@ValuesFrom("suspending") value: Array<out List<suspend () -> Int>>) {
        }

        @GeneratedParametersTest
        fun single(@ValuesFrom("ints") value: Int) {
        }

        @GeneratedParametersTest
        fun singles(@ValuesFrom("listOfInts") value: Array<Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outNumbersFromRaw(@ValuesFrom("rawInts") value: Array<out Number>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun inIntsFromRaw(@ValuesFrom("rawAnys") value: Array<in Int>) {
            value[0] = 2
        }

        @GeneratedParametersTest
        fun outNumbersFromRawAny(@ValuesFrom("rawAnys") value: Array<out Number>) {
        }

        @GeneratedParametersTest
        fun inIntsFromRawStrings(@ValuesFrom("rawStrings") value: Array<in Int>) {
        }

        @GeneratedParametersTest
        fun inIntsFromRawString(@ValuesFrom("rawString") value: Array<in Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun intsFromNullable(@ValuesFrom("nullableInts") value: Array<Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun listsOfStringsFromListsOfInts(@ValuesFrom("lists") value: Array<List<String>>) {
        }
    }

    abstract class Contract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun array(@ValuesFrom("ints") value: Array<T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun outArray(@ValuesFrom("ints") value: Array<out T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nestedArray(@ValuesFrom("nestedInts") value: Array<Array<T>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nullableElements(@ValuesFrom("nullableInts") value: Array<T?>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nonNullElements(@ValuesFrom("ints") value: Array<T & Any>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun plain(@ValuesFrom("ints") value: T) {
        }
    }

    class IntContractFixture : Contract<Int>(), ArrayValues

    class NullableIntContractFixture : Contract<Int?>(), ArrayValues

    class NumberContractFixture : Contract<Number>(), ArrayValues

    class StringContractFixture : Contract<String>(), ArrayValues

    class ArrayContractFixture : Contract<Array<out Number>>(), ArrayValues

    abstract class MutableContract<T> {
        @GeneratedParametersTest
        fun list(@ValuesFrom("arrayLists") value: Array<out MutableList<T>>) {
        }

        @GeneratedParametersTest
        fun nullableList(@ValuesFrom("arrayLists") value: Array<out MutableList<T>?>) {
        }

        @GeneratedParametersTest
        fun listOfNullable(@ValuesFrom("arrayLists") value: Array<out MutableList<T?>>) {
        }

        @GeneratedParametersTest
        fun collection(@ValuesFrom("arrayLists") value: Array<out MutableCollection<T>>) {
        }

        @GeneratedParametersTest
        fun iterable(@ValuesFrom("arrayLists") value: Array<out MutableIterable<T>>) {
        }

        @GeneratedParametersTest
        fun set(@ValuesFrom("hashSets") value: Array<out MutableSet<T>>) {
        }

        @GeneratedParametersTest
        fun map(@ValuesFrom("hashMaps") value: Array<out MutableMap<String, T>>) {
        }

        @GeneratedParametersTest
        fun entry(@ValuesFrom("entries") value: Array<out MutableMap.MutableEntry<String, T>>) {
        }

        @GeneratedParametersTest
        fun iterator(@ValuesFrom("listIterators") value: Array<out MutableIterator<T>>) {
        }

        @GeneratedParametersTest
        fun nested(@ValuesFrom("listsOfArrayLists") value: Array<out List<MutableList<T>>>) {
        }

        @GeneratedParametersTest
        fun nestedArray(@ValuesFrom("nestedArrayLists") value: Array<out Array<out MutableList<T>>>) {
        }

        @GeneratedParametersTest
        fun inList(@ValuesFrom("arrayLists") value: Array<out MutableList<in T>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun readOnlyList(@ValuesFrom("arrayLists") value: Array<out List<T>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun listOfTheClass(@ValuesFrom("mutableLists") value: Array<out MutableList<T>>) {
        }
    }

    abstract class SuspendingContract<T> {
        @GeneratedParametersTest
        fun suspending(@ValuesFrom("hashMaps") value: Array<out Map<T, suspend () -> Int>>) {
        }
    }

    class SuspendingContractFixture : SuspendingContract<String>(), ArrayValues

    class MutableContractFixture : MutableContract<Number>(), ArrayValues

    class StringMutableContractFixture : MutableContract<String>(), ArrayValues

    interface InterfaceContract<T> : ArrayValues {
        @GeneratedParametersTest(name = "{arguments}")
        fun outArray(@ValuesFrom("ints") value: Array<out T>) {
        }
    }

    class IntInterfaceFixture : InterfaceContract<Int>

    class NumberInterfaceFixture : InterfaceContract<Number>

    abstract class AnyValuesContract<T> {
        @GeneratedParametersTest(name = "{arguments}")
        fun array(@ValuesFrom("anys") value: Array<T>) {
        }
    }

    class AnyValuesContractFixture : AnyValuesContract<Int>() {
        companion object {
            @JvmStatic
            fun anys(): List<Array<Any>> = listOf(arrayOf(1))
        }
    }

    class GenericFixture : ArrayValues {
        @GeneratedParametersTest(name = "{arguments}")
        fun <T> array(@ValuesFrom("ints") value: Array<T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Number> outArray(@ValuesFrom("ints") value: Array<out T>) {
            check(value.first().toInt() == 1)
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T> inArray(@ValuesFrom("ints") value: Array<in T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Number> inBoundedArray(@ValuesFrom("nullableAnys") value: Array<in T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Number> nestedArray(@ValuesFrom("nestedInts") value: Array<Array<T>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Any> nullableElements(@ValuesFrom("nullableInts") value: Array<T?>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Number> projected(@ValuesFrom("outInts") value: Array<T>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <T : Comparable<T>> comparable(@ValuesFrom("ints") value: Array<T>) {
            check(value.max() == value.first())
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun <E : Number, T : List<E>> boundedByAnother(@ValuesFrom("arrayLists") value: Array<T>) {
        }

        @GeneratedParametersTest
        fun <T> comparableNumbers(@ValuesFrom("atomics") value: Array<T>) where T : Number, T : Comparable<T> {
        }

        @GeneratedParametersTest
        fun <T : Number> nestedNumbers(@ValuesFrom("nestedStrings") value: Array<Array<T>>) {
        }
    }

    interface ArrayValues {
        companion object {
            fun ints(): List<Array<Int>> = listOf(arrayOf(1))
            fun nullableInts(): List<Array<Int?>> = listOf(arrayOf(1, null))
            fun intsOrNull(): List<Array<Int>?> = listOf(arrayOf(1), null)
            fun outInts(): List<Array<out Int>> = listOf(arrayOf(1))
            fun numbers(): List<Array<Number>> = listOf(arrayOf(1))
            fun nullableAnys(): List<Array<Any?>> = listOf(arrayOf("a", null))
            fun strings(): List<Array<String>> = listOf(arrayOf("a"))
            fun atomics(): List<Array<AtomicInteger>> = listOf(arrayOf(AtomicInteger(1)))
            fun lists(): List<Array<List<Int>>> = listOf(arrayOf(listOf(1)))
            fun arrayLists(): List<Array<ArrayList<Int>>> = listOf(arrayOf(arrayListOf(1)))
            fun mutableLists(): List<Array<MutableList<Int>>> = listOf(arrayOf(mutableListOf(1)))
            fun hashSets(): List<Array<HashSet<Int>>> = listOf(arrayOf(hashSetOf(1)))
            fun hashMaps(): List<Array<HashMap<String, Int>>> = listOf(arrayOf(hashMapOf("a" to 1)))
            fun entries(): List<Array<SimpleEntry<String, Int>>> = listOf(arrayOf(SimpleEntry("a", 1)))
            fun listIterators(): List<Array<MutableListIterator<Int>>> = listOf(arrayOf(mutableListOf(1).listIterator()))
            fun listsOfArrayLists(): List<Array<ArrayList<ArrayList<Int>>>> = listOf(arrayOf(arrayListOf(arrayListOf(1))))
            fun nestedArrayLists(): List<Array<Array<ArrayList<Int>>>> = listOf(arrayOf(arrayOf(arrayListOf(1))))
            fun suspending(): List<Array<List<suspend () -> Int>>> = listOf(arrayOf(listOf(suspend { 1 })))
            fun suspendingArrayLists(): List<Array<ArrayList<suspend () -> Int>>> = listOf(arrayOf(arrayListOf(suspend { 1 })))
            fun nestedInts(): List<Array<Array<Int>>> = listOf(arrayOf(arrayOf(1)))
            fun nestedAnys(): List<Array<Array<Any>>> = listOf(arrayOf(arrayOf("a")))
            fun nestedStrings(): List<Array<Array<String>>> = listOf(arrayOf(arrayOf("a")))
            fun intArrays(): List<IntArray> = listOf(intArrayOf(1))
            fun arraysOfIntArrays(): List<Array<IntArray>> = listOf(arrayOf(intArrayOf(1)))
            fun listOfInts(): List<Int> = listOf(1)
            fun rawInts(): List<*> = listOf(arrayOf(1))
            fun rawAnys(): List<*> = listOf(arrayOf<Any>("a"))
            fun rawStrings(): List<*> = listOf(arrayOf("a"))
            fun rawString(): List<*> = listOf("a")
            fun rawIntArrays(): List<*> = listOf(intArrayOf(1))
        }
    }
}
