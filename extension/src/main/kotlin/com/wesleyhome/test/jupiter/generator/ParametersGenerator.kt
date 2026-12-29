package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.DEFAULT_MAX_PERMUTATIONS
import com.wesleyhome.test.jupiter.InvalidParameterException
import com.wesleyhome.test.jupiter.TooManyPermutationsException
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.generator.DataProviderRegistry.createInstance
import com.wesleyhome.test.jupiter.resolveTypeArgument
import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider
import com.wesleyhome.test.jupiter.provider.CountableParameterDataProvider
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestModel
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.provider.UnresolvedProviderTypeException
import com.wesleyhome.test.jupiter.provider.ValuesFromDataProvider
import java.math.BigInteger
import java.time.Clock
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubclassOf

internal class ParametersGenerator(
    private val testModel: TestModel,
    private val clock: Clock = Clock.systemUTC(),
    private val maxPermutations: Long = DEFAULT_MAX_PERMUTATIONS,
    /** Where `@ValuesFrom` looks a bare function name up, as a filter's name is looked up. */
    private val testClass: Class<*> = Any::class.java
) {

    /**
     * The parameters this extension generates values for, in declaration order.
     *
     * Parameters it does not generate are absent, leaving them to whatever other
     * [org.junit.jupiter.api.extension.ParameterResolver] is registered for the test.
     */
    val parameters: List<GeneratedParameter> by lazy {
        testModel.testParameters.mapIndexedNotNull { index, declared ->
            val testParameter = declared.copy(clock = clock)
            val declaredName = testModel.declaredNames?.get(index) ?: testParameter.name
            optionsFor(testParameter, declaredName, testModel.types[index], index !in testModel.sourcedOnly)?.let {
                GeneratedParameter(index, testParameter.name, declaredName, testParameter.type, testParameter.isNullable, it)
            }
        }
    }

    val layout: GeneratedParameterLayout by lazy {
        GeneratedParameterLayout.of(parameters, testModel.testParameters.size, testModel.declaredNames != null)
    }

    /** Checks the ceiling before any parameter's values are created, so a range too large to hold is refused. */
    fun arguments(): ArgumentParameters {
        val counts = parameters.map { it.count }
        val total = ArgumentParameters.totalPermutations(counts)
        if (total > maxPermutations) {
            throw TooManyPermutationsException(parameters.map { it.name }.zip(counts), total, maxPermutations)
        }
        return ArgumentParameters(parameters.map { it.options })
    }

    /**
     * Returns the values to generate for [testParameter], or `null` when the parameter is not ours.
     *
     * A parameter carrying an explicit source annotation is always ours: if no provider accepts it the
     * annotation is misapplied and that is reported. A parameter with no source annotation belongs to
     * another resolver, not to us, when none of the default providers handle it or it's not [byDefault]
     * generated, as one typed by a type parameter isn't.
     */
    private fun optionsFor(
        testParameter: TestParameter,
        declaredName: String,
        type: Lazy<KType>,
        byDefault: Boolean
    ): CountedOptions? {
        if (!generates(testParameter, byDefault)) {
            return null
        }
        val sources = testParameter.annotations.mapNotNull { annotation ->
            val annotationClass = annotation.annotationClass
            val sourceProvider: SourceProvider = annotationClass.findAnnotation() ?: return@mapNotNull null
            val providerClass: KClass<*> = sourceProvider.value
            if (!providerClass.isSubclassOf(ParameterDataProvider::class)) {
                throw InvalidParameterException(
                    testParameter,
                    listOf(
                        "@${annotationClass.simpleName}'s provider [${providerClass.qualifiedName}] isn't a " +
                            "ParameterDataProvider"
                    )
                )
            }
            @Suppress("UNCHECKED_CAST")
            annotationClass to
                createInstance(annotationClass.qualifiedName!!, providerClass as KClass<ParameterDataProvider<Any>>)
        }
        val annotatedProviders = sources.map { it.second }
        val providers = if (sources.isEmpty()) {
            DataProviderRegistry.defaultDataProviders.filter { it.providesDataFor(testParameter) }
        } else {
            sources.filter { claims(it, testParameter) }.map { it.second }
        }
        val values = if (providers.isEmpty()) {
            valueClassOptionsFor(testParameter, annotatedProviders)
                ?: throw InvalidParameterException(testParameter, sources.map { refusal(it, testParameter) })
        } else {
            providers.map { optionsFrom(it, testParameter, declaredName, type) }.reduce(CountedOptions::plus)
        }
        val options = if (testParameter.isNullable) values + CountedOptions.of(listOf(null)) else values
        if (options.count == BigInteger.ZERO) {
            providers.filterIsInstance<ValuesFromDataProvider>().firstOrNull()
                ?.let { throw it.noValues(testParameter.copy(name = declaredName)) }
        }
        return options
    }

    private fun claims(source: Pair<KClass<out Annotation>, ParameterDataProvider<*>>, testParameter: TestParameter): Boolean {
        val (annotationClass, provider) = source
        return try {
            provider.providesDataFor(testParameter)
        } catch (e: UnresolvedProviderTypeException) {
            throw IllegalStateException(
                "Provider [${provider::class.qualifiedName}] for @${annotationClass.simpleName} must extend its base " +
                    "class with concrete types: ${e.message}",
                e
            )
        }
    }

    /**
     * What a provider serves, when it says: providers are matched on the parameter's class alone, so
     * the type it was written for is usually the whole story.
     */
    private fun refusal(
        source: Pair<KClass<out Annotation>, ParameterDataProvider<*>>,
        testParameter: TestParameter
    ): String {
        val (annotationClass, provider) = source
        val provided = (provider as? AbstractParameterDataProvider<*>)?.let {
            runCatching { it.resolveTypeArgument<Any>(AbstractParameterDataProvider::class.java, 0) }.getOrNull()
        }
        return if (provided == null || provided == testParameter.type) {
            "@${annotationClass.simpleName}'s provider [${provider::class.qualifiedName}] doesn't take it"
        } else {
            "@${annotationClass.simpleName} provides ${provided.qualifiedName}"
        }
    }

    /** `@ValuesFrom` messages name the parameter as declared, where a display name may say `arg0`. */
    private fun optionsFrom(
        provider: ParameterDataProvider<*>,
        testParameter: TestParameter,
        declaredName: String,
        type: Lazy<KType>
    ): CountedOptions =
        if (provider is ValuesFromDataProvider) {
            CountedOptions.of(provider.valuesFor(testParameter.copy(name = declaredName), type, testClass, maxPermutations))
        } else {
            CountedOptions.from(provider, testParameter)
        }

    /**
     * Lets a source written for the underlying type, such as `@LongSource` on a `Money(val cents: Long)`,
     * generate the value class, through as many value classes as wrap it. Only explicit sources get
     * this second chance: a value class over Boolean or an enum with no annotation still belongs to
     * whichever resolver handled it before.
     */
    private fun valueClassOptionsFor(
        testParameter: TestParameter,
        annotatedProviders: List<ParameterDataProvider<*>>
    ): CountedOptions? {
        val shape = ValueClassShape.of(testParameter.type) ?: return null
        val underlying = testParameter.copy(type = shape.underlying)
        val providers = annotatedProviders.filter { it.providesDataFor(underlying) }
        val raws = if (providers.isEmpty()) {
            valueClassOptionsFor(underlying, annotatedProviders) ?: return null
        } else {
            providers.map { CountedOptions.from(it, underlying) }.reduce(CountedOptions::plus)
        }
        return raws.map { raw -> if (raw == null || raw is RejectedValue) raw else shape.wrap(raw) }
    }

    companion object {
        /** The parameters of [testModel] that [parameters] includes, decided without creating a provider or a value. */
        fun generatedIn(testModel: TestModel): List<TestParameter> =
            testModel.testParameters.filterIndexed { index, parameter ->
                generates(parameter, index !in testModel.sourcedOnly)
            }

        private fun generates(testParameter: TestParameter, byDefault: Boolean): Boolean =
            testParameter.annotations.any { it.annotationClass.findAnnotation<SourceProvider>() != null } ||
                byDefault && DataProviderRegistry.defaultDataProviders.any { it.providesDataFor(testParameter) }
    }
}

