package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertAll
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Test

/**
 * Puts parameters whose types involve a type parameter through both the annotation processor and a real
 * test run. The processor doesn't know what the type parameter stands for when the test runs, so it may
 * accept what the run refuses, but never refuses a value of a type the parameter can have.
 */
class ValuesFromTypeParameterTest {

    @Test
    fun testATypeParameterOfTheClass() {
        assertOutcomes(
            ofClass("<T>", "T", "ints").runsWith("1"),
            ofClass("<T : Any>", "T", "ints").runsWith("1"),
            ofClass("<T : Number>", "T", "ints").runsWith("1"),
            ofClass("<T : Number>", "T", "numbers", binding = "<Number>").runsWith("2"),
            ofClass("<T> where T : Number, T : Comparable<T>", "T", "ints").runsWith("1"),
            ofClass("<E : Enum<E>>", "E", "days", binding = "<java.time.DayOfWeek>").runsWith("MONDAY"),
            ofClass("<B : Number, T : B>", "T", "ints", binding = "<Number, Int>").runsWith("1"),
            ofClass("<T : List<Int>>", "T", "lists", binding = "<List<Int>>").runsWith("[1]"),
            ofClass("<E, T : List<E>>", "T", "lists", binding = "<Int, List<Int>>").runsWith("[1]")
        )
    }

    @Test
    fun testATypeParameterOfTheFunction() {
        assertOutcomes(
            ofFunction("<T>", "T", "ints").runsWith("1"),
            ofFunction("<T : Number>", "T", "ints").runsWith("1"),
            ofFunction("<T : Comparable<T>>", "T", "ints").runsWith("1"),
            ofFunction("<T> where T : Number, T : Comparable<T>", "T", "ints").runsWith("1"),
            ofFunction("<T> where T : Number, T : Comparable<T>", "List<T>", "lists").runsWith("[1]"),
            ofFunction("<T : Number>", "T", "strings").isRefused(
                "[strings] returns String values, but [value] is T",
                run = "[strings] returns String values, but [value] is Number"
            )
        )
    }

    @Test
    fun testATypeParameterOfAnInheritedInterface() {
        val sources = listOf(
            SourceFile.kotlin(
                "Contract.kt",
                """
                package fixtures

                import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
                import com.wesleyhome.test.jupiter.annotations.ValuesFrom

                interface Contract<T : CharSequence> {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun takesStrings(@ValuesFrom("strings") value: T) {}

                    @GeneratedParametersTest(name = "{arguments}")
                    fun takesInts(@ValuesFrom("ints") value: T) {}

                    companion object {
                        fun strings(): List<String> = listOf("a")
                        fun ints(): List<Int> = listOf(1)
                    }
                }

                interface Middle<U : CharSequence> : Contract<U>

                class ContractTest : Middle<CharSequence>
                """.trimIndent()
            )
        )
        val refused = "@ValuesFrom(\"ints\") on [value]: [ints] returns Int values, but [value] is"
        assertThat(processorErrors(sources)).isEqualTo(listOf("$refused T"))
        val testClass = compiledWithoutProcessor(sources).loadClass("fixtures.ContractTest")
        assertThat(runTest(testClass, "takesStrings")).isEqualTo("ran with a")
        assertThat(runTest(testClass, "takesInts")).isEqualTo("$refused CharSequence")
    }

    @Test
    fun testNullsNeedANullableParameterWhateverTheTypeParameterStandsFor() {
        assertOutcomes(
            ofClass("<T>", "T?", "ints").runsWith("1, null"),
            ofClass("<T>", "T?", "intsOrNull").runsWith("1, null, null"),
            ofClass("<T : Number>", "T?", "intsOrNull").runsWith("1, null, null"),
            ofClass("<T>", "T & Any", "ints", binding = "<Int?>").runsWith("1"),
            ofClass("<T : Number?>", "T & Any", "ints", binding = "<Int?>").runsWith("1"),
            ofClass("<T>", "List<T>?", "listsOrNull").runsWith("[1], null, null"),
            ofClass("<T>", "T", "intsOrNull", binding = "<Int?>").isRefused(mayReturnNull("intsOrNull")),
            ofClass("<T>", "T & Any", "intsOrNull", binding = "<Int?>").isRefused(mayReturnNull("intsOrNull")),
            ofClass("<T>", "List<T>", "listsOrNull").isRefused(mayReturnNull("listsOrNull"))
        )
    }

