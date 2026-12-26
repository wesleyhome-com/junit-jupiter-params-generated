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
            "library.LibraryMerged#otherMergedLibraryInts" to "4",
            "library.Library\$Merged#dollarLibraryInts" to "5",
            "library.Library.Merged#dollarLibraryInts" to "5",
            "library.LibraryKt__NamedLikeAPart#intsOutsideAPart" to "6"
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
            "fixtures.Price\$Tag\$In\$ner#ints" to "21",
            "fixtures.Price\$Tag.In#ints" to "22"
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

    @Test
    fun testAnObjectWithAFunctionItsSuperclassHasToo() {
        assertResolves(
            "fixtures.Hidden#ints" to "60",
            "fixtures.Hidden#names" to "61",
            "fixtures.WithDerivedCompanion.Companion#ints" to "60",
            "fixtures.PublicObject#names" to "62",
            "fixtures.InternalObject#names" to "63",
            "fixtures.Shell.ProtectedObject#names" to "64",
            "fixtures.PrivateShell.PublicObject#names" to "65"
        )
        assertRefused(
            "fixtures.Hidden#moreNames" to "[moreNames] returns String values, but [value] is Int",
            "fixtures.WithDerivedCompanion.Companion#names" to "[names] returns String values, but [value] is Int",
            "fixtures.WithDerivedCompanion#ints" to "[ints] returns String values, but [value] is Int",
            "fixtures.PublicObject#ints" to "[ints] returns String values, but [value] is Int"
        )
    }

    @Test
    fun testAStaticOverloadInAPrivateObjectIsFoundBeforeItsOtherFunctions() {
        assertRefused(
            "fixtures.Hidden#overloaded" to "[overloaded] must take no arguments, but takes 1",
            "library.PrivateLibraryOwner#overloaded" to "[overloaded] must take no arguments, but takes 1"
        )
    }

    @Test
    fun testTheHiddenClassOfOneFileInAMultifileClass() {
        assertResolves(
            "fixtures.Merged__OnePartKt#inOnePart" to "6",
            "fixtures.Merged__AnotherPartKt#inAnotherPart" to "7",
            "fixtures.Merged___1_more_partKt#inAnOddlyNamedPart" to "9"
        )
        assertRefused(
            "fixtures.Merged__OnePartKt#inAnotherPart" to
                "no function named [inAnotherPart] on Merged__OnePartKt or its companion object",
            "fixtures.Merged__MissingKt#inOnePart" to "no class named [fixtures.Merged__MissingKt]",
            "fixtures.ContextKt__ContextKt#topLevel" to "no class named [fixtures.ContextKt__ContextKt]",
            "fixtures.Renamed__JvmNamedKt#inARenamedFile" to "no class named [fixtures.Renamed__JvmNamedKt]",
            "fixtures.Double#underscored" to "no class named [fixtures.Double]"
        )
    }

    @Test
    fun testTheHiddenClassOfAFileInAnotherModulesMultifileClass() {
        assertResolves(
            "library.LibraryMerged__LibraryPartKt#mergedLibraryInts" to "3",
            "library.LibraryMerged__OtherLibraryPartKt#otherMergedLibraryInts" to "4",
            "library.Library\$Merged__DollarPartKt#dollarLibraryInts" to "5"
        )
        assertRefused(
            "library.LibraryMerged__LibraryPartKt#missing" to
                "no function named [missing] on LibraryMerged__LibraryPartKt or its companion object",
            "library.LibraryMerged__LibraryPartKt#countedLibraryInts" to
                "[countedLibraryInts] must take no arguments, but takes 1",
            "library.LibraryKt__NamedLikeAPart#libraryInts" to
                "no function named [libraryInts] on LibraryKt__NamedLikeAPart or its companion object"
        )
        assertRefusedUnlessKspHidesTheFile(
            "library.LibraryMerged__OtherLibraryPartKt#mergedLibraryInts" to
                "no function named [mergedLibraryInts] on LibraryMerged__OtherLibraryPartKt or its companion object",
            "library.LibraryMerged__MissingKt#mergedLibraryInts" to "no class named [library.LibraryMerged__MissingKt]",
            "library.LibraryKt__LibraryKt#libraryInts" to "no class named [library.LibraryKt__LibraryKt]"
        )
    }

    /** A file system that ignores letter case, as Windows and macOS have, finds a file for some of these. */
    @Test
    fun testAClassNameHasToMatchInLetterCase() {
        assertResolves("fixtures.Shelf.Dates#ints" to "70")
        assertRefused(
            "fixtures.Outer.nested#ints" to "no class named [fixtures.Outer.nested]",
            "fixtures.outer#ints" to "no class named [fixtures.outer]",
            "fixtures.contextKt#topLevel" to "no class named [fixtures.contextKt]",
            "library.LibraryOwner.nested#ints" to "no class named [library.LibraryOwner.nested]"
        )
    }

    @Test
    fun testAnInstanceFunctionNamedWithSpaces() {
        assertRefused(
            "fixtures.InstanceOnly# spaced " to "[spaced] $INSTANCE_FUNCTION",
            "fixtures.InstanceOnly# plain " to "[plain] $INSTANCE_FUNCTION"
        )
    }

    private fun assertResolves(vararg expected: Pair<String, String>) =
        assertOutcomes(expected.map { (reference, value) -> Outcome(reference, emptyList(), "ran with $value") })

    private fun assertRefused(vararg expected: Pair<String, String>) = assertOutcomes(expected.map { refused(it) })

    /** From 2.3.16 on, KSP doesn't say which file another module's function is in, so only the test run can tell. */
    private fun assertRefusedUnlessKspHidesTheFile(vararg expected: Pair<String, String>) =
        assertOutcomes(
            expected.map { refused(it) }
                .map { if (KSP_VERSION < KotlinVersion(2, 3, 16)) it else it.copy(processorErrors = emptyList()) }
        )

    private fun refused(expected: Pair<String, String>): Outcome {
        val (reference, problem) = expected
        val message = "@ValuesFrom(\"$reference\") on [value]: $problem"
        return Outcome(reference, listOf(message), message)
    }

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
        /** The Kotlin version that KSP versions such as `2.2.21-2.0.4` start with, or KSP's own since 2.3.0. */
        val KSP_VERSION: KotlinVersion = System.getProperty("kspVersion").substringBefore('-').split('.')
            .let { (major, minor, patch) -> KotlinVersion(major.toInt(), minor.toInt(), patch.toInt()) }

        const val INSTANCE_FUNCTION =
            "must be static or declared in an object or companion object, because values are generated before " +
                "the test instance exists"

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

                class InstanceOnly {
                    fun ` spaced `(): List<Int> = listOf(1)
                    fun plain(): List<Int> = listOf(1)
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

                    object In {
                        fun ints(): List<Int> = listOf(22)
                    }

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
            SourceFile.kotlin(
                "Derived.kt",
                """
                package fixtures

                open class Base {
                    companion object {
                        fun ints(): List<Int> = listOf(60)
                        fun names(): List<String> = listOf("the superclass's")
                        fun moreNames(): List<String> = listOf("the superclass's")
                    }
                }

                private object Hidden : Base() {
                    fun ints(): List<String> = listOf("its own")
                    @JvmStatic fun names(): List<Int> = listOf(61)
                    fun moreNames(): List<Int> = listOf(1)
                    @JvmStatic fun overloaded(count: Int): List<Int> = List(count) { it }
                    fun overloaded(): List<Int> = listOf(1)
                }

                class WithDerivedCompanion {
                    companion object : Base() {
                        @JvmStatic fun ints(): List<String> = listOf("its own")
                        fun names(): List<Int> = listOf(1)
                    }
                }

                object PublicObject : Base() {
                    fun ints(): List<String> = listOf("its own")
                    fun names(): List<Int> = listOf(62)
                }

                internal object InternalObject : Base() {
                    fun names(): List<Int> = listOf(63)
                }

                open class Shell {
                    protected object ProtectedObject : Base() {
                        fun names(): List<Int> = listOf(64)
                    }
                }

                private class PrivateShell {
                    object PublicObject : Base() {
                        fun names(): List<Int> = listOf(65)
                    }
                }
                """.trimIndent()
            ),
            SourceFile.kotlin(
                "Shelf.kt",
                "package fixtures\n\nclass Shelf {\n    object Dates { fun ints(): List<Int> = listOf(70) }\n}"
            ),
            SourceFile.kotlin(
                "ShelfPackage.kt",
                "package fixtures.shelf\n\nobject Dates { fun ints(): List<String> = listOf(\"another package's\") }"
            ),
            SourceFile.kotlin(
                "1-more.part.kt",
                "@file:JvmName(\"Merged\")\n@file:JvmMultifileClass\npackage fixtures\n\nfun inAnOddlyNamedPart(): List<Int> = listOf(9)"
            ),
            SourceFile.kotlin("Double__underscore.kt", "package fixtures\n\nfun underscored(): List<Int> = listOf(1)"),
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
                "anotherPart.kt",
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
