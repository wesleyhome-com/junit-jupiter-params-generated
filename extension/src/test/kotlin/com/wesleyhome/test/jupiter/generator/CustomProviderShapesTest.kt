package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isIn
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.prop
import com.wesleyhome.test.jupiter.InvalidParameterException
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionOfPrivateClass
import com.wesleyhome.test.jupiter.generator.otherpackage.NamedInterfaceCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.NamedPrivateCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.OtherPackagePrivateConstructorSource
import com.wesleyhome.test.jupiter.generator.otherpackage.OuterClass
import com.wesleyhome.test.jupiter.generator.otherpackage.PrivateObjectHolder
import com.wesleyhome.test.jupiter.generator.otherpackage.PrivateObjectSource
import com.wesleyhome.test.jupiter.generator.otherpackage.ProtectedCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.PublicCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.UnnamedInterfaceCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.UnnamedPrivateCompanion
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.testkit.executionFailure
import com.wesleyhome.test.jupiter.testkit.invocationNames
import org.junit.jupiter.api.RepeatedTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.platform.commons.PreconditionViolationException

/** The shapes a custom provider class takes, and what a test sees when one can't be used. */
class CustomProviderShapesTest {

    @Test
    fun testAProviderWhoseParametersAllHaveDefaultsIsBuilt() {
        assertThat(names("optionalOnly")).containsExactly("1", "2")
    }

    @Test
    fun testANoArgumentSecondaryConstructorIsUsed() {
        assertThat(names("secondaryNoArg")).containsExactly("5")
    }

    @Test
    fun testANoArgumentPrimaryConstructorIsStillUsed() {
        assertThat(names("primaryNoArg")).containsExactly("9")
    }

    @Test
    fun testANoArgumentConstructorIsPreferredToOneWithDefaults() {
        assertThat(names("noArgAndDefaults")).containsExactly("11")
    }

    @Test
    fun testAnObjectIsUsedAsItIs() {
        assertThat(names("objectProvider")).containsExactly("3")
    }

    @Test
    fun testAPrivateNoArgumentConstructorIsUsed() {
        assertThat(names("privateConstructor")).containsExactly("4")
        assertThat(names("otherPackagePrivateConstructor")).containsExactly("10")
    }

