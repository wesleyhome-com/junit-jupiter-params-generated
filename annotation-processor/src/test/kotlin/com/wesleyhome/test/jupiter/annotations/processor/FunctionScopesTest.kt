package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Test

/**
 * Looks each function up through both the annotation processor and a real test run. Functions of the
 * same name return different types, so finding another class's than the extension does is an error.
 */
class FunctionScopesTest {

    @Test
    fun testANestedTestClassUsesFunctionsOfTheClassesEnclosingIt() {
        assertRuns(
            """
            class Outer : OuterBase() {
                @Nested inner class Middle {
                    @Nested inner class Inner : InnerBase() {
                        @GeneratedParametersTest(name = "{arguments}")
                        fun test(
                            @ValuesFrom("ofOuter") a: Int,
                            @ValuesFrom("ofOuterBase") b: Int,
                            @ValuesFrom("ofBoth") c: Int
                        ) {}
                    }
                }
                companion object {
                    fun ofOuter(): List<Int> = listOf(1)
                    fun ofBoth(): List<String> = listOf("the enclosing class's")
                }
            }
            open class OuterBase { companion object { fun ofOuterBase(): List<Int> = listOf(2) } }
            open class InnerBase { companion object { fun ofBoth(): List<Int> = listOf(3) } }
            """,
            "Outer\$Middle\$Inner",
            "1, 2, 3"
        )
    }

    @Test
    fun testTheNearestClassWithTheNameIsUsedEvenIfItsFunctionTakesArguments() {
        assertFails(
            """
            class Outer {
                @Nested inner class Inner : InnerBase() {
                    @GeneratedParametersTest fun test(@ValuesFrom("ofBoth") value: Int) {}
                }
                companion object { fun ofBoth(): List<Int> = listOf(1) }
            }
            open class InnerBase { companion object { fun ofBoth(count: Int): List<Int> = List(count) { it } } }
            """,
            "Outer\$Inner",
            "@ValuesFrom(\"ofBoth\") on [value]: [ofBoth] must take no arguments, but takes 1"
        )
    }

    @Test
    fun testAClassNestedWithoutInnerDoesNotUseItsEnclosingClass() {
        assertFails(
            """
            class Outer {
                class Separate {
                    @GeneratedParametersTest fun test(@ValuesFrom("ofOuter") value: Int) {}
                }
                companion object { fun ofOuter(): List<Int> = listOf(1) }
            }
            """,
            "Outer\$Separate",
            "@ValuesFrom(\"ofOuter\") on [value]: no function named [ofOuter] on Separate or its companion object"
        )
    }

    @Test
    fun testAnInstanceFunctionOfAnEnclosingClassIsReported() {
        assertFails(
            """
            class Outer {
                @Nested inner class Inner {
                    @GeneratedParametersTest fun test(@ValuesFrom("ofOuter") value: Int) {}
                }
                fun ofOuter(): List<Int> = listOf(1)
            }
            """,
            "Outer\$Inner",
            "@ValuesFrom(\"ofOuter\") on [value]: [ofOuter] must be static or declared in an object or companion " +
                "object, because values are generated before the test instance exists"
        )
    }

    @Test
    fun testATestClassUsesFunctionsOfItsInterfaces() {
        assertRuns(
            """
            class Implementing : Direct, Base() {
                @GeneratedParametersTest(name = "{arguments}")
                fun test(
                    @ValuesFrom("ofDirect") a: Int,
                    @ValuesFrom("ofIndirect") b: Int,
                    @ValuesFrom("ofBaseInterface") c: Int,
                    @ValuesFrom("ofBaseAndDirect") d: Int,
                    @ValuesFrom("ofDirectAndIndirect") e: Int
                ) {}
            }
            open class Base : OfBase { companion object { fun ofBaseAndDirect(): List<Int> = listOf(4) } }
            interface OfBase { companion object { fun ofBaseInterface(): List<Int> = listOf(3) } }
            interface Direct : Indirect {
                companion object {
                    fun ofDirect(): List<Int> = listOf(1)
                    fun ofBaseAndDirect(): List<String> = listOf("an interface's, though a superclass has one")
                    fun ofDirectAndIndirect(): List<Int> = listOf(5)
                }
            }
            interface Indirect {
                companion object {
                    fun ofIndirect(): List<Int> = listOf(2)
                    fun ofDirectAndIndirect(): List<String> = listOf("a farther interface's")
                }
            }
            """,
            "Implementing",
            "1, 2, 3, 4, 5"
        )
    }

