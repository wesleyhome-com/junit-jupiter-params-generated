package com.wesleyhome.test.jupiter.generator.otherpackage

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter

abstract class FixedValueProvider(private val value: Int) : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(value)
}

/** A class or interface whose companion is a provider, and that companion as its own code sees it. */
interface CompanionHolder {
    val companion: ParameterDataProvider<*>
}

class PublicCompanion : CompanionHolder {
    companion object Numbers : FixedValueProvider(20)

    override val companion: ParameterDataProvider<*> get() = Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

class NamedPrivateCompanion : CompanionHolder {
    private companion object Numbers : FixedValueProvider(21)

    override val companion: ParameterDataProvider<*> get() = Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

class UnnamedPrivateCompanion : CompanionHolder {
    private companion object : FixedValueProvider(22)

    override val companion: ParameterDataProvider<*> get() = Companion

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Companion::class)
    annotation class Source
}

class OuterClass {
    class NestedPrivateCompanion : CompanionHolder {
        private companion object Numbers : FixedValueProvider(23)

        override val companion: ParameterDataProvider<*> get() = Numbers

        @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
        annotation class Source
    }
}

interface NamedInterfaceCompanion : CompanionHolder {
    private companion object Numbers : FixedValueProvider(24)

    override val companion: ParameterDataProvider<*> get() = Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

interface UnnamedInterfaceCompanion : CompanionHolder {
    private companion object : FixedValueProvider(25)

    override val companion: ParameterDataProvider<*> get() = Companion

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Companion::class)
    annotation class Source
}

open class ProtectedCompanion : CompanionHolder {
    protected companion object Numbers : FixedValueProvider(26)

    override val companion: ParameterDataProvider<*> get() = Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

private class PrivateClass {
    companion object Numbers : FixedValueProvider(27)
}

object CompanionOfPrivateClass : CompanionHolder {
    override val companion: ParameterDataProvider<*> get() = PrivateClass.Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER)
    @Retention(AnnotationRetention.RUNTIME)
    @SourceProvider(PrivateClass.Numbers::class)
    annotation class Source
}

private interface PrivateInterface {
    companion object Numbers : FixedValueProvider(28)
}

object CompanionOfPrivateInterface : CompanionHolder {
    override val companion: ParameterDataProvider<*> get() = PrivateInterface.Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER)
    @Retention(AnnotationRetention.RUNTIME)
    @SourceProvider(PrivateInterface.Numbers::class)
    annotation class Source
}

private interface PrivateInterfaceWithInstanceMember {
    companion object Numbers : FixedValueProvider(30) {
        @Suppress("unused")
        val INSTANCE: String = "not the companion"
    }
}

/** An interface's companion keeps its own properties' fields, so its class has an `INSTANCE` that isn't the companion. */
object CompanionWithInstanceMember : CompanionHolder {
    override val companion: ParameterDataProvider<*> get() = PrivateInterfaceWithInstanceMember.Numbers

    @Target(AnnotationTarget.VALUE_PARAMETER)
    @Retention(AnnotationRetention.RUNTIME)
    @SourceProvider(PrivateInterfaceWithInstanceMember.Numbers::class)
    annotation class Source
}

class DollarNamedPrivateCompanion : CompanionHolder {
    private companion object `My$Numbers` : FixedValueProvider(31)

    override val companion: ParameterDataProvider<*> get() = `My$Numbers`

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(`My$Numbers`::class)
    annotation class Source
}

/** Kotlin puts the fields of the companion's members next to the companion's own, and renames that if a member has its name. */
class CompanionWithConstOfItsName : CompanionHolder {
    private companion object Numbers : FixedValueProvider(32) {
        const val Numbers: String = "not the companion"

        val self: ParameterDataProvider<*> get() = this
    }

    override val companion: ParameterDataProvider<*> get() = self

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

class CompanionWithJvmFieldOfItsName : CompanionHolder {
    private companion object Numbers : FixedValueProvider(33) {
        @JvmField
        val Numbers: String = "not the companion"

        val self: ParameterDataProvider<*> get() = this
    }

    override val companion: ParameterDataProvider<*> get() = self

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

class CompanionWithLateinitOfItsName : CompanionHolder {
    private companion object Numbers : FixedValueProvider(34) {
        lateinit var Numbers: String

        val self: ParameterDataProvider<*> get() = this
    }

    override val companion: ParameterDataProvider<*> get() = self

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

class CompanionAmongFieldsOfItsType : CompanionHolder {
    private val own: Numbers = self

    private companion object Numbers : FixedValueProvider(35) {
        const val Numbers: String = "not the companion"

        @JvmField
        var other: CompanionAmongFieldsOfItsType.Numbers? = null

        val self: CompanionAmongFieldsOfItsType.Numbers get() = this
    }

    override val companion: ParameterDataProvider<*> get() = own

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}

class ThrowingPrivateCompanion {
    private companion object Numbers : FixedValueProvider(29) {
        init {
            error("no companion")
        }
    }

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(Numbers::class)
    annotation class Source
}
