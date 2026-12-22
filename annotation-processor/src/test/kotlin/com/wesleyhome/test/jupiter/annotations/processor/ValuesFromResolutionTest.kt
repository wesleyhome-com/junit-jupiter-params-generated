package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertAll
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Test

/**
 * Puts each reference through both the annotation processor and a real test run, which have to agree
 * on whether it's right, and on what's wrong with it if it isn't.
 */
class ValuesFromResolutionTest {

    @Test
    fun testATopLevelFunctionIsNamedByTheClassItsFileCompilesInto() {
        assertResolves(
            "fixtures.ContextKt#topLevel" to "1",
            "fixtures.ContextKt#privateInBothFiles" to "2",
            "fixtures.OtherKt#privateInBothFiles" to "3",
            "fixtures.File_with_dashesKt#dashed" to "4",
            "fixtures.Renamed#inARenamedFile" to "5",
            "fixtures.Merged#inOnePart" to "6",
            "fixtures.Merged#inAnotherPart" to "7",
            "NoPackageKt#withoutAPackage" to "8"
        )
        assertRefused(
            "fixtures.WrongNameKt#topLevel" to "no class named [fixtures.WrongNameKt]",
            "fixtures.Context#topLevel" to "no class named [fixtures.Context]",
            "fixtures.JvmNamedKt#inARenamedFile" to "no class named [fixtures.JvmNamedKt]",
            "fixtures.OtherKt#topLevel" to "no function named [topLevel] on OtherKt or its companion object",
            "fixtures.PropertiesKt#ints" to "no function named [ints] on PropertiesKt or its companion object",
            "ContextKt#topLevel" to "no class named [ContextKt]"
        )
    }

    @Test
    fun testAFunctionOfAnotherModule() {
        assertResolves(
            "library.LibraryKt#libraryInts" to "1",
            "library.LibraryOwner.Nested#ints" to "2",
            "library.LibraryOwner\$Nested#ints" to "2",
            "library.LibraryMerged#mergedLibraryInts" to "3",
            "library.LibraryMerged#otherMergedLibraryInts" to "4"
        )
        assertRefused(
            "library.WrongNameKt#libraryInts" to "no class named [library.WrongNameKt]",
            "library.LibraryKt#mergedLibraryInts" to
                "no function named [mergedLibraryInts] on LibraryKt or its companion object"
        )
    }

    @Test
    fun testANestedClassIsNamedWithADotOrADollarSign() {
        assertResolves(
            "fixtures.Outer.Nested#ints" to "10",
            "fixtures.Outer\$Nested#ints" to "10",
            "fixtures.Outer.Nested.Deep#ints" to "11",
            "fixtures.Outer\$Nested\$Deep#ints" to "11",
            "fixtures.Outer.Nested\$Deep#ints" to "11",
            "fixtures.Outer\$Nested.Deep#ints" to "11",
            "fixtures.Outer.WithCompanion#ints" to "12",
            "fixtures.Outer\$WithCompanion#ints" to "12",
            "WithoutAPackage.Nested#ints" to "13",
            "WithoutAPackage\$Nested#ints" to "13",
            "fixtures.JavaOuter.Nested#ints" to "14",
            "fixtures.JavaOuter\$Nested#ints" to "14"
        )
        assertRefused(
            "fixtures.Outer.Missing#ints" to "no class named [fixtures.Outer.Missing]",
            "fixtures.Outer\$Missing#ints" to "no class named [fixtures.Outer\$Missing]",
            "fixtures.Outer\$Nest#ints" to "no class named [fixtures.Outer\$Nest]",
            "fixtures.Outer.Nested#nope" to "no function named [nope] on Nested or its companion object"
        )
    }

    @Test
    fun testADollarSignThatIsPartOfAClassName() {
        assertResolves(
            "fixtures.Price\$Tag#ints" to "20",
            "fixtures.Price\$Tag.In\$ner#ints" to "21",
            "fixtures.Price\$Tag\$In\$ner#ints" to "21"
        )
    }

    @Test
    fun testAClassNameNoClassCanHave() {
        assertRefused(
            "fixtures.#ints" to "no class named [fixtures.]",
            "fixtures..Owner#ints" to "no class named [fixtures..Owner]",
            ".Owner#ints" to "no class named [.Owner]",
            "fixtures.\$Owner#ints" to "no class named [fixtures.\$Owner]",
            "fixtures.Owner\$#ints" to "no class named [fixtures.Owner\$]",
            "fixtures.Outer\$\$Nested#ints" to "no class named [fixtures.Outer\$\$Nested]",
            "\$#ints" to "no class named [\$]",
            "fixtures/Owner#ints" to "no class named [fixtures/Owner]"
        )
    }

    @Test
    fun testAPrivateObjectAndACompanionObjectNamedAsClasses() {
        assertResolves(
            "fixtures.PrivateOwner#ints" to "30",
            "fixtures.Outer.PrivateNested#ints" to "31",
            "fixtures.Outer\$PrivateNested#ints" to "31",
            "fixtures.Outer.Companion#ints" to "32",
            "fixtures.Outer\$Companion#ints" to "32",
            "fixtures.Outer.WithCompanion.Values#ints" to "12"
        )
    }