    @Test
    fun testAValueOnlySomeSubclassesTakeIsLeftToTheRun() {
        assertOutcomes(
            ofClass("<T>", "T", "ints", binding = "<String>")
                .isRefusedOnlyByTheRun("[ints] returns Int values, but [value] is String"),
            ofClass("<T : Number>", "T", "numbers")
                .isRefusedOnlyByTheRun("[numbers] returns Number values, but [value] is Int")
        )
    }

    @Test
    fun testAValueNoSubclassTakesIsRefused() {
        fun refused(typeParameters: String, values: String, element: String, binding: String = "<Int>") =
            ofClass(typeParameters, "T", values, binding).isRefused(
                "[$values] returns $element values, but [value] is T",
                run = "[$values] returns $element values, but [value] is Int"
            )
        assertOutcomes(
            refused("<T : Number>", "strings", "String"),
            refused("<T : Number>", "anys", "Any"),
            refused("<T : Number>", "genericLists", "List"),
            refused("<T : Comparable<T>>", "atomics", "AtomicInteger"),
            refused("<T> where T : Number, T : Comparable<T>", "atomics", "AtomicInteger"),
            refused("<T> where T : Comparable<T>, T : Number", "strings", "String"),
            refused("<B : Number, T : B>", "strings", "String", binding = "<Number, Int>"),
            ofClass("<T : Number?>", "T & Any", "strings", binding = "<Int?>").isRefused(
                "[strings] returns String values, but [value] is T",
                run = "[strings] returns String values, but [value] is Int"
            )
        )
    }

    @Test
    fun testATypeParameterInsideAnotherType() {
        assertOutcomes(
            ofClass("<T>", "List<T>", "lists").runsWith("[1]"),
            ofClass("<T : Number>", "List<T>", "lists").runsWith("[1]"),
            ofClass("<T : Comparable<T>>", "List<T>", "lists").runsWith("[1]"),
            ofClass("<T : Number>", "Collection<T>", "arrayLists").runsWith("[1]"),
            ofClass("<T : Number>", "MutableList<T>", "arrayLists").runsWith("[1]"),
            ofClass("<T : Number>", "Set<List<T>>", "setsOfLists").runsWith("[[1]]"),
            ofClass("<T : Any>", "List<T?>", "listsOfNullable").runsWith("[null]"),
            ofClass("<T>", "List<T & Any>", "lists").runsWith("[1]"),
            ofClass("<T : Number>", "List<List<T>?>", "listsOfListsOrNull").runsWith("[null]"),
            ofClass("<T>", "Map<T, String>", "intsToStrings").runsWith("{1=a}"),
            ofClass("<T : Comparable<T>>", "ClosedRange<T>", "ranges").runsWith("1..2"),
            ofClass("<T>", "Array<T>", "arraysOfAny", binding = "<Any>").runsWith("[1]"),
            ofClass("<T : Number>", "Outer<T>.Inner", "inners").runsWith("inner")
        )
    }

    /** `Comparable<Any>` is a `Comparable<Int>`, so a bound says nothing about what's compared. */
    @Test
    fun testATypeParameterInAContravariantPosition() {
        assertOutcomes(
            ofClass("<T : Number>", "Comparable<T>", "ints").runsWith("1"),
            ofClass("<T : Number>", "Comparable<T>", "comparables").runsWith("comparable"),
            ofClass("<T : Number>", "MutableList<in T>", "listsOfAny").runsWith("[1]"),
            ofClass("<T : Number>", "ComparableTo<T>", "comparables").runsWith("comparable")
        )
    }

    @Test
    fun testATypeParameterInATypeAlias() {
        assertOutcomes(
            ofClass("<T : Number>", "Values<T>", "lists").runsWith("[1]"),
            ofClass("<T : Number>", "Swapped<T, String>", "stringsToInts").runsWith("{a=1}"),
            ofClass("<T : Number>", "List<ListOrNull<T>>", "listsOfListsOrNull").runsWith("[null]"),
            ofClass("<T : Number>", "Values<T>", "strings").isRefused(
                "[strings] returns String values, but [value] is Values",
                run = "[strings] returns String values, but [value] is List"
            )
        )
    }

