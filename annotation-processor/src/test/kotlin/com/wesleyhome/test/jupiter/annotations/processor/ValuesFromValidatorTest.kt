package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import com.tschuchort.compiletesting.SourceFile
import org.junit.jupiter.api.Test

/** Compiles real sources through the processor, so these are the errors a build reports. */
class ValuesFromValidatorTest {

    @Test
    fun testCompanionFunctionReturningTheParameterTypeCompiles() {
        assertThat(errorsFor("@ValuesFrom(\"points\") point: Point")).isEmpty()
    }

    @Test
    fun testSequenceArrayAndPrimitiveArrayCompile() {
        assertThat(errorsFor("@ValuesFrom(\"pointSequence\") point: Point")).isEmpty()
        assertThat(errorsFor("@ValuesFrom(\"pointArray\") point: Point")).isEmpty()
        assertThat(errorsFor("@ValuesFrom(\"longs\") value: Long")).isEmpty()
    }

    @Test
    fun testValueClassElementsCompile() {
        assertThat(errorsFor("@ValuesFrom(\"amounts\") amount: Money")).isEmpty()
    }

    @Test
    fun testFullyQualifiedObjectFunctionCompiles() {
        assertThat(errorsFor("@ValuesFrom(\"fixtures.SharedPoints#points\") point: Point")).isEmpty()
    }

    @Test
    fun testFullyQualifiedTopLevelFunctionCompiles() {
        assertThat(errorsFor("@ValuesFrom(\"fixtures.SampleKt#topLevelPoints\") point: Point")).isEmpty()
    }

    @Test
    fun testNullableElementsIntoAWithNullParameterCompile() {
        assertThat(errorsFor("@ValuesFrom(\"pointsAndNull\") @WithNull point: Point?")).isEmpty()
    }

    @Test
    fun testNullableElementsIntoAJavaParameterNeedWithNull() {
        fun errorsFor(annotations: String) = processorErrors(
            listOf(
                SourceFile.kotlin(
                    "Names.kt",
                    """
                    package fixtures

                    object Names { @JvmStatic fun orNull(): List<String?> = listOf(null) }
                    """
                ),
                SourceFile.java(
                    "JavaSample.java",
                    """
                    package fixtures;

                    import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest;
                    import com.wesleyhome.test.jupiter.annotations.ValuesFrom;
                    import com.wesleyhome.test.jupiter.annotations.WithNull;

                    class JavaSample {
                        @GeneratedParametersTest
                        void test($annotations String name) {}
                    }
                    """
                )
            )
        )
        assertThat(errorsFor("@ValuesFrom(\"fixtures.Names#orNull\") @WithNull")).isEmpty()
        assertThat(errorsFor("@ValuesFrom(\"fixtures.Names#orNull\")")).containsExactly(
            "@ValuesFrom(\"fixtures.Names#orNull\") on [name]: [orNull] may return null, but [name] is not nullable. " +
                "Declare it nullable or annotate it @WithNull"
        )
    }

    @Test
    fun testEveryPrimitiveArrayIsCheckedByItsElementType() {
        val types = listOf("Boolean", "Byte", "Char", "Short", "Int", "Long", "Float", "Double")
        fun functionOf(type: String) = "fixtures.Arrays#of$type"
        val tests = types.map { "@GeneratedParametersTest fun test$it(@ValuesFrom(\"${functionOf(it)}\") name: String) {}" }
        val source = """
            package fixtures

            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.ValuesFrom

            object Arrays {
                ${types.joinToString("\n") { "fun of$it() = ${it}Array(1)" }}
            }

            class Sample {
                ${tests.joinToString("\n")}
            }
        """
        assertThat(processorErrors(source)).containsExactlyInAnyOrder(
            *types.map {
                "@ValuesFrom(\"${functionOf(it)}\") on [name]: [of$it] returns $it values, but [name] is String"
            }.toTypedArray()
        )
    }

