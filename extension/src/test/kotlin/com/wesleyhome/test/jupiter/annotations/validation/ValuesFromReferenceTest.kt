package com.wesleyhome.test.jupiter.annotations.validation

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test

class ValuesFromReferenceTest {

    /** A class of that name in a package is found before a nested class, as it was before nested ones were. */
    @Test
    fun testAClassIsLookedForAsWrittenBeforeAsANestedClass() {
        assertThat(classNamesTried("com.example.Outer.Nested#values")).containsExactly(
            "com.example.Outer.Nested", "com.example.Outer\$Nested", "com.example\$Outer\$Nested", "com\$example\$Outer\$Nested"
        )
        assertThat(classNamesTried("example.Outer\$Nested#values"))
            .containsExactly("example.Outer\$Nested", "example\$Outer\$Nested")
        assertThat(classNamesTried("values")).isEmpty()
    }

    @Test
    fun testANameIsLookedForAsWrittenBeforeWithoutItsSpaces() {
        assertThat(classNamesTried(" Owner #values")).containsExactly(" Owner ", "Owner")
        assertThat(functionNamesTried("Owner# values ")).containsExactly(" values ", "values")
        assertThat(functionNamesTried("values")).containsExactly("values")
    }

    @Test
    fun testTheFirstNameFoundIsTheOneUsed() {
        val reference = parse("example.Outer.Nested # values")!!
        assertThat(reference.findClass { it }).isEqualTo("example.Outer.Nested ")
        assertThat(reference.findClass { name -> name.takeIf { '$' in it && ' ' !in it } }).isEqualTo("example.Outer\$Nested")
        assertThat(reference.findFunction { it }).isEqualTo(" values")
        assertThat(reference.findFunction { name -> name.takeIf { ' ' !in it } }).isEqualTo("values")
    }

    @Test
    fun testABlankPartIsMalformed() {
        for (malformed in listOf("", " ", "#", "Owner#", "Owner# ", "#values", " #values", "a#b#c")) {
            assertThat(parse(malformed), malformed).isNull()
        }
    }

    private fun parse(reference: String) = ValuesFromReference.parse(reference, "value")

    private fun classNamesTried(reference: String): List<String> = buildList {
        parse(reference)!!.findClass<Unit> { add(it); null }
    }

    private fun functionNamesTried(reference: String): List<String> = buildList {
        parse(reference)!!.findFunction<Unit> { add(it); null }
    }
}