/** A parameter's values, counted first so that they're created only once the ceiling allows them. */
internal class CountedOptions(val count: BigInteger, val create: () -> List<Any?>) {

    operator fun plus(other: CountedOptions) = CountedOptions(count + other.count) { create() + other.create() }

    fun map(transform: (Any?) -> Any?) = CountedOptions(count) { create().map(transform) }

    companion object {
        fun of(values: List<Any?>) = CountedOptions(values.size.toBigInteger()) { values }

        /** Creates the values now, unless [provider] can count them without creating them. */
        fun from(provider: ParameterDataProvider<*>, testParameter: TestParameter): CountedOptions {
            val count = (provider as? CountableParameterDataProvider<*>)?.countParameterOptions(testParameter)
                ?: return of(provider.createParameterOptionsData(testParameter))
            return CountedOptions(count) { provider.createParameterOptionsData(testParameter) }
        }
    }
}

/** A test method parameter this extension generates values for, and the values it generates. */
internal class GeneratedParameter(
    val index: Int,
    val name: String,
    val declaredName: String,
    val type: KClass<*>,
    val isNullable: Boolean,
    private val counted: CountedOptions
) {
    val count: BigInteger get() = counted.count

    /** Created when first read, which [ParametersGenerator.arguments] does only once the ceiling allows. */
    val options: List<Any?> by lazy { counted.create() }
}
