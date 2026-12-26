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
                    fun is_filter_enabled(): Boolean = true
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

            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}", filters = [SHARED])
                fun plain($VALUE) {}
                @GeneratedParametersTest(name = "{arguments}", filters = ["compiled"])
                fun byCompiledName($VALUE) {}
            }
            """,
            "Base.kt"
        )
        val child = kotlin(
            """
            class Child : Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun own($VALUE) {}

                companion object {
                    fun shared_filter(value: Int): Boolean = value > 1
                    @JvmName("compiled") fun declared_filter(value: Int): Boolean = value > 2
                }
            }
            """
        )
        assertNoWarnings(
            listOf(base, child),
            "Child#own" to "ran with 1, 2, 3",
            "Child#plain" to "ran with 2, 3",
            "Child#byCompiledName" to "ran with 3"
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
        val child = java(
            """
            class JavaSample extends Base {
                @GeneratedParametersTest(name = "{arguments}")
                public void own(@IntRangeSource(min = 1, max = 3) int value) {}
                static boolean shared_filter(int value) { return value > 1; }
            }
            """
        )
        assertNoWarnings(listOf(base, child), "JavaSample#test" to "ran with 2, 3", "JavaSample#own" to "ran with 1, 2, 3")
    }

    @Test
    fun testAListOfNothingButAConstantThatKspCannotEvaluate() {
        val base = kotlin(
            """
            const val TRIMMED = " trimmed_filter ".trim()

            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}", filters = [TRIMMED])
                fun test($VALUE) {}
            }
            """,
            "Base.kt"
        )
        val child = kotlin(
            """
            class Child : Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun own($VALUE) {}
                companion object { fun trimmed_filter(value: Int): Boolean = value > 1 }
            }
            """
        )
        assertNoWarnings(listOf(base, child), "Child#test" to "ran with 2, 3", "Child#own" to "ran with 1, 2, 3")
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
            abstract class Base {
                @GeneratedParametersTest(name = "{arguments}")
                fun baseTest($VALUE) {}
                companion object {
                    fun childTest_filter(value: Int): Boolean = value > 1
                    fun testInAnotherModule_filter(value: Int): Boolean = value > 1
                }
            }
            sealed class SealedBase {
                @GeneratedParametersTest(name = "{arguments}")
                fun sealedTest($VALUE) {}
                companion object { fun testNowhere_filter(value: Int): Boolean = value > 1 }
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

    /**
     * Kotlin compiles the interface's function into the companion object too, which is where the test run
     * finds it. It doesn't record the parameter's name there without `javaParameters`.
     */
    @Test
    fun testAFilterThatACompanionGetsFromAnInterface() {
        val sample = kotlin(
            """
            private interface Rules { fun test_filter(value: Int): Boolean = value > 1 }

            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun test($VALUE) {}
                companion object : Rules
            }
            """
        )
        val compiled = processed(listOf(sample), parameterNames = true)
        assertThat(compiled.warnings).isEmpty()
        assertThat(compiled.run("Sample#test")).isEqualTo("ran with 2, 3")
    }

    /** KSP doesn't show calls, so nothing in the first file tells these helpers from unused filters. */
    @Test
    fun testAFunctionThatAnotherFileCallsIsNotAFilter() {
        val helpers = """
            fun test_filter(value: Int): Boolean = value > 1
            object Rules { fun test_filter(value: Int): Boolean = value > 1 }

            class Outer {
                @Nested inner class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun test($VALUE) {}
                }
                class Separate {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun separate($VALUE) {}
                }
                companion object {
                    fun helper_filter(value: Int): Boolean = value > 1
                    fun separate_filter(value: Int): Boolean = value > 1
                }
            }
            """
        val caller = """
            class Caller {
                @GeneratedParametersTest(name = "{arguments}")
                fun test($VALUE) {}
                companion object {
                    fun test_filter(value: Int): Boolean = fixtures.test_filter(value) && Rules.test_filter(value) &&
                        Outer.helper_filter(value) && Outer.separate_filter(value)
                }
            }
            """
        assertNoWarnings(
            listOf(kotlin(helpers), kotlin(caller, "Caller.kt")),
            "Caller#test" to "ran with 2, 3",
            "Outer\$Inner#test" to "ran with 1, 2, 3",
            "Outer\$Separate#separate" to "ran with 1, 2, 3"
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
    fun testARenamedTestWithANamedRule() {
        assertIgnored(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object { @JvmStatic fun old_filter_low(value: Int): Boolean = value > 1 }
            }
            """,
            "Sample#renamed",
            misnamed("old_filter_low", "old", "renamed_filter_low") + ", or add filters = [\"old_filter_low\"] to that test.",
            { it.replace("old_filter", "renamed_filter") },
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"old_filter_low\"]") }
        )
    }

    @Test
    fun testARenamedTestThatListsAnotherFilter() {
        assertIgnored(
            """
            class Sample {
                @GeneratedParametersTest(name = "{arguments}", filters = ["shared_filter"])
                fun renamed($VALUE) {}
                companion object {
                    fun shared_filter(value: Int): Boolean = value < 4
                    fun old_filter(value: Int): Boolean = value > 1
                }
            }
            """,
            "Sample#renamed",
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test.",
            { it.replace("old_filter", "renamed_filter") },
            { it.replace("[\"shared_filter\"]", "[\"shared_filter\", \"old_filter\"]") }
        )
    }

    @Test
    fun testARenamedTestInAnOpenClass() {
        val base = kotlin(
            """
            open class Base {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object {
                    fun childTest_filter(value: Int): Boolean = value > 1
                    fun old_filter(value: Int): Boolean = value > 1
                }
            }
            """,
            "Base.kt",
            inPackage = "shared"
        )
        val child = kotlin(
            """
            class Child : shared.Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun childTest($VALUE) {}
            }
            """
        )
        val compiled = processed(listOf(base, child))
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test."
        )
        assertThat(compiled.run("Child#childTest")).isEqualTo("ran with 2, 3")
        assertThat(compiled.run("Child#renamed")).isEqualTo("ran with 1, 2, 3")
    }

    @Test
    fun testARenamedTestInAPublicJavaClass() {
        val base = """
            public class Base {
                @GeneratedParametersTest(name = "{arguments}")
                public void renamed(@IntRangeSource(min = 1, max = 3) int value) {}
                static boolean nestedTest_filter(int value) { return value > 1; }
                static boolean old_filter(int value) { return value > 1; }
            }
            """
        val child = """
            public class Child extends Base {
                @Nested class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    public void nestedTest(@IntRangeSource(min = 1, max = 3) int value) {}
                }
            }
            """
        val compiled = processed(listOf(java(base, "Base.java"), java(child, "Child.java")))
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = {\"old_filter\"} to that test."
        )
        assertThat(compiled.run("Child\$Inner#nestedTest")).isEqualTo("ran with 2, 3")
        assertThat(compiled.run("Base#renamed")).isEqualTo("ran with 1, 2, 3")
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
                @GeneratedParametersTest
                fun own(@StringSource(["a"]) text: String) {}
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
                @GeneratedParametersTest
                fun outerTest(@StringSource(["a"]) text: String) {}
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

    @Test
    fun testAFilterForATestThatLooksElsewhere() {
        val filter = "companion object { fun test_filter(value: Int): Boolean = value > 1 }"
        val declarations = """
            class Outer {
                @GeneratedParametersTest
                fun outerTest(@StringSource(["a"]) text: String) {}
                class Separate {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun test($VALUE) {}
                }
                $filter
            }
            """
        assertIgnored(
            declarations,
            "Outer\$Separate#test",
            "[test_filter] looks like a filter, but there's no @GeneratedParametersTest named [test] that would use it, " +
                "so it filters nothing. [test] in Separate doesn't look for filters in Outer.",
            { it.replace(filter, "").replace("fun test($VALUE) {}", "fun test($VALUE) {}\n$filter") }
        )
    }

    /** The enclosing class keeps its filters of that name for its own test, even one that takes no filters. */
    @Test
    fun testAFilterOfAnEnclosingClassWithATestOfTheSameName() {
        assertIgnored(
            """
            class Outer {
                @GeneratedParametersTest
                fun outerTest(@StringSource(["a"]) text: String) {}
                @Test fun test() {}
                @Nested inner class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun test($VALUE) {}
                }
                companion object { fun test_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Outer\$Inner#test",
            "[test_filter] looks like a filter, but there's no @GeneratedParametersTest named [test] that would use it, " +
                "so it filters nothing. [test] in Inner doesn't look for filters in Outer.",
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"test_filter\"]") }
        )
    }

    /** Outer keeps the name for its own test, so the filter wouldn't apply to Inner's under that name either. */
    @Test
    fun testAFilterThatRenamingCannotHelp() {
        assertNoWarnings(
            """
            class Outer {
                @GeneratedParametersTest
                fun outerTest(@StringSource(["a"]) text: String) {}
                @Test fun renamed() {}
                @Nested inner class Inner {
                    @GeneratedParametersTest(name = "{arguments}")
                    fun renamed($VALUE) {}
                }
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Outer\$Inner#renamed" to "ran with 1, 2, 3"
        )
    }

    @Test
    fun testAFilterHiddenByOneOfTheSameName() {
        val sample = kotlin(
            """
            open class Base {
                @GeneratedParametersTest
                fun baseTest(@StringSource(["a"]) text: String) {}
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            class Child : Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object { fun old_filter(value: Int): Boolean = value > 2 }
            }
            """
        )
        val compiled = processed(listOf(sample))
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test."
        )
        assertThat(compiled.run("Child#renamed")).isEqualTo("ran with 1, 2, 3")
    }

    @Test
    fun testAFilterInheritedByAClassWithAnotherCompanion() {
        assertIgnored(
            """
            open class Base {
                @GeneratedParametersTest
                fun baseTest(@StringSource(["a"]) text: String) {}
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            class Child : Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object { fun helper(): Int = 1 }
            }
            """,
            "Child#renamed",
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test.",
            { it.replace("old_filter", "renamed_filter") },
            { it.replace("\"{arguments}\"", "\"{arguments}\", filters = [\"old_filter\"]") }
        )
    }

    /** The lists are in a file of their own, because a name in the filter's own file would count as a use of it. */
    @Test
    fun testAFilterOfTheSameNameListedByUnrelatedTests() {
        val base = kotlin(
            """
            open class Base {
                @GeneratedParametersTest(name = "{arguments}")
                fun renamed($VALUE) {}
                companion object { fun old_filter(value: Int): Boolean = value > 1 }
            }
            """,
            "Base.kt"
        )
        val unrelated = kotlin(
            """
            class Other {
                @GeneratedParametersTest(name = "{arguments}", filters = ["old_filter"])
                fun other($VALUE) {}
                companion object { fun old_filter(value: Int): Boolean = value > 2 }
            }
            class Child : Base() {
                class Separate {
                    @GeneratedParametersTest(name = "{arguments}", filters = ["old_filter"])
                    fun separate($VALUE) {}
                    companion object { fun old_filter(value: Int): Boolean = value > 2 }
                }
            }
            """
        )
        val compiled = processed(listOf(base, unrelated))
        assertThat(compiled.warnings).containsExactly(
            misnamed("old_filter", "old", "renamed_filter") + ", or add filters = [\"old_filter\"] to that test."
        )
        assertThat(compiled.run("Base#renamed")).isEqualTo("ran with 1, 2, 3")
        assertThat(compiled.run("Other#other")).isEqualTo("ran with 3")
        assertThat(compiled.run("Child\$Separate#separate")).isEqualTo("ran with 3")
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

    private fun kotlin(declarations: String) = kotlin(declarations, "Filters.kt")

    private fun kotlin(declarations: String, file: String, inPackage: String = "fixtures") =
        SourceFile.kotlin(file, "package $inPackage\n\n$IMPORTS\n" + declarations.trimIndent())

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
