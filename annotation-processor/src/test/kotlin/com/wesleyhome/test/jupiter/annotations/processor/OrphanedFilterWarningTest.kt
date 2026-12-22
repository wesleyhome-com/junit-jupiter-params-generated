package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Test

/**
 * Compiles each source through the processor and runs the same classes, so that a warning, or none, is
 * compared with what the extension does with the filter. Where a warning says what to change, the change
 * has to make the filter work.
 */
class OrphanedFilterWarningTest {

    @Test
    fun testHelpersAreNotFilters() {
        assertNoWarnings(
            """
            interface Checks { fun overriding_filter(value: Int): Boolean }

            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun test($VALUE, @StringSource(["a"]) text: String) { check(apply_filter(value)) }

                fun instance_filter(value: Int): Boolean = value > 1

                companion object : Checks {
                    override fun overriding_filter(value: Int): Boolean = value > 1
                    fun is_filter_enabled(value: Int): Boolean = true
                    fun apply_filter(value: Int): Boolean = value > 0
                    fun reset_filter_cache() {}
                    fun value_filtered(value: Int): Boolean = value > 1
                    fun noParameters_filter(): Boolean = false
                    fun notBoolean_filter(value: Int): Int = value
                    fun otherName_filter(amount: Int): Boolean = amount > 1
                    fun oneOtherName_filter(value: Int, amount: Int): Boolean = value > amount
                    fun otherType_filter(value: String): Boolean = value.isEmpty()
                    suspend fun suspending_filter(value: Int): Boolean = value > 1
                    fun Int.extension_filter(value: Int): Boolean = this > value
                }
            }
            """,
            "Sample#test" to "ran with 1, a, 2, a, 3, a"
        )
    }

    @Test
    fun testAListedFilterIsUsed() {
        assertNoWarnings(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}", filters = ["shared_filter"])
                fun test($VALUE) {}

                companion object { fun shared_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Sample#test" to "ran with 2, 3"
        )
    }

    /** The class with the filter doesn't mention its name, so only the test's annotation shows that it's used. */
    @Test
    fun testAFilterListedByAnInheritedTestIsUsed() {
        val base = kotlin(
            """
            const val SHARED = "shared" + "_filter"
            const val TRIMMED = " trimmed_filter ".trim()

            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}", filters = [SHARED])
                fun plain($VALUE) {}
                @GeneratedParametersTest(name = "{arguments}", filters = ["compiled"])
                fun byCompiledName($VALUE) {}
            }
            abstract class BaseWithAConstantKspCannotEvaluate {
                @GeneratedParametersTest(name = "{arguments}", filters = [TRIMMED])
                fun trimmed($VALUE) {}
            }
            """,
            "Base.kt"
        )
        val children = kotlin(
            """
            class Child : Base() {
                companion object {
                    fun shared_filter(value: Int): Boolean = value > 1
                    @JvmName("compiled") fun declared_filter(value: Int): Boolean = value > 2
                }
            }
            class ChildOfTheOther : BaseWithAConstantKspCannotEvaluate() {
                companion object { fun trimmed_filter(value: Int): Boolean = value > 1 }
            }
            """
        )
        assertNoWarnings(
            listOf(base, children),
            "Child#plain" to "ran with 2, 3",
            "Child#byCompiledName" to "ran with 3",
            "ChildOfTheOther#trimmed" to "ran with 2, 3"
        )
    }

    @Test
    fun testAFilterListedByAnInheritedJavaTestIsUsed() {
        val base = java(
            """
            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}", filters = "shared_filter")
                public void test(@IntRangeSource(min = 1, max = 3) int value) {}
            }
            """,
            "Base.java"
        )
        val child = java("final class JavaSample extends Base { static boolean shared_filter(int value) { return value > 1; } }")
        assertNoWarnings(listOf(base, child), "JavaSample#test" to "ran with 2, 3")
    }