    /** The function's own type parameter can stand for whatever the test's does. */
    @Test
    fun testValuesInvolvingATypeParameterOfTheirOwn() {
        assertOutcomes(
            ofClass("<T>", "List<T>", "genericLists").runsWith("[]"),
            ofClass("<T : Number>", "List<T>", "genericLists").runsWith("[]"),
            ofClass("<T : List<Int>>", "T", "genericLists", binding = "<List<Int>>").runsWith("[]")
        )
    }

    /** The run sees only the outer type, so the build is the only place these mistakes show. */
    @Test
    fun testTypeArgumentsNoSubclassCanHaveAreRefusedByTheProcessor() {
        fun refused(typeParameters: String, type: String, values: String, message: String, ranWith: String) =
            Outcome(ofClass(typeParameters, type, values), listOf("[$values] returns $message"), "ran with $ranWith")
        assertOutcomes(
            refused("<T : Number>", "List<T>", "listsOfStrings", "List values, but [value] is List", "[a]"),
            refused(
                "<T> where T : Comparable<T>, T : Number", "List<T>", "listsOfStrings",
                "List values, but [value] is List", "[a]"
            ),
            refused("<T : Number>", "Collection<T>", "listsOfStrings", "List values, but [value] is Collection", "[a]"),
            refused("<T : Any>", "List<T>", "listsOfNullable", "List values, but [value] is List", "[null]"),
            refused("<T>", "Map<T, Int>", "intsToStrings", "Map values, but [value] is Map", "{1=a}")
        )
    }

    @Test
    fun testArraysOfATypeParameter() {
        assertOutcomes(
            ofClass("<T>", "Array<T>", "arrays").runsWith("[1]"),
            ofClass("<T : Number>", "Array<T>", "arrays").runsWith("[1]"),
            ofClass("<T : Number>", "Array<out T>", "arrays").runsWith("[1]"),
            ofClass("<T : Number>", "Array<out T>", "arrays", binding = "<Number>").runsWith("[1]"),
            ofClass("<T : Number>", "Array<in T>", "arraysOfAny").runsWith("[1]"),
            ofClass("<T : Number>", "Array<Array<T>>", "arraysOfArrays").runsWith("[[1]]"),
            ofClass("<T : Any>", "Array<T?>", "arraysOfNullable").runsWith("[1, null]"),
            ofFunction("<T>", "Array<T>", "arrays").runsWith("[1]"),
            ofFunction("<T : Comparable<T>>", "Array<T>", "arrays").runsWith("[1]"),
            ofFunction("<T : Number>", "Array<T>", "arraysOfOutInts").runsWith("[1]"),
            ofFunction("<T : Number>", "Array<out T>", "arrays").runsWith("[1]"),
            ofFunction("<T : Number>", "Array<Array<T>>", "arraysOfArrays").runsWith("[[1]]"),
            ofJavaClass("<T extends Number>", "T[]", "arrays").runsWith("[1]"),
            ofJavaClass("<T extends Number>", "T[]", "arrays", binding = "<Number>").runsWith("[1]"),
            ofClass("<T : Number>", "Array<T>", "arraysOfStrings").isRefused(
                "[arraysOfStrings] returns Array<String> values, but [value] is Array<T>",
                run = "[arraysOfStrings] returns Array<String> values, but [value] is Array<Int>"
            ),
            ofFunction("<T : Number>", "Array<T>", "arraysOfStrings")
                .isRefused("[arraysOfStrings] returns Array<String> values, but [value] is Array<T>"),
            ofFunction("<T> where T : Number, T : Comparable<T>", "Array<T>", "arraysOfAtomics")
                .isRefused("[arraysOfAtomics] returns Array<AtomicInteger> values, but [value] is Array<T>"),
            ofClass("<T>", "Array<T>", "arrays", binding = "<String>")
                .isRefusedOnlyByTheRun("[arrays] returns Array<Int> values, but [value] is Array<String>"),
            ofClass("<T : Number>", "Array<T>", "arrays", binding = "<Number>")
                .isRefusedOnlyByTheRun("[arrays] returns Array<Int> values, but [value] is Array<Number>")
        )
    }

