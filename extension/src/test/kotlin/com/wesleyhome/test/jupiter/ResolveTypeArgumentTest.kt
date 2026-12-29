package com.wesleyhome.test.jupiter

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import org.junit.jupiter.api.Test
import kotlin.reflect.KClass

/** The failures only a wrong call gives. `CustomProviderShapesTest` has the ones a provider can cause. */
class ResolveTypeArgumentTest {

    @Test
    fun testTheArgumentAtTheIndexIsResolved() {
        assertThat(typeArgumentOf(StringToInt(), 0)).isEqualTo(String::class)
        assertThat(typeArgumentOf(StringToInt(), 1)).isEqualTo(Int::class)
    }

    @Test
    fun testAnArrayOfAGenericTypeIsResolved() {
        assertThat(typeArgumentOf(ListsToNestedLists(), 0)).isEqualTo(emptyArray<List<String>>()::class)
        assertThat(typeArgumentOf(ListsToNestedLists(), 1)).isEqualTo(emptyArray<Array<List<String>>>()::class)
    }

    @Test
    fun testAnArrayOfATypeParameterIsResolvedToWhatASubclassBinds() {
        assertThat(typeArgumentOf(StringArrays(), 0)).isEqualTo(Array<String>::class)
        assertThat(typeArgumentOf(StringArrays(), 1)).isEqualTo(Array<Array<String>>::class)
    }

    @Test
    fun testAnArrayOfAnUnboundTypeParameterNamesIt() {
        assertFailure { typeArgumentOf(Arrays<Int>(), 0) }
            .isInstanceOf(IllegalStateException::class)
            .hasMessage("Unable to resolve [E] to a class")
    }

    @Test
    fun testAnObjectOfAnotherTypeIsNamed() {
        assertFailure { typeArgumentOf("text", 0) }
            .isInstanceOf(IllegalStateException::class)
            .hasMessage("java.lang.String does not extend ${Conversion::class.java.name}")
    }

    @Test
    fun testAnIndexPastTheLastTypeParameterIsNamed() {
        assertFailure { typeArgumentOf(StringToInt(), 2) }
            .isInstanceOf(IllegalStateException::class)
            .hasMessage("${Conversion::class.java.name} does not declare a type parameter at index 2")
    }

    private fun typeArgumentOf(instance: Any, index: Int): KClass<Any> =
        instance.resolveTypeArgument(Conversion::class.java, index)

    abstract class Conversion<A, B>

    class StringToInt : Conversion<String, Int>()

    class ListsToNestedLists : Conversion<Array<List<String>>, Array<Array<List<String>>>>()

    open class Arrays<E> : Conversion<Array<E>, Array<Array<E>>>()

    open class MoreArrays<F> : Arrays<F>()

    class StringArrays : MoreArrays<String>()
}