    @Test
    fun testAnAnonymousClassIsNamedByItsSupertype() {
        assertThat(errorsFor("@ValuesFrom(\"runnables\") point: Point")).containsExactly(
            "@ValuesFrom(\"runnables\") on [point]: [runnables] returns anonymous Runnable values, but [point] is Point"
        )
        assertThat(errorsFor("@ValuesFrom(\"runnableArrays\") point: Point")).containsExactly(
            "@ValuesFrom(\"runnableArrays\") on [point]: [runnableArrays] returns Array<anonymous Runnable> values, " +
                "but [point] is Point"
        )
        assertThat(errorsFor("@ValuesFrom(\"runnable\") point: Point")).containsExactly(
            "@ValuesFrom(\"runnable\") on [point]: [runnable] must return an Iterable, Sequence or array, " +
                "but returns anonymous Runnable"
        )
        assertThat(errorsFor("@ValuesFrom(\"thread\") point: Point")).containsExactly(
            "@ValuesFrom(\"thread\") on [point]: [thread] must return an Iterable, Sequence or array, " +
                "but returns anonymous Thread"
        )
        assertThat(errorsFor("@ValuesFrom(\"exception\") point: Point")).containsExactly(
            "@ValuesFrom(\"exception\") on [point]: [exception] must return an Iterable, Sequence or array, " +
                "but returns anonymous Exception"
        )
        assertThat(errorsFor("@ValuesFrom(\"plainObject\") point: Point")).containsExactly(
            "@ValuesFrom(\"plainObject\") on [point]: [plainObject] must return an Iterable, Sequence or array, " +
                "but returns anonymous Any"
        )
    }

    @Test
    fun testGenericFunctionIsLeftToTheRuntimeCheck() {
        assertThat(errorsFor("@ValuesFrom(\"anything\") point: Point")).isEmpty()
    }

    @Test
    fun testMissingFunction() {
        assertThat(errorsFor("@ValuesFrom(\"nope\") point: Point")).containsExactly(
            "@ValuesFrom(\"nope\") on [point]: no function named [nope] on Sample or its companion object"
        )
    }

    @Test
    fun testInstanceFunction() {
        assertThat(errorsFor("@ValuesFrom(\"instancePoints\") point: Point")).containsExactly(
            "@ValuesFrom(\"instancePoints\") on [point]: [instancePoints] must be static or declared in an object " +
                "or companion object, because values are generated before the test instance exists"
        )
    }

    @Test
    fun testFunctionTakingArguments() {
        assertThat(errorsFor("@ValuesFrom(\"pointsFor\") point: Point")).containsExactly(
            "@ValuesFrom(\"pointsFor\") on [point]: [pointsFor] must take no arguments, but takes 1"
        )
    }

    @Test
    fun testFunctionReturningASingleValue() {
        assertThat(errorsFor("@ValuesFrom(\"onePoint\") point: Point")).containsExactly(
            "@ValuesFrom(\"onePoint\") on [point]: [onePoint] must return an Iterable, Sequence or array, but returns Point"
        )
    }

    @Test
    fun testFunctionReturningTheWrongElementType() {
        assertThat(errorsFor("@ValuesFrom(\"names\") point: Point")).containsExactly(
            "@ValuesFrom(\"names\") on [point]: [names] returns String values, but [point] is Point"
        )
    }

    @Test
    fun testUnderlyingTypeIsNotAValueClass() {
        assertThat(errorsFor("@ValuesFrom(\"longs\") amount: Money")).containsExactly(
            "@ValuesFrom(\"longs\") on [amount]: [longs] returns Long values, but [amount] is Money"
        )
    }

    @Test
    fun testNullableElementsIntoANonNullParameter() {
        assertThat(errorsFor("@ValuesFrom(\"pointsAndNull\") point: Point")).containsExactly(
            "@ValuesFrom(\"pointsAndNull\") on [point]: [pointsAndNull] may return null, but [point] is not " +
                "nullable. Declare it nullable or annotate it @WithNull"
        )
    }

    @Test
    fun testMalformedReference() {
        assertThat(errorsFor("@ValuesFrom(\"a#b#c\") point: Point")).containsExactly(
            "@ValuesFrom(\"a#b#c\") on [point]: expected a function name, or a class and a function as " +
                "\"com.example.Fixtures#values\""
        )
    }

    @Test
    fun testMissingClass() {
        assertThat(errorsFor("@ValuesFrom(\"fixtures.Missing#points\") point: Point")).containsExactly(
            "@ValuesFrom(\"fixtures.Missing#points\") on [point]: no class named [fixtures.Missing]"
        )
    }