    @Test
    fun testArraysWithoutATypeParameter() {
        fun of(type: String, values: String) = ofFunction("", type, values)
        fun refused(type: String, values: String, element: String) =
            of(type, values).isRefused("[$values] returns $element values, but [value] is $type")
        assertOutcomes(
            of("Array<out Number>", "arrays").runsWith("[1]"),
            of("Array<out Number?>", "arraysOfNullable").runsWith("[1, null]"),
            of("Array<out Number>?", "arraysOrNull").runsWith("[1], null, null"),
            of("Array<*>", "arrays").runsWith("[1]"),
            of("Array<out Any>", "arraysOfIntArrays").runsWith("[[1]]"),
            of("Array<in Int>", "arraysOfAny").runsWith("[1]"),
            of("Array<out Array<out Number>>", "arraysOfArrays").runsWith("[[1]]"),
            of("IntArray", "intArrays").runsWith("[1]"),
            refused("Array<out Number>", "arraysOfStrings", "Array<String>"),
            refused("Array<out Number>", "arraysOfNullable", "Array<Int?>"),
            refused("Array<out Number>", "intArrays", "IntArray"),
            refused("Array<Number>", "arrays", "Array<Int>"),
            refused("Array<Array<out Number>>", "arraysOfArrays", "Array<Array<Int>>"),
            refused("Array<in Int>", "arraysOfStrings", "Array<String>"),
            refused("Array<out List<String>>", "arraysOfArrayLists", "Array<ArrayList<Int>>"),
            refused("IntArray", "arrays", "Array<Int>"),
            refused("Int", "arrays", "Array<Int>")
        )
    }

    @Test
    fun testArraysOfMutableCollections() {
        assertOutcomes(
            ofFunction("", "Array<out MutableList<Int>>", "arraysOfArrayLists").runsWith("[[1]]"),
            ofFunction("", "Array<out MutableList<Number>>", "arraysOfArrayLists")
                .isRefused("[arraysOfArrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<Number>>"),
            ofClass("<T>", "Array<out MutableList<T>>", "arraysOfArrayLists", binding = "<Number>").isRefusedOnlyByTheRun(
                "[arraysOfArrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<T>>"
            ),
            ofJavaClass("<T>", "List<? extends Number>[]", "arraysOfArrayLists").runsWith("[[1]]"),
            ofJavaClass("<T>", "List<Number>[]", "arraysOfArrayLists").isRefusedOnlyByTheRun(
                "[arraysOfArrayLists] returns Array<ArrayList<Int>> values, but [value] is Array<out MutableList<Number>>"
            )
        )
    }

    @Test
    fun testJavaArraysAreCovariant() {
        assertOutcomes(
            ofJavaClass("<T>", "Number[]", "arrays").runsWith("[1]"),
            ofJavaClass("<T>", "Object[]", "arraysOfIntArrays").runsWith("[[1]]"),
            ofJavaClass("<T>", "Number[][]", "arraysOfArrays").runsWith("[[1]]"),
            ofJavaClass("<T>", "String[]", "arrays")
                .isRefused("[arrays] returns Array<Int> values, but [value] is Array<out String>")
        )
    }

