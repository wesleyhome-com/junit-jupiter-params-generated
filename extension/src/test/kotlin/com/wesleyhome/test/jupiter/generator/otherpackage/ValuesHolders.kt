package com.wesleyhome.test.jupiter.generator.otherpackage

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ValuesFrom

internal const val HOLDERS = "com.wesleyhome.test.jupiter.generator.otherpackage"

/** In a package of its own because the extension's own package can read a private object's instance anyway. */
class ValuesHoldersFixture {

    @GeneratedParametersTest(name = "{arguments}")
    fun nested(
        @ValuesFrom("$HOLDERS.ValuesHolder.Nested#ints") dot: Int,
        @ValuesFrom("$HOLDERS.ValuesHolder\$Nested#ints") dollarSign: Int,
        @ValuesFrom("$HOLDERS.ValuesHolder.Nested.Deep#ints") dots: Int,
        @ValuesFrom("$HOLDERS.ValuesHolder\$Nested.Deep#ints") both: Int
    ) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    fun spaces(
        @ValuesFrom(" $HOLDERS.ValuesHolder.Nested # ints ") reference: Int,
        @ValuesFrom(" ownInts\t") function: Int
    ) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    fun privateObjects(
        @ValuesFrom("$HOLDERS.PrivateHolder#ints") topLevel: Int,
        @ValuesFrom("$HOLDERS.ValuesHolder.PrivateNested#ints") nested: Int
    ) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    fun companions(
        @ValuesFrom("$HOLDERS.ValuesHolder.Companion#ints") unnamed: Int,
        @ValuesFrom("$HOLDERS.ValuesHolder.Nested.WithCompanion.Values#ints") named: Int
    ) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    fun sameNameOnASupertypesCompanion(
        @ValuesFrom("$HOLDERS.PrivateDerived#ints") privateObject: Int,
        @ValuesFrom("$HOLDERS.DerivedCompanion\$Companion#ints") companion: Int
    ) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    fun javaSingleton(@ValuesFrom("com.wesleyhome.test.jupiter.java.values.JavaSingleton#ints") value: Int) {
    }

    @GeneratedParametersTest
    fun singleton(@ValuesFrom("$HOLDERS.Singleton#ints") value: Int) {
    }

    @GeneratedParametersTest
    fun missingNested(@ValuesFrom("$HOLDERS.ValuesHolder.Missing #ints") value: Int) {
    }

    companion object {
        fun ownInts(): List<Int> = listOf(1)
    }
}

class ValuesHolder {

    object Nested {
        fun ints(): List<Int> = listOf(2)

        object Deep {
            fun ints(): List<Int> = listOf(3)
        }

        class WithCompanion {
            private companion object Values {
                fun ints(): List<Int> = listOf(4)
            }
        }
    }

    private object PrivateNested {
        fun ints(): List<Int> = listOf(5)
    }

    companion object {
        fun ints(): List<Int> = listOf(6)
    }
}

private object PrivateHolder {
    fun ints(): List<Int> = listOf(7)
}

/** Not an object, though its private field has the name an object's has. */
class Singleton private constructor() {
    fun ints(): List<Int> = listOf(8)

    companion object {
        private val INSTANCE = Singleton()

        fun size(): Int = INSTANCE.ints().size
    }
}

open class BaseHolder {
    companion object {
        fun ints(): List<Int> = listOf(10)
    }
}

private object PrivateDerived : BaseHolder() {
    fun ints(): List<Int> = listOf(11)
}

class DerivedCompanion {
    companion object : BaseHolder() {
        fun ints(): List<Int> = listOf(12)
    }
}