    @Test
    fun testATestIsNotAFilterWhateverItsName() {
        assertNoWarnings(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun discount_filter_applies($VALUE): Boolean = true
                @RepeatedTest(1)
                fun repeated_filter(value: TestInfo): Boolean = true
                @GeneratedParametersTest(name = "{arguments}")
                fun discount($VALUE) {}
            }
            """,
            "Sample#discount" to "ran with 1, 2, 3"
        )
    }

    @Test
    fun testATestAnnotatedThroughAnAliasIsRecognized() {
        assertNoWarnings(
            """
            typealias Generated = GeneratedParametersTest

            class Sample {
                @Generated(name = "{arguments}")
                fun aliased($VALUE) {}
                @GeneratedParametersTest(name = "{arguments}")
                fun other($VALUE) {}

                companion object { fun aliased_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Sample#aliased" to "ran with 2, 3"
        )
    }

    @Test
    fun testASubclassMayHaveTheTestForAFilter() {
        val base = kotlin(
            """
            open class Base {
                @GeneratedParametersTest(name = "{arguments}")
                fun baseTest($VALUE) {}
                companion object {
                    fun childTest_filter(value: Int): Boolean = value > 1
                    fun testInAnotherModule_filter(value: Int): Boolean = value > 1
                }
            }
            interface Contract {
                @GeneratedParametersTest(name = "{arguments}")
                fun contractTest($VALUE) {}
                companion object { fun implementationTest_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Base.kt"
        )
        val child = kotlin(
            """
            class Child : Base(), Contract {
                @GeneratedParametersTest(name = "{arguments}")
                fun childTest($VALUE) {}
                @GeneratedParametersTest(name = "{arguments}")
                fun implementationTest($VALUE) {}
            }
            """
        )
        assertNoWarnings(
            listOf(base, child),
            "Child#childTest" to "ran with 2, 3",
            "Child#implementationTest" to "ran with 2, 3",
            "Child#baseTest" to "ran with 1, 2, 3"
        )
    }

    @Test
    fun testAFilterForAnInheritedTestIsUsed() {
        assertNoWarnings(
            """
            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}")
                fun baseTest($VALUE) {}
            }
            class Child : Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun childTest($VALUE) {}
                companion object { fun baseTest_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Child#baseTest" to "ran with 2, 3",
            "Child#childTest" to "ran with 1, 2, 3"
        )
    }

    @Test
    fun testAFilterForANestedTestIsUsed() {
        assertNoWarnings(
            """
            class Outer {
                @GeneratedParametersTest(name = "{arguments}")
                fun outerTest($VALUE) {}
                @Nested inner class Middle {
                    @Nested inner class Inner {
                        @GeneratedParametersTest(name = "{arguments}")
                        fun innerTest($VALUE) {}
                    }
                }
                companion object Rules { internal fun innerTest_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Outer\$Middle\$Inner#innerTest" to "ran with 2, 3",
            "Outer#outerTest" to "ran with 1, 2, 3"
        )
    }

    /** The test says so itself when it runs. */
    @Test
    fun testAFilterThatFailsItsTestIsNotWarnedAbout() {
        assertNoWarnings(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun test($VALUE) {}
                fun test_filter(value: Int): Boolean = value > 1
            }
            """,
            "Sample#test" to "Filter [test_filter] must be static or declared in a companion object, because filtering " +
                "happens before the test instance exists"
        )
    }

    /** A test in another file may be the one meant, and could be filtered by calling the function. */
    @Test
    fun testAFunctionInAFileWithoutATestItFits() {
        assertNoWarnings(
            listOf(
                kotlin("object Rules { fun test_filter(value: Int): Boolean = value > 1 }", "Rules.kt"),
                kotlin(
                    """
                    class Sample {
                        @GeneratedParametersTest(name = "{arguments}")
                        fun test($VALUE) {}
                        companion object { fun test_filter(value: Int): Boolean = Rules.test_filter(value) }
                    }
                    """
                )
            ),
            "Sample#test" to "ran with 2, 3"
        )
    }