    @Test
    fun testAJavaTypeParameter() {
        assertOutcomes(
            ofJavaClass("<T>", "T", "ints").runsWith("1"),
            ofJavaClass("<T extends Number & Comparable<T>>", "T", "ints").runsWith("1"),
            ofJavaClass("<T extends Number>", "List<T>", "lists").runsWith("[1]"),
            ofJavaClass("<T extends Number>", "List<T>", "arrayLists").runsWith("[1]"),
            ofJavaClass("<T extends Number>", "List<? extends T>", "lists").runsWith("[1]"),
            ofJavaClass("<T extends Number>", "Set<List<T>>", "setsOfLists").runsWith("[[1]]"),
            ofJavaClass("<T extends Number>", "List<List<T>>", "listsOfListsOrNull").runsWith("[null]"),
            ofJavaClass("<T>", "Map<T, String>", "intsToStrings").runsWith("{1=a}"),
            ofJavaClass("<T extends List<Integer>>", "T", "genericLists", binding = "<List<Integer>>").runsWith("[]"),
            ofJavaClass("<T extends Number>", "T", "strings").isRefused(
                "[strings] returns String values, but [value] is T",
                run = "[strings] returns String values, but [value] is Int"
            ),
            Outcome(
                ofJavaClass("<T extends Number>", "List<T>", "listsOfStrings"),
                listOf("[listsOfStrings] returns List values, but [value] is MutableList"),
                "ran with [a]"
            )
        )
    }

    /** A test with a parameter of [type] whose [typeParameters] are its own, or its class's if there's a [binding]. */
    private data class Case(
        val typeParameters: String,
        val type: String,
        val values: String,
        val binding: String?,
        val isJava: Boolean = false
    )

    private data class Outcome(val case: Case, val processorErrors: List<String>, val run: String)

    private fun ofClass(typeParameters: String, type: String, values: String, binding: String = "<Int>") =
        Case(typeParameters, type, values, binding)

    private fun ofFunction(typeParameters: String, type: String, values: String) =
        Case(typeParameters, type, values, binding = null)

    private fun ofJavaClass(typeParameters: String, type: String, values: String, binding: String = "<Integer>") =
        Case(typeParameters, type, values, binding, isJava = true)

    private fun Case.runsWith(values: String) = Outcome(this, emptyList(), "ran with $values")

    private fun Case.isRefused(processor: String, run: String = processor) = Outcome(this, listOf(processor), run)

    private fun Case.isRefusedOnlyByTheRun(message: String) = Outcome(this, emptyList(), message)

    private fun mayReturnNull(function: String) =
        "[$function] may return null, but [value] is not nullable. Declare it nullable or annotate it @WithNull"

    private fun assertOutcomes(vararg expected: Outcome) {
        val sources = sourcesOf(expected.map { it.case })
        val errors = processorErrors(sources)
        val classLoader = compiledWithoutProcessor(sources)
        assertAll {
            expected.forEachIndexed { index, outcome ->
                fun withoutReference(message: String) =
                    message.substringAfter("on [value$index]: ").replace("[value$index]", "[value]")
                val actual = Outcome(
                    outcome.case,
                    errors.filter { "on [value$index]: " in it }.map(::withoutReference),
                    withoutReference(runTest(classLoader.loadClass("fixtures.Generated$index"), "test"))
                )
                assertThat(actual).isEqualTo(outcome)
            }
        }
    }

    private fun sourcesOf(cases: List<Case>): List<SourceFile> =
        FIXTURES + cases.mapIndexed { index, case ->
            when {
                case.isJava -> SourceFile.java("Contract$index.java", javaSourceOf(case, index))
                case.binding != null -> SourceFile.kotlin("Contract$index.kt", contractSourceOf(case, index))
                else -> SourceFile.kotlin("Generated$index.kt", functionSourceOf(case, index))
            }
        }

    private fun contractSourceOf(case: Case, index: Int) = """
        $KOTLIN_HEADER

        abstract class Contract$index${case.typeParameters} {
            @GeneratedParametersTest(name = "{arguments}")
            fun test(@ValuesFrom("fixtures.Fixtures#${case.values}") value$index: ${case.type}) {}
        }

        class Generated$index : Contract$index${case.binding}()
    """.trimIndent()

    private fun functionSourceOf(case: Case, index: Int): String {
        val (declared, where) = (case.typeParameters + " where ").split(" where ")
        return """
            $KOTLIN_HEADER

            class Generated$index {
                @GeneratedParametersTest(name = "{arguments}")
                fun $declared test(@ValuesFrom("fixtures.Fixtures#${case.values}") value$index: ${case.type})
                    ${if (where.isEmpty()) "" else "where $where"} {}
            }
        """.trimIndent()
    }

