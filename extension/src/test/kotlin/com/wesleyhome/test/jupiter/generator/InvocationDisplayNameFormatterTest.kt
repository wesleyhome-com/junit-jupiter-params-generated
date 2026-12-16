package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.wesleyhome.test.jupiter.generator.GeneratedParameterLayout.Companion.NO_SLOT
import org.junit.jupiter.api.Test

class InvocationDisplayNameFormatterTest {

    /**
     * Two generated parameters, `left` and `right`. `right` sits at *method* parameter index 2, so
     * something JUnit resolves occupies index 1. That gap is deliberate: it proves `{0}` and `{1}`
     * count generated slots rather than method parameter positions.
     */
    private val layout = layoutOf(intArrayOf(0, NO_SLOT, 1), "left", "right")

    private val values: Array<Any?> = arrayOf(1, "b")

    /** Only names and slots matter for display formatting; types and nullability do not. */
    private fun layoutOf(slotByParameterIndex: IntArray, vararg names: String) =
        GeneratedParameterLayout(
            arrayOf(*names),
            Array(names.size) { Any::class },
            BooleanArray(names.size),
            slotByParameterIndex
        )

    private fun format(
        pattern: String,
        values: Array<Any?> = this.values,
        layout: GeneratedParameterLayout = this.layout
    ) = InvocationDisplayNameFormatter
        .compile(pattern, "someTest(int, String)", layout)
        .format(7, values)

    @Test
    fun testDefaultPattern() {
        assertThat(format("[{index}] {argumentsWithNames}")).isEqualTo("[7] left=1, right=b")
    }

    @Test
    fun testArgumentsWithoutNames() {
        assertThat(format("[{index}] {arguments}")).isEqualTo("[7] 1, b")
    }

    @Test
    fun testMethodDisplayName() {
        assertThat(format("{displayName} #{index}")).isEqualTo("someTest(int, String) #7")
    }

    @Test
    fun testPositionalPlaceholdersCountGeneratedArgumentsNotParameters() {
        assertThat(format("{0} then {1}")).isEqualTo("1 then b")
    }

    @Test
    fun testUnknownPlaceholderIsLeftAlone() {
        assertThat(format("[{index}] {nope} {9}")).isEqualTo("[7] {nope} {9}")
    }

    @Test
    fun testPlaceholderJustPastTheLastSlotIsLeftAlone() {
        assertThat(format("{1} {2} {-1}")).isEqualTo("b {2} {-1}")
    }

    @Test
    fun testNullValueIsRendered() {
        val single = layoutOf(intArrayOf(0), "value")
        assertThat(format("[{index}] {argumentsWithNames}", arrayOf(null), single))
            .isEqualTo("[7] value=null")
    }

    @Test
    fun testArrayValueIsRenderedByContent() {
        val single = layoutOf(intArrayOf(0), "value")
        assertThat(format("[{index}] {arguments}", arrayOf(arrayOf(1, 2)), single))
            .isEqualTo("[7] [1, 2]")
    }

    /** As `@ParameterizedTest` shows them; an identity hash such as `[I@642614b7` changed every run. */
    @Test
    fun testPrimitiveArraysAreRenderedByContent() {
        val eight = layoutOf(IntArray(8) { it }, "i", "l", "b", "s", "c", "z", "f", "d")
        val arrays: Array<Any?> = arrayOf(
            intArrayOf(1, 2),
            longArrayOf(3),
            byteArrayOf(4),
            shortArrayOf(5),
            charArrayOf('a', 'b'),
            booleanArrayOf(true),
            floatArrayOf(1.5f),
            doubleArrayOf(2.5)
        )
        assertThat(format("{arguments}", arrays, eight))
            .isEqualTo("[1, 2], [3], [4], [5], [a, b], [true], [1.5], [2.5]")
    }

    @Test
    fun testNestedArraysAreRenderedByContent() {
        val single = layoutOf(intArrayOf(0), "value")
        assertThat(format("{0}", arrayOf(arrayOf<Any>(intArrayOf(1), arrayOf("a"))), single)).isEqualTo("[[1], [a]]")
    }

    @Test
    fun testAThrowingToStringFallsBackToTheClassAndIdentityHash() {
        val single = layoutOf(intArrayOf(0), "value")
        val exploding = Exploding()
        assertThat(format("{0}", arrayOf(exploding), single))
            .isEqualTo("${Exploding::class.java.name}@${Integer.toHexString(System.identityHashCode(exploding))}")
    }

    private class Exploding {
        override fun toString(): String = throw IllegalStateException("toString exploded")
    }

    @Test
    fun testNoGeneratedArgumentsLeavesNoTrailingSeparator() {
        val none = layoutOf(IntArray(0))
        assertThat(format("[{index}] {argumentsWithNames}", emptyArray(), none)).isEqualTo("[7]")
    }

    @Test
    fun testANameThatComesOutBlankFallsBackToTheIndex() {
        assertThat(format("{1}", arrayOf(1, ""))).isEqualTo("[7]")
        assertThat(format("{1} ", arrayOf(1, "\t"))).isEqualTo("[7]")
    }

    @Test
    fun testOnlyTrailingWhitespaceIsTrimmed() {
        assertThat(format(" {1}", arrayOf(1, "x "))).isEqualTo(" x")
    }
}
