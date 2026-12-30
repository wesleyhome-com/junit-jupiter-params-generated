package com.wesleyhome.test.jupiter.provider

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.wesleyhome.test.jupiter.InvalidValuesFromException
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import org.junit.jupiter.api.Test
import kotlin.reflect.typeOf

/**
 * A file system that ignores letter case can find another class's file for a name. These tests find one
 * by their own class loader, so they check that on every system.
 */
class ValuesFromClassLoadingTest {

    @Test
    fun testAClassNamedInTheWrongLetterCaseIsMissing() {
        val reference = "$PACKAGE.Shelf.dates#ints"
        assertFailure { valuesFrom(reference, "$PACKAGE.Shelf\$dates" to Shelf.Dates::class.java) }
            .isInstanceOf(InvalidValuesFromException::class)
            .hasMessage("@ValuesFrom(\"$reference\") on [value]: no class named [$PACKAGE.Shelf.dates]")
    }

    @Test
    fun testAnotherClassFoundForTheNameDoesNotHideANestedClass() {
        assertThat(valuesFrom("$PACKAGE.Shelf.Dates#ints", "$PACKAGE.Shelf.Dates" to Unrelated::class.java))
            .isEqualTo(listOf(1))
    }

    @Test
    fun testAClassWhoseSuperclassIsMissingIsNotReportedAsMissingItself() {
        assertFailure { valuesFrom("$PACKAGE.Derived#ints", DERIVED, "$PACKAGE.DerivedBase" to null) }
            .isInstanceOf(NoClassDefFoundError::class)
            .hasMessage(internalName("DerivedBase"))
    }

    @Test
    fun testAClassWhoseSuperclassHasTheWrongNameIsNotReportedAsMissingItself() {
        assertFailure { valuesFrom("$PACKAGE.Derived#ints", DERIVED, "$PACKAGE.DerivedBase" to Unrelated::class.java) }
            .isInstanceOf(NoClassDefFoundError::class)
            .hasMessage("${internalName("DerivedBase")} (wrong name: ${internalName("Unrelated")})")
    }

    private fun valuesFrom(reference: String, vararg classFiles: Pair<String, Class<*>?>): List<Any?> {
        val testClass = ClassFiles(mapOf(*classFiles, Shelf::class.java.name to Shelf::class.java)).loadClass(Shelf::class.java.name)
        val parameter = TestParameter("value", Int::class, annotations = listOf(ValuesFrom(reference)))
        return ValuesFromDataProvider().valuesFor(parameter, lazyOf(typeOf<Int>()), testClass, 10)
    }

    private fun internalName(simpleName: String): String = "$PACKAGE.$simpleName".replace('.', '/')

    /** Loads a class from the file of the class given for its name, or finds none if that's `null`. */
    private class ClassFiles(private val files: Map<String, Class<*>?>) : ClassLoader(ClassFiles::class.java.classLoader) {
        override fun loadClass(name: String, resolve: Boolean): Class<*> {
            if (name !in files) return super.loadClass(name, resolve)
            val type = files[name] ?: throw ClassNotFoundException(name)
            val bytes = type.getResourceAsStream(type.name.substringAfterLast('.') + ".class")!!.use { it.readBytes() }
            return findLoadedClass(name) ?: defineClass(name, bytes, 0, bytes.size)
        }
    }

    private companion object {
        val PACKAGE: String = Shelf::class.java.packageName
        val DERIVED = Derived::class.java.name to Derived::class.java
    }
}

class Shelf {
    object Dates {
        fun ints(): List<Int> = listOf(1)
    }
}

class Unrelated

open class DerivedBase

class Derived : DerivedBase() {
    companion object {
        fun ints(): List<Int> = listOf(1)
    }
}