    @Test
    fun testAProviderWithoutANoArgumentConstructorIsNamed() {
        assertThat(executionFailure(Fixture::class.java, "requiredArgument"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(
                "Provider [${RequiredArgumentProvider::class.qualifiedName}] for @RequiredArgumentSource needs a " +
                    "no-argument constructor or must be an object"
            )
        assertThat(executionFailure(Fixture::class.java, "innerProvider"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(
                "Provider [${Fixture.InnerProvider::class.qualifiedName}] for @InnerSource needs a " +
                    "no-argument constructor or must be an object"
            )
    }

    @Test
    fun testAProviderThatFailsToInitializeIsNamedWithItsCause() {
        val failure = executionFailure(Fixture::class.java, "initThrows")
        assertThat(failure)
            .isInstanceOf(IllegalStateException::class)
            .hasMessage(
                "Provider [${ThrowingProvider::class.qualifiedName}] for @ThrowingSource failed to initialize: " +
                    "IllegalStateException: no database"
            )
        assertThat(failure).prop(Throwable::cause).isNotNull().hasMessage("no database")
    }

    @Test
    fun testAProviderForAnotherTypeSaysWhatItProvides() {
        assertThat(executionFailure(Fixture::class.java, "numberOnInt"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [v] with type 'kotlin.Int': " +
                    "@NumberSource provides kotlin.Number"
            )
    }

    @Test
    fun testEverySourceThatRefusedIsNamed() {
        assertThat(executionFailure(Fixture::class.java, "twoSources"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [v] with type 'kotlin.String': " +
                    "@NumberSource provides kotlin.Number; @IntSource provides kotlin.Int"
            )
    }

    @Test
    fun testAProviderThatDecidesForItselfIsNamed() {
        assertThat(executionFailure(Fixture::class.java, "choosy"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [v] with type 'kotlin.Int': " +
                    "@ChoosySource's provider [${ChoosyProvider::class.qualifiedName}] doesn't take it"
            )
    }

    /** The `@RepeatedTest` check sees the annotation alone, so it reports the conflict rather than the provider. */
    @Test
    fun testARepeatedTestIsRefusedWithoutBuildingTheProvider() {
        assertThat(executionFailure(Fixture::class.java, "repeatedWithThrowing"))
            .isInstanceOf(PreconditionViolationException::class)
            .hasMessage(
                "Test annotated with @GeneratedParametersTest cannot be annotated with @RepeatedTest: its " +
                    "repetitions can't resolve the generated parameters [v]"
            )
    }

    @Test
    fun testAnAnnotatedReceiverOrContextParameterIsNotBuilt() {
        assertThat(names("throwingReceiver")).containsExactly("1", "2")
        assertThat(names("throwingContext")).containsExactly("1", "2")
    }

    @Test
    fun testATypeParameterIsNamedByTheTypeItIsBoundTo() {
        assertThat(executionFailure(IntBoundFixture::class.java, "numberOnT"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [v] with type 'kotlin.Int': " +
                    "@NumberSource provides kotlin.Number"
            )
    }

    @Test
    fun testAPrivateObjectIsUsed() {
        assertThat(names("privateObject")).containsExactly("7")
        assertThat(names("nestedPrivateObject")).containsExactly("12")
    }

    @Test
    fun testACompanionObjectIsUsedWhateverItsVisibility() {
        assertThat(names("publicCompanion")).containsExactly("20")
        assertThat(names("namedPrivateCompanion")).containsExactly("21")
        assertThat(names("unnamedPrivateCompanion")).containsExactly("22")
        assertThat(names("nestedPrivateCompanion")).containsExactly("23")
        assertThat(names("namedInterfaceCompanion")).containsExactly("24")
        assertThat(names("unnamedInterfaceCompanion")).containsExactly("25")
        assertThat(names("protectedCompanion")).containsExactly("26")
        assertThat(names("companionOfPrivateClass")).containsExactly("27")
    }

    @Test
    fun testAnAbstractProviderIsNamed() {
        listOf(
            Triple("abstractProvider", AbstractIntProvider::class.qualifiedName, "AbstractSource"),
            Triple("javaAbstractProvider", JavaAbstractProvider::class.qualifiedName, "JavaAbstractSource"),
            Triple("interfaceProvider", InterfaceProvider::class.qualifiedName, "InterfaceSource")
        ).forEach { (method, provider, annotation) ->
            assertThat(executionFailure(Fixture::class.java, method))
                .isInstanceOf(IllegalArgumentException::class)
                .hasMessage("Provider [$provider] for @$annotation must be a concrete class or an object")
        }
    }

    /**
     * An object's initializer runs once per JVM, so a rerun in the same JVM, as PIT does, sees the
     * NoClassDefFoundError that follows instead.
     */
    @Test
    fun testAnObjectThatFailsToInitializeIsNamedWithItsCause() {
        val failure = executionFailure(Fixture::class.java, "objectInitThrows")
        val prefix =
            "Provider [${ThrowingObjectProvider::class.qualifiedName}] for @ThrowingObjectSource failed to initialize: "
        assertThat(failure).isInstanceOf(IllegalStateException::class)
        assertThat(failure).prop(Throwable::cause).isNotNull()
        assertThat(failure.message).isIn(
            "${prefix}IllegalStateException: no cache",
            "${prefix}NoClassDefFoundError: Could not initialize class ${ThrowingObjectProvider::class.qualifiedName}"
        )
    }

    @Test
    fun testTwoConstructorsWithOnlyDefaultsAreNamed() {
        assertThat(executionFailure(Fixture::class.java, "twoDefaults"))
            .isInstanceOf(IllegalArgumentException::class)
            .hasMessage(
                "Provider [${TwoDefaultsProvider::class.qualifiedName}] for @TwoDefaultsSource has more than one " +
                    "constructor whose parameters all have defaults, and none that takes no arguments"
            )
    }

    @Test
    fun testAProviderForTheParametersOwnTypeThatRefusesItIsNamed() {
        assertThat(executionFailure(Fixture::class.java, "refusingSameType"))
            .isInstanceOf(InvalidParameterException::class)
            .hasMessage(
                "Unable to find a suitable data provider for parameter [v] with type 'kotlin.Int': " +
                    "@RefusingIntSource's provider [${RefusingIntProvider::class.qualifiedName}] doesn't take it"
            )
    }

    /** A provider on the base classes claims parameters by its type argument, so it has to give one. */
    @Test
    fun testAProviderThatDoesNotSayItsTypeIsReported() {
        assertThat(executionFailure(Fixture::class.java, "javaRawProvider"))
            .isInstanceOf(IllegalStateException::class)
            .hasMessage(
                "Provider [${JavaRawProvider::class.qualifiedName}] for @JavaRawSource must extend its base " +
                    "class with concrete types: Unable to resolve type parameter [T] of " +
                    "${AbstractParameterDataProvider::class.java.name} from ${JavaRawProvider::class.java.name}"
            )
        assertThat(executionFailure(Fixture::class.java, "genericProvider"))
            .isInstanceOf(IllegalStateException::class)
            .hasMessage(
                "Provider [${GenericProvider::class.qualifiedName}] for @GenericSource must extend its base " +
                    "class with concrete types: Unable to resolve [V] to a class"
            )
    }

    @Test
    fun testAProviderThatDoesNotSayItsAnnotationIsReported() {
        assertThat(executionFailure(Fixture::class.java, "genericAnnotationProvider"))
            .isInstanceOf(IllegalStateException::class)
            .hasMessage(
                "Provider [${GenericAnnotationProvider::class.qualifiedName}] for @GenericAnnotationSource must " +
                    "extend its base class with concrete types: Unable to resolve [A] to a class"
            )
    }

    @Test
    fun testAProviderOfAnArrayOfAGenericTypeIsUsed() {
        assertThat(names("arrayOfLists")).containsExactly("[[a]]")
        assertThat(names("nestedArrayOfLists")).containsExactly("[[[a]]]")
        assertThat(names("arrayOfABoundType")).containsExactly("[1]")
    }

    @Test
    fun testAnExceptionOfAProviderIsNotTakenForAnUnresolvedType() {
        assertThat(executionFailure(Fixture::class.java, "undecided"))
            .isInstanceOf(IllegalStateException::class)
            .hasMessage("undecided")
    }

    private fun names(methodName: String) = invocationNames(Fixture::class.java, methodName)

    class Fixture {
        @GeneratedParametersTest(name = "{arguments}")
        fun optionalOnly(@OptionalOnlySource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun secondaryNoArg(@SecondaryNoArgSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun primaryNoArg(@PrimaryNoArgSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun noArgAndDefaults(@NoArgAndDefaultsSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun objectProvider(@ObjectSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun privateConstructor(@PrivateSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun initThrows(@ThrowingSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun requiredArgument(@RequiredArgumentSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun numberOnInt(@NumberSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun twoSources(@NumberSource @IntSource([1]) v: String) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun choosy(@ChoosySource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun innerProvider(@InnerSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun abstractProvider(@AbstractSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun javaAbstractProvider(@JavaAbstractSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun javaRawProvider(@JavaRawSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun genericProvider(@GenericSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun genericAnnotationProvider(@GenericAnnotationSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun undecided(@UndecidedSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun arrayOfLists(@ArrayOfListsSource v: Array<List<String>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nestedArrayOfLists(@NestedArrayOfListsSource v: Array<Array<List<String>>>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun arrayOfABoundType(@IntArraySource v: Array<Int>) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun interfaceProvider(@InterfaceSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun otherPackagePrivateConstructor(@OtherPackagePrivateConstructorSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun privateObject(@PrivateObjectSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nestedPrivateObject(@PrivateObjectHolder.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun publicCompanion(@PublicCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun namedPrivateCompanion(@NamedPrivateCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun unnamedPrivateCompanion(@UnnamedPrivateCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun nestedPrivateCompanion(@OuterClass.NestedPrivateCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun namedInterfaceCompanion(@NamedInterfaceCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun unnamedInterfaceCompanion(@UnnamedInterfaceCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun protectedCompanion(@ProtectedCompanion.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun companionOfPrivateClass(@CompanionOfPrivateClass.Source v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun objectInitThrows(@ThrowingObjectSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun twoDefaults(@TwoDefaultsSource v: Int) {
        }

        @GeneratedParametersTest(name = "{arguments}")
        fun refusingSameType(@RefusingIntSource v: Int) {
        }

        inner class InnerProvider : AbstractParameterDataProvider<Int>() {
            override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(6)
        }

        @GeneratedParametersTest
        @RepeatedTest(2)
        fun repeatedWithThrowing(@ThrowingSource v: Int) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        @GeneratedParametersTest(name = "{arguments}")
        fun @receiver:ThrowingSource Int.throwingReceiver(@IntSource([1, 2]) v: Int) {
        }

        @ExtendWith(SignatureShapesTest.LeadingResolver::class)
        context(@ThrowingSource flag: Int)
        @GeneratedParametersTest(name = "{arguments}")
        fun throwingContext(@IntSource([1, 2]) v: Int) {
        }
    }

    abstract class NumberContract<T> {
        @GeneratedParametersTest
        fun numberOnT(@NumberSource v: T) {
        }
    }

    class IntBoundFixture : NumberContract<Int>()
}

class OptionalOnlyProvider(private val step: Int = 1) : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(step, step + 1)
}

class SecondaryNoArgProvider(private val start: Int) : AbstractParameterDataProvider<Int>() {
    constructor() : this(5)

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(start)
}

class PrimaryNoArgProvider() : AbstractParameterDataProvider<Int>() {
    constructor(start: Int) : this()

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(9)
}

class NoArgAndDefaultsProvider(private val start: Int = 12) : AbstractParameterDataProvider<Int>() {
    constructor() : this(11)

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(start)
}

object ObjectProvider : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(3)
}

class PrivateProvider private constructor() : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(4)
}

class ThrowingProvider : AbstractParameterDataProvider<Int>() {
    init {
        throw IllegalStateException("no database")
    }

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(4)
}

class RequiredArgumentProvider(private val start: Int) : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(start)
}

class NumberProvider : AbstractParameterDataProvider<Number>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Number> = listOf(1)
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(OptionalOnlyProvider::class)
annotation class OptionalOnlySource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(SecondaryNoArgProvider::class)
annotation class SecondaryNoArgSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(PrimaryNoArgProvider::class)
annotation class PrimaryNoArgSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(NoArgAndDefaultsProvider::class)
annotation class NoArgAndDefaultsSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(ObjectProvider::class)
annotation class ObjectSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(PrivateProvider::class)
annotation class PrivateSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(ThrowingProvider::class)
annotation class ThrowingSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(RequiredArgumentProvider::class)
annotation class RequiredArgumentSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(NumberProvider::class)
annotation class NumberSource

class ChoosyProvider : ParameterDataProvider<Int> {
    override fun providesDataFor(testParameter: TestParameter): Boolean = false

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(1)
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(ChoosyProvider::class)
annotation class ChoosySource

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(CustomProviderShapesTest.Fixture.InnerProvider::class)
annotation class InnerSource

abstract class AbstractIntProvider : AbstractParameterDataProvider<Int>()

interface InterfaceProvider : ParameterDataProvider<Int>

class GenericProvider<V : Any> : AbstractParameterDataProvider<V>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<V> = emptyList()
}

class GenericAnnotationProvider<A : Annotation> : AbstractAnnotatedParameterDataProvider<Int, A>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = emptyList()
}

class UndecidedProvider : AbstractParameterDataProvider<Int>() {
    override fun providesDataFor(testParameter: TestParameter): Boolean = error("undecided")

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = emptyList()
}

class ArrayOfListsProvider : AbstractParameterDataProvider<Array<List<String>>>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Array<List<String>>> =
        listOf(arrayOf(listOf("a")))
}

class NestedArrayOfListsProvider : AbstractParameterDataProvider<Array<Array<List<String>>>>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Array<Array<List<String>>>> =
        listOf(arrayOf(arrayOf(listOf("a"))))
}

abstract class SingleArrayProvider<E>(private val array: Array<E>) : AbstractParameterDataProvider<Array<E>>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Array<E>> = listOf(array)
}

class IntArrayProvider : SingleArrayProvider<Int>(arrayOf(1))

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(GenericAnnotationProvider::class)
annotation class GenericAnnotationSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(UndecidedProvider::class)
annotation class UndecidedSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(ArrayOfListsProvider::class)
annotation class ArrayOfListsSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(NestedArrayOfListsProvider::class)
annotation class NestedArrayOfListsSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(IntArrayProvider::class)
annotation class IntArraySource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(AbstractIntProvider::class)
annotation class AbstractSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(JavaAbstractProvider::class)
annotation class JavaAbstractSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(InterfaceProvider::class)
annotation class InterfaceSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(JavaRawProvider::class)
annotation class JavaRawSource

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(GenericProvider::class)
annotation class GenericSource

object ThrowingObjectProvider : AbstractParameterDataProvider<Int>() {
    init {
        if (true) throw IllegalStateException("no cache")
    }

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(8)
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(ThrowingObjectProvider::class)
annotation class ThrowingObjectSource

class TwoDefaultsProvider(private val start: Int = 1) : AbstractParameterDataProvider<Int>() {
    constructor(label: String = "two") : this(label.length)

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(start)
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(TwoDefaultsProvider::class)
annotation class TwoDefaultsSource

class RefusingIntProvider : AbstractParameterDataProvider<Int>() {
    override fun providesDataFor(testParameter: TestParameter): Boolean = false

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(1)
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(RefusingIntProvider::class)
annotation class RefusingIntSource
