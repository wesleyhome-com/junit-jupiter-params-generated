package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.provider.BooleanParameterDataProvider
import com.wesleyhome.test.jupiter.provider.EnumParameterDataProvider
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.full.IllegalCallableAccessException
import kotlin.reflect.jvm.isAccessible

internal object DataProviderRegistry {
    val defaultDataProviders: List<ParameterDataProvider<*>> by lazy {
        listOf(BooleanParameterDataProvider(), EnumParameterDataProvider())
    }

    /**
     * Shared across every test method in the JVM, so it has to tolerate concurrent access:
     * `junit.jupiter.execution.parallel.enabled` puts several engine threads through here at once,
     * and `computeIfAbsent` on a plain HashMap can corrupt the table or spin when it resizes
     * under a concurrent write.
     */
    private val providers = ConcurrentHashMap<String, ParameterDataProvider<*>>()

    fun createInstance(
        annotationClassName: String,
        providerClass: KClass<out ParameterDataProvider<*>>
    ): ParameterDataProvider<*> =
        providers.computeIfAbsent(annotationClassName) { instantiate(it, providerClass) }

    /**
     * An object, or a class built with no arguments: through a constructor that takes none, or else
     * one whose parameters all have defaults. A constructor that takes none is preferred, so a
     * provider that has always been built through one still is.
     */
    private fun instantiate(
        annotationClassName: String,
        providerClass: KClass<out ParameterDataProvider<*>>
    ): ParameterDataProvider<*> {
        providerClass.objectInstance?.let { return it }
        val source = "Provider [${providerClass.qualifiedName}] for @${annotationClassName.substringAfterLast('.')}"
        val constructor: KFunction<ParameterDataProvider<*>> =
            providerClass.constructors.singleOrNull { it.parameters.isEmpty() }
                ?: providerClass.constructors.singleOrNull { it.parameters.all(KParameter::isOptional) }
                ?: throw IllegalArgumentException("$source needs a no-argument constructor or must be an object")
        return try {
            callWithoutArguments(constructor)
        } catch (e: InvocationTargetException) {
            val cause = e.targetException
            throw IllegalStateException(
                "$source failed to initialize: ${cause.javaClass.simpleName}: ${cause.message}",
                cause
            )
        }
    }

    /**
     * Made accessible only when it has to be, since that fails for a class in a named module that
     * doesn't open its package, where calling a public constructor works.
     */
    private fun <T> callWithoutArguments(constructor: KFunction<T>): T =
        try {
            constructor.callBy(emptyMap())
        } catch (_: IllegalCallableAccessException) {
            constructor.isAccessible = true
            constructor.callBy(emptyMap())
        }
}