    @Test
    fun testSpacesAroundEitherPartAreIgnored() {
        assertResolves(
            " fixtures.Owner#ints" to "40",
            "fixtures.Owner #ints" to "40",
            "fixtures.Owner# ints" to "40",
            "\tfixtures.Owner\t#\tints\t" to "40",
            " ownInts " to "50",
            "fixtures.ContextKt #topLevel" to "1",
            "fixtures.ContextKt# topLevel" to "1",
            "fixtures.Owner# spaced " to "42"
        )
        assertRefused(
            "fixtures.Owner # nope" to "no function named [nope] on Owner or its companion object",
            "fixtures.Missing #ints" to "no class named [fixtures.Missing]"
        )
    }

    @Test
    fun testAnyIterableIsAccepted() {
        assertResolves("fixtures.Owner#setOfInts" to "41")
        assertRefused(
            "fixtures.Owner#oneInt" to "[oneInt] must return an Iterable, Sequence or array, but returns Int"
        )
    }

    private fun assertResolves(vararg expected: Pair<String, String>) =
        assertOutcomes(expected.map { (reference, value) -> Outcome(reference, emptyList(), "ran with $value") })

    private fun assertRefused(vararg expected: Pair<String, String>) =
        assertOutcomes(
            expected.map { (reference, problem) ->
                val message = "@ValuesFrom(\"$reference\") on [value]: $problem"
                Outcome(reference, listOf(message), message)
            }
        )

    private fun assertOutcomes(expected: List<Outcome>) {
        val sources = FIXTURES + testClassWith(expected.map { it.reference })
        val errors = processorErrors(sources)
        val testClass = compiledWithoutProcessor(sources).loadClass("fixtures.ReferencesTest")
        assertAll {
            expected.forEachIndexed { index, outcome ->
                val actual = Outcome(
                    outcome.reference,
                    errors.filter { it.startsWith("@ValuesFrom(\"${outcome.reference}\")") },
                    runTest(testClass, "test$index")
                )
                assertThat(actual).isEqualTo(outcome)
            }
        }
    }

    private data class Outcome(val reference: String, val processorErrors: List<String>, val run: String)

    private fun testClassWith(references: List<String>): SourceFile {
        val tests = references.withIndex().joinToString("\n") { (index, reference) ->
            val literal = reference.replace("\$", "\\\$").replace("\t", "\\t")
            "@GeneratedParametersTest(name = \"{arguments}\") fun test$index(@ValuesFrom(\"$literal\") value: Int) {}"
        }
        return SourceFile.kotlin(
            "ReferencesTest.kt",
            """
            |package fixtures
            |
            |import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            |import com.wesleyhome.test.jupiter.annotations.ValuesFrom
            |
            |class ReferencesTest {
            |$tests
            |    companion object {
            |        fun ownInts(): List<Int> = listOf(50)
            |    }
            |}
            """.trimMargin()
        )
    }

    private companion object {
        val FIXTURES: List<SourceFile> = listOf(
            SourceFile.kotlin(
                "Context.kt",
                """
                package fixtures

                fun topLevel(): List<Int> = listOf(1)
                private fun privateInBothFiles(): List<Int> = listOf(2)

                object Owner {
                    fun ints(): List<Int> = listOf(40)
                    fun setOfInts(): Set<Int> = setOf(41)
                    fun oneInt(): Int = 1
                    fun ` spaced `(): List<Int> = listOf(42)
                }

                private object PrivateOwner {
                    fun ints(): List<Int> = listOf(30)
                }

                class Outer {
                    object Nested {
                        fun ints(): List<Int> = listOf(10)

                        object Deep {
                            fun ints(): List<Int> = listOf(11)
                        }
                    }

                    class WithCompanion {
                        companion object Values {
                            fun ints(): List<Int> = listOf(12)
                        }
                    }

                    private object PrivateNested {
                        fun ints(): List<Int> = listOf(31)
                    }

                    companion object {
                        fun ints(): List<Int> = listOf(32)
                    }
                }

                object `Price${'$'}Tag` {
                    fun ints(): List<Int> = listOf(20)

                    object `In${'$'}ner` {
                        fun ints(): List<Int> = listOf(21)
                    }
                }
                """.trimIndent()
            ),
            SourceFile.kotlin("Other.kt", "package fixtures\n\nprivate fun privateInBothFiles(): List<Int> = listOf(3)"),
            SourceFile.java(
                "JavaOuter.java",
                """
                package fixtures;

                class JavaOuter {
                    static class Nested {
                        static java.util.List<Integer> ints() { return java.util.List.of(14); }
                    }
                }
                """.trimIndent()
            ),
            SourceFile.kotlin("Properties.kt", "package fixtures\n\nval ints: List<Int> = listOf(1)"),
            SourceFile.kotlin("file-with-dashes.kt", "package fixtures\n\nfun dashed(): List<Int> = listOf(4)"),
            SourceFile.kotlin(
                "JvmNamed.kt",
                "@file:JvmName(\"Renamed\")\npackage fixtures\n\nfun inARenamedFile(): List<Int> = listOf(5)"
            ),
            SourceFile.kotlin(
                "OnePart.kt",
                "@file:JvmName(\"Merged\")\n@file:JvmMultifileClass\npackage fixtures\n\nfun inOnePart(): List<Int> = listOf(6)"
            ),
            SourceFile.kotlin(
                "AnotherPart.kt",
                "@file:JvmName(\"Merged\")\n@file:JvmMultifileClass\npackage fixtures\n\nfun inAnotherPart(): List<Int> = listOf(7)"
            ),
            SourceFile.kotlin(
                "NoPackage.kt",
                """
                fun withoutAPackage(): List<Int> = listOf(8)

                class WithoutAPackage {
                    object Nested {
                        fun ints(): List<Int> = listOf(13)
                    }
                }
                """.trimIndent()
            )
        )
    }
}