    @Test
    fun testATestOutsideAClassHasNoFunctionsOfItsOwn() {
        val source = """
            package fixtures

            import com.wesleyhome.test.jupiter.annotations.ValuesFrom

            fun ints(): List<Int> = listOf(1)

            fun test(@ValuesFrom("ints") value: Int) {}
        """.trimIndent()
        assertThat(processorErrors(source)).containsExactly(
            "@ValuesFrom(\"ints\") on [value]: no function named [ints] on the test class or its companion object"
        )
    }

    /** The extension calls the overload that takes no arguments, whichever is declared first. */
    @Test
    fun testTheOverloadTakingNoArgumentsIsChecked() {
        val source = """
            package fixtures

            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.ValuesFrom

            fun topInts(count: Int): List<Int> = List(count) { it }
            fun topInts(): List<Int> = listOf(1)

            class Sample {
                @GeneratedParametersTest
                fun test(
                    @ValuesFrom("ints") a: Int,
                    @ValuesFrom("fixtures.SampleKt#topInts") b: Int,
                    @ValuesFrom("counted") c: Int,
                    @ValuesFrom("received") d: Int
                ) {}

                companion object {
                    fun ints(count: Int): List<Int> = List(count) { it }
                    fun ints(): List<Int> = listOf(1)
                    fun counted(count: Int, start: Int): List<Int> = List(count) { start + it }
                    fun counted(count: Int): List<Int> = List(count) { it }
                    fun received(count: Int, start: Int): List<Int> = List(count) { start + it }
                    fun Int.received(): List<Int> = listOf(this)
                }
            }
        """.trimIndent()
        assertThat(processorErrors(source)).containsExactly(
            "@ValuesFrom(\"counted\") on [c]: [counted] must take no arguments, but takes 1",
            "@ValuesFrom(\"received\") on [d]: [received] must take no arguments, but takes 1"
        )
    }

    @Test
    fun testFunctionInheritedFromABaseClassCompiles() {
        val source = """
            package fixtures

            import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
            import com.wesleyhome.test.jupiter.annotations.ValuesFrom

            data class Point(val x: Int, val y: Int)

            open class Base {
                companion object {
                    fun inherited(): List<Point> = listOf(Point(0, 0))
                }
            }

            class Sample : Base() {
                @GeneratedParametersTest
                fun test(@ValuesFrom("inherited") point: Point) {}
            }
        """.trimIndent()
        assertThat(processorErrors(source)).isEmpty()
    }

    private fun errorsFor(parameter: String): List<String> = processorErrors(sample(parameter))

    private fun sample(parameter: String) = """
        package fixtures

        import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
        import com.wesleyhome.test.jupiter.annotations.ValuesFrom
        import com.wesleyhome.test.jupiter.annotations.WithNull

        data class Point(val x: Int, val y: Int)

        @JvmInline
        value class Money(val cents: Long)

        object SharedPoints {
            fun points(): List<Point> = listOf(Point(0, 0))
        }

        fun topLevelPoints(): List<Point> = listOf(Point(0, 0))

        class Sample {
            @GeneratedParametersTest
            fun test($parameter) {}

            fun instancePoints(): List<Point> = listOf(Point(0, 0))

            companion object {
                @JvmStatic fun points(): List<Point> = listOf(Point(0, 0))
                fun pointSequence(): Sequence<Point> = sequenceOf(Point(0, 0))
                fun pointArray(): Array<Point> = arrayOf(Point(0, 0))
                fun longs(): LongArray = longArrayOf(1)
                fun amounts(): List<Money> = listOf(Money(1))
                fun pointsAndNull(): List<Point?> = listOf(null)
                fun pointsFor(count: Int): List<Point> = List(count) { Point(0, 0) }
                fun onePoint(): Point = Point(0, 0)
                fun names(): List<String> = listOf("origin")
                fun <T> anything(): List<T> = emptyList()
                private fun runnable() = object : Runnable { override fun run() = Unit }
                private fun thread() = object : java.io.Serializable, Thread() {}
                private fun exception() = object : java.io.Serializable, Exception() {}
                private fun plainObject() = object {}
                private fun runnables() = listOf(runnable())
                private fun runnableArrays() = listOf(arrayOf(runnable()))
            }
        }
    """.trimIndent()
}