    @Test
    fun testANestedObjectIsNotSearchedUnlessItIsTheCompanion() {
        assertFails(
            """
            class Outer {
                @GeneratedParametersTest fun test(@ValuesFrom("ofNested") value: Int) {}
                object Nested { fun ofNested(): List<Int> = listOf(1) }
            }
            """,
            "Outer",
            "@ValuesFrom(\"ofNested\") on [value]: no function named [ofNested] on Outer or its companion object"
        )
    }

    @Test
    fun testAFunctionEveryClassInheritsIsNotTheTestClassOwn() {
        assertFails(
            """
            class Plain {
                @GeneratedParametersTest fun test(@ValuesFrom("hashCode") value: Int) {}
            }
            """,
            "Plain",
            "@ValuesFrom(\"hashCode\") on [value]: no function named [hashCode] on Plain or its companion object"
        )
    }

    @Test
    fun testASupertypeNamedByATypeAlias() {
        assertRuns(
            """
            class Aliased : BaseAlias(), ContractAlias {
                @GeneratedParametersTest(name = "{arguments}")
                fun test(@ValuesFrom("ofBase") a: Int, @ValuesFrom("ofContract") b: Int) {}
            }
            typealias BaseAlias = Base
            typealias ContractAlias = Contract
            open class Base { companion object { fun ofBase(): List<Int> = listOf(1) } }
            interface Contract { companion object { fun ofContract(): List<Int> = listOf(2) } }
            """,
            "Aliased",
            "1, 2"
        )
    }

    @Test
    fun testAnInnerClassNamedInTheReference() {
        assertRuns(
            """
            class Referring {
                @GeneratedParametersTest(name = "{arguments}")
                fun test(@ValuesFrom("fixtures.Outer.Inner#ofOuter") value: Int) {}
            }
            class Outer {
                inner class Inner
                companion object { fun ofOuter(): List<Int> = listOf(1) }
            }
            """,
            "Referring",
            "1"
        )
    }

    @Test
    fun testAJavaTestClass() {
        val source = SourceFile.java(
            "JavaTests.java",
            """
            package fixtures;

            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest;
            import com.wesleyhome.test.jupiter.annotations.ValuesFrom;
            import java.util.List;
            import org.junit.jupiter.api.Nested;

            public class JavaTests {
                static List<Integer> ofOuter() { return List.of(1); }

                interface Contract {
                    static List<Integer> ofContract() { return List.of(2); }
                }

                @Nested
                class Inner implements Contract {
                    @GeneratedParametersTest(name = "{arguments}")
                    public void test(@ValuesFrom("ofOuter") int a, @ValuesFrom("ofContract") int b) {}
                }

                static class Separate {
                    @GeneratedParametersTest
                    public void test(@ValuesFrom("ofOuter") int separate) {}
                }
            }
            """.trimIndent()
        )
        val message =
            "@ValuesFrom(\"ofOuter\") on [separate]: no function named [ofOuter] on Separate or its companion object"
        assertThat(processorErrors(listOf(source))).containsExactly(message)
        val classes = compiledWithoutProcessor(listOf(source))
        assertThat(runTest(classes.loadClass("fixtures.JavaTests\$Inner"), "test")).isEqualTo("ran with 1, 2")
        assertThat(runTest(classes.loadClass("fixtures.JavaTests\$Separate"), "test")).isEqualTo(message)
    }

    private fun assertRuns(declarations: String, testClass: String, arguments: String) {
        val sources = listOf(kotlin(declarations))
        assertThat(processorErrors(sources)).isEmpty()
        assertThat(runTest(compiledWithoutProcessor(sources).loadClass("fixtures.$testClass"), "test"))
            .isEqualTo("ran with $arguments")
    }

    private fun assertFails(declarations: String, testClass: String, message: String) {
        val sources = listOf(kotlin(declarations))
        assertThat(processorErrors(sources)).containsExactly(message)
        assertThat(runTest(compiledWithoutProcessor(sources).loadClass("fixtures.$testClass"), "test"))
            .isEqualTo(message)
    }

    private fun kotlin(declarations: String) = SourceFile.kotlin(
        "Scopes.kt",
        """
        package fixtures

        import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
        import com.wesleyhome.test.jupiter.annotations.ValuesFrom
        import org.junit.jupiter.api.Nested

        """.trimIndent() + declarations
    )
}