    @Test
    fun testARenamedTest() {
        assertIgnored(
            """
            // Neither bold_filter nor old_filters is a mention of the filter.
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Sample#renamed",
            "[old_filter] looks like a filter, but there's no @GeneratedParametersTest named [old] that would use it, so " +
                "it filters nothing. Rename it after the test it filters, such as [renamed_filter], or add " +
                "filters = [\"old_filter\"] to that test.",
            { it.replace("old_filter", "renamed_filter") },
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"old_filter\"]") }
        )
    }

    @Test
    fun testARenamedTestWithAFilterOfItsOwn() {
        assertIgnored(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object Rules {
                    fun renamed_filter(value: Int): Boolean = value < 4
                    internal fun old_filter(value: Int): Boolean = value > 1
                }
            }
            """,
            "Sample#renamed",
            misnamed("old_filter", "old", "renamed_filter_old") + ", or add filters = [\"old_filter\"] to that test.",
            { it.replace("old_filter", "renamed_filter_old") },
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"old_filter\"]") }
        )
    }

    @Test
    fun testARenamedTestWithSeveralFilters() {
        val declarations = """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object {
                    fun old_filter_low(value: Int): Boolean = value > 1
                    fun old_filter_high(value: Int): Boolean = value < 3
                }
            }
            """
        val ignored = processed(listOf(kotlin(declarations)))
        assertThat(ignored.warnings).containsExactly(
            misnamed("old_filter_low", "old", "renamed_filter_low") + ", or add filters = [\"old_filter_low\"] to that test.",
            misnamed("old_filter_high", "old", "renamed_filter_high") + ", or add filters = [\"old_filter_high\"] to that test."
        )
        assertThat(ignored.run("Sample#renamed")).isEqualTo("ran with 1, 2, 3")
        assertNoWarnings(declarations.replace("old_filter", "renamed_filter"), "Sample#renamed" to "ran with 2")
    }

    @Test
    fun testARenamedTestInABaseClass() {
        val base = kotlin(
            """
            abstract class Base<T : Any> {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed(@IntRangeSource(min = 1, max = 3) value: T) {}
            }
            """,
            "Base.kt"
        )
        assertIgnored(
            """
            class Child : Base<Int>() {
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Child#renamed",
            misnamed("old_filter", "old", "renamed_filter") + ".",
            { it.replace("old_filter", "renamed_filter") },
            others = listOf(base)
        )
    }

    @Test
    fun testARenamedTestInANestedClass() {
        assertIgnored(
            """
            class Outer {
                @Nested inner class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun renamed($VALUE) {}
                }
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Outer\$Inner#renamed",
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test.",
            { it.replace("old_filter", "renamed_filter") },
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"old_filter\"]") }
        )
    }

    @Test
    fun testARenamedTestInAJavaClass() {
        assertIgnored(
            """
            class JavaSample {
                @GeneratedParametersTest(name = "{arguments}")
                public void renamed(@IntRangeSource(min = 1, max = 3) int value) {}
                static boolean old_filter(int value) { return value > 1; }
            }
            """,
            "JavaSample#renamed",
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = {\"old_filter\"} to that test.",
            { it.replace("old_filter", "renamed_filter") },
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = {\"old_filter\"}") },
            language = ::java
        )
    }

    /** Only a class in the same package can extend a package-private one, so all of them are in sight. */
    @Test
    fun testAJavaSubclassInThePackageMayHaveTheTestForAFilter() {
        val base = """
            %sclass Base {
                @GeneratedParametersTest(name = "{arguments}")
                public void baseTest(@IntRangeSource(min = 1, max = 3) int value) {}
                static boolean nestedTest_filter(int value) { return value > 1; }
                static boolean old_filter(int value) { return value > 1; }
            }
            """
        val child = """
            %sclass Child extends Base {
                @Nested class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    public void nestedTest(@IntRangeSource(min = 1, max = 3) int value) {}
                }
            }
            """
        fun processedAs(ofBase: String, ofChild: String) =
            processed(listOf(java(base.format(ofBase), "Base.java"), java(child.format(ofChild), "Child.java")))

        val inSight = processedAs("", "final ")
        assertThat(inSight.warnings).containsExactly(
            misnamed("old_filter", "old", "baseTest_filter") + ", or add filters = {\"old_filter\"} to that test."
        )
        assertThat(inSight.run("Child\$Inner#nestedTest")).isEqualTo("ran with 2, 3")
        assertThat(inSight.run("Base#baseTest")).isEqualTo("ran with 1, 2, 3")
        assertThat(processedAs("", "public ").warnings).isEmpty()
        assertThat(processedAs("public ", "").warnings).isEmpty()
    }

    @Test
    fun testAPrivateSubclassMayHaveTheTestForAFilter() {
        val compiled = processed(
            listOf(
                kotlin(
                    """
                    private open class Base {
                        @GeneratedParametersTest(name = "{arguments}")
                        fun baseTest($VALUE) {}
                        companion object {
                            fun childTest_filter(value: Int): Boolean = value > 1
                            fun old_filter(value: Int): Boolean = value > 1
                        }
                    }
                    private class Child : Base() {
                        @GeneratedParametersTest(name = "{arguments}")
                        fun childTest($VALUE) {}
                    }
                    """
                )
            )
        )
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "baseTest_filter") + ", or add filters = [\"old_filter\"] to that test."
        )
        assertThat(compiled.run("Child#childTest")).isEqualTo("ran with 2, 3")
        assertThat(compiled.run("Base#baseTest")).isEqualTo("ran with 1, 2, 3")
    }

    @Test
    fun testAFunctionOutsideTheClassThatIsNotForItsTest() {
        assertNoWarnings(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun filtered($VALUE) {}
                @GeneratedParametersTest(name = "{arguments}")
                fun unfiltered($VALUE) {}
                companion object { fun filtered_filter(value: Int): Boolean = value > 1 }
            }
            object Rules { fun filtered_filter(value: Int): Boolean = value > 2 }
            fun unfiltered_filter(amount: Int): Boolean = amount > 1
            """,
            "Sample#filtered" to "ran with 2, 3",
            "Sample#unfiltered" to "ran with 1, 2, 3"
        )
    }

    @Test
    fun testAFilterOutsideTheClassOfItsTest() {
        val filter = "fun test_filter(value: Int): Boolean = value > 1"
        listOf(filter, "object Rules { $filter }", "class Rules { $filter }", "class Rules { companion object { $filter } }")
            .forEach { declaration ->
                assertIgnored(
                    """
                    class Sample {
                        @GeneratedParametersTest(name = "{arguments}")
                        fun test($VALUE) {}
                    }
                    $declaration
                    """,
                    "Sample#test",
                    misplaced("test", "Sample") + "Move it to the companion object of Sample.",
                    { it.replace(declaration, "").replace(") {}", ") {}\ncompanion object { $filter }") }
                )
            }
    }

    @Test
    fun testAFilterOutsideTheClassesOfANestedTest() {
        val filter = "fun test_filter(value: Int): Boolean = value > 1"
        assertIgnored(
            """
            class Outer {
                @Nested inner class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun test($VALUE) {}
                }
                object Rules { $filter }
            }
            """,
            "Outer\$Inner#test",
            misplaced("test", "Inner") + "Move it to the companion object of Outer.",
            { it.replace("object Rules", "companion object") }
        )
    }

    @Test
    fun testAFilterInTheClassAroundOneNestedWithoutInner() {
        val filter = "companion object { fun test_filter(value: Int): Boolean = value > 1 }"
        assertIgnored(
            """
            class Outer {
                class Separate {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun test($VALUE) {}
                }
                $filter
            }
            """,
            "Outer\$Separate#test",
            misplaced("test", "Separate") + "Move it to the companion object of Separate.",
            { it.replace(filter, "").replace(") {}", ") {}\n$filter") }
        )
    }

    @Test
    fun testAJavaFilterOutsideTheClassOfItsTest() {
        val filter = "static Boolean test_filter(int value) { return value > 1; }"
        assertIgnored(
            """
            class JavaSample {
                static class Rules { $filter }
                @GeneratedParametersTest(name = "{arguments}")
                public void test(@IntRangeSource(min = 1, max = 3) int value) {}
            }
            """,
            "JavaSample#test",
            misplaced("test", "JavaSample") + "Make it a static method of JavaSample.",
            { it.replace("static class Rules { $filter }", filter) },
            language = ::java
        )
    }

    /** The enclosing class keeps its filters of that name for its own test, even one that takes no filters. */
    @Test
    fun testAFilterOfAnEnclosingClassWithATestOfTheSameName() {
        assertIgnored(
            """
            class Outer {
                @Test fun test() {}
                @Nested inner class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun test($VALUE) {}
                }
                companion object { fun test_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Outer\$Inner#test",
            misplaced("test", "Inner") + "Add filters = [\"test_filter\"] to that test.",
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"test_filter\"]") }
        )
    }

    /** Outer's own test keeps the name there, and listing the filter would make Base's other subclasses look for it. */
    @Test
    fun testAMisplacedFilterThatNoAdviceFits() {
        val base = kotlin(
            """
            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}")
                fun test($VALUE) {}
            }
            """,
            "Base.kt"
        )
        listOf("companion object", "object Rules").forEach { holder ->
            val outer = kotlin(
                """
                class Outer {
                    @Test fun test() {}
                    @Nested inner class Inner : Base()
                    $holder { fun test_filter(value: Int): Boolean = value > 1 }
                }
                """
            )
            assertNoWarnings(listOf(base, outer), "Outer\$Inner#test" to "ran with 1, 2, 3")
        }
    }

    /** An object can't have a companion object to move the filter to. */
    @Test
    fun testAFilterOutsideATestObject() {
        assertNoWarnings(
            """
            object Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun test($VALUE) {}
            }
            fun test_filter(value: Int): Boolean = value > 1
            """,
            "Sample#test" to "ran with 1, 2, 3"
        )
    }

    @Test
    fun testABaseClassAnotherProcessorGenerates() {
        val generated = """
            package fixtures

            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource

            abstract class GeneratedBase {
                @GeneratedParametersTest(name = "{arguments}")
                fun inherited($VALUE) {}
            }
        """.trimIndent()
        val child = kotlin(
            """
            class Child : GeneratedBase() {
                @GeneratedParametersTest(name = "{arguments}")
                fun own($VALUE) {}
                companion object {
                    fun inherited_filter(value: Int): Boolean = value > 1
                    fun old_filter(value: Int): Boolean = value > 1
                }
            }
            """
        )
        val compiled = processed(listOf(child), generatorOf("GeneratedBase", generated))
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "own_filter") + ", or add filters = [\"old_filter\"] to that test."
        )
        assertThat(compiled.run("Child#inherited")).isEqualTo("ran with 2, 3")
        assertThat(compiled.run("Child#own")).isEqualTo("ran with 1, 2, 3")
    }

    @Test
    fun testAParameterTypeAnotherProcessorGenerates() {
        val sample = kotlin(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed(size: GeneratedSize) {}
                companion object { fun old_filter(size: GeneratedSize): Boolean = size == GeneratedSize.LARGE }
            }
            """
        )
        val compiled =
            processed(listOf(sample), generatorOf("GeneratedSize", "package fixtures\n\nenum class GeneratedSize { SMALL, LARGE }"))
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test."
        )
        assertThat(compiled.run("Sample#renamed")).isEqualTo("ran with SMALL, LARGE")
    }

    private fun assertNoWarnings(declarations: String, vararg runs: Pair<String, String>) =
        assertNoWarnings(listOf(kotlin(declarations)), *runs)

    private fun assertNoWarnings(sources: List<SourceFile>, vararg runs: Pair<String, String>) {
        val compiled = processed(sources)
        assertThat(compiled.warnings).isEmpty()
        runs.forEach { (test, outcome) -> assertThat(compiled.run(test), test).isEqualTo(outcome) }
    }

    /** The filters of these sources reject 1, so the test only runs with it when its filter is ignored. */
    private fun assertIgnored(
        declarations: String,
        test: String,
        warning: String,
        vararg fixes: (String) -> String,
        others: List<SourceFile> = emptyList(),
        language: (String) -> SourceFile = ::kotlin
    ) {
        val ignored = processed(others + language(declarations))
        assertThat(ignored.warnings).containsExactly(warning)
        assertThat(ignored.run(test)).isEqualTo("ran with 1, 2, 3")
        fixes.forEach { assertNoWarnings(others + language(it(declarations)), test to "ran with 2, 3") }
    }

    private fun ProcessedSources.run(test: String): String {
        val (className, method) = test.split('#')
        return runTest(classLoader.loadClass("fixtures.$className"), method)
    }

    private fun misnamed(filter: String, missing: String, suggested: String) =
        "[$filter] looks like a filter, but there's no @GeneratedParametersTest named [$missing] that would use it, so " +
            "it filters nothing. Rename it after the test it filters, such as [$suggested]"

    private fun misplaced(test: String, testClass: String) =
        "[${test}_filter] looks like a filter for [$test] in $testClass, but filters for that test aren't looked for " +
            "where it's declared, so it filters nothing. "

    private fun kotlin(declarations: String) = kotlin(declarations, "Filters.kt")

    private fun kotlin(declarations: String, file: String) =
        SourceFile.kotlin(file, "package fixtures\n\n$IMPORTS\n" + declarations.trimIndent())

    private fun java(declarations: String) = java(declarations, "JavaSample.java")

    private fun java(declarations: String, file: String) =
        SourceFile.java(file, "package fixtures;\n\n" + IMPORTS.replace("\n", ";\n") + declarations.trimIndent())

    private fun generatorOf(name: String, source: String) = SymbolProcessorProvider { environment ->
        object : SymbolProcessor {
            override fun process(resolver: Resolver): List<KSAnnotated> {
                if (resolver.getNewFiles().any { it.fileName == "Filters.kt" }) {
                    environment.codeGenerator.createNewFile(Dependencies(false), "fixtures", name)
                        .use { it.write(source.toByteArray()) }
                }
                return emptyList()
            }
        }
    }

    private companion object {
        const val VALUE = "@IntRangeSource(min = 1, max = 3) value: Int"

        val IMPORTS = """
            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.StringSource
            import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
            import org.junit.jupiter.api.Nested
            import org.junit.jupiter.api.RepeatedTest
            import org.junit.jupiter.api.Test
            import org.junit.jupiter.api.TestInfo

        """.trimIndent()
    }
}