    private fun javaSourceOf(case: Case, index: Int) = """
        package fixtures;

        import com.wesleyhome.test.jupiter.annotations.*;
        import java.util.*;

        abstract class Contract$index${case.typeParameters} {
            @GeneratedParametersTest(name = "{arguments}")
            public void test(@ValuesFrom("fixtures.Fixtures#${case.values}") ${case.type} value$index) {}
        }

        class Generated$index extends Contract$index${case.binding} {}
    """.trimIndent()

    private companion object {
        val KOTLIN_HEADER = """
            package fixtures

            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.ValuesFrom
        """.trimIndent()

        val FIXTURES: List<SourceFile> = listOf(
            SourceFile.kotlin(
                "Fixtures.kt",
                """
                package fixtures

                import java.time.DayOfWeek
                import java.util.concurrent.atomic.AtomicInteger

                typealias Values<X> = List<X>
                typealias Swapped<X, Y> = Map<Y, X>
                typealias ListOrNull<X> = List<X>?
                typealias ComparableTo<X> = Comparable<X>

                class Outer<in X> {
                    inner class Inner {
                        override fun toString() = "inner"
                    }
                }

                object ComparableToAny : Comparable<Any> {
                    override fun compareTo(other: Any) = 0
                    override fun toString() = "comparable"
                }

                object Fixtures {
                    fun ints(): List<Int> = listOf(1)
                    fun intsOrNull(): List<Int?> = listOf(1, null)
                    fun numbers(): List<Number> = listOf(2)
                    fun anys(): List<Any> = listOf(1)
                    fun strings(): List<String> = listOf("a")
                    fun atomics(): List<AtomicInteger> = listOf(AtomicInteger(1))
                    fun days(): List<DayOfWeek> = listOf(DayOfWeek.MONDAY)
                    fun comparables(): List<Comparable<Any>> = listOf(ComparableToAny)
                    fun lists(): List<List<Int>> = listOf(listOf(1))
                    fun listsOrNull(): List<List<Int>?> = listOf(listOf(1), null)
                    fun listsOfNullable(): List<List<Int?>> = listOf(listOf(null))
                    fun listsOfListsOrNull(): List<List<List<Int>?>> = listOf(listOf(null))
                    fun listsOfStrings(): List<List<String>> = listOf(listOf("a"))
                    fun listsOfAny(): List<MutableList<Any>> = listOf(mutableListOf(1))
                    fun arrayLists(): List<ArrayList<Int>> = listOf(arrayListOf(1))
                    fun <E> genericLists(): List<List<E>> = listOf(emptyList())
                    fun setsOfLists(): List<Set<List<Int>>> = listOf(setOf(listOf(1)))
                    fun intsToStrings(): List<Map<Int, String>> = listOf(mapOf(1 to "a"))
                    fun stringsToInts(): List<Map<String, Int>> = listOf(mapOf("a" to 1))
                    fun ranges(): List<IntRange> = listOf(1..2)
                    fun arrays(): List<Array<Int>> = listOf(arrayOf(1))
                    fun arraysOrNull(): List<Array<Int>?> = listOf(arrayOf(1), null)
                    fun arraysOfAny(): List<Array<Any>> = listOf(arrayOf(1))
                    fun arraysOfNullable(): List<Array<Int?>> = listOf(arrayOf(1, null))
                    fun arraysOfOutInts(): List<Array<out Int>> = listOf(arrayOf(1))
                    fun arraysOfStrings(): List<Array<String>> = listOf(arrayOf("a"))
                    fun arraysOfAtomics(): List<Array<AtomicInteger>> = listOf(arrayOf(AtomicInteger(1)))
                    fun arraysOfArrays(): List<Array<Array<Int>>> = listOf(arrayOf(arrayOf(1)))
                    fun arraysOfArrayLists(): List<Array<ArrayList<Int>>> = listOf(arrayOf(arrayListOf(1)))
                    fun arraysOfIntArrays(): List<Array<IntArray>> = listOf(arrayOf(intArrayOf(1)))
                    fun intArrays(): List<IntArray> = listOf(intArrayOf(1))
                    fun inners(): List<Outer<Int>.Inner> = listOf(Outer<Int>().Inner())
                }
                """.trimIndent()
            )
        )
    }
}
