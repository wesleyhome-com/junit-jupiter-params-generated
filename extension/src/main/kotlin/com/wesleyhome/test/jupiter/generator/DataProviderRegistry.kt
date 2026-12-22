package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.provider.BooleanParameterDataProvider
import com.wesleyhome.test.jupiter.provider.EnumParameterDataProvider
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import java.lang.reflect.Field
import java.lang.reflect.InaccessibleObjectException
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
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
        val source = "Provider [${providerClass.qualifiedName}] for @${annotationClassName.substringAfterLast('.')}"
        return try {
            objectInstance(providerClass) ?: construct(source, providerClass)
        } catch (e: InvocationTargetException) {
            throw initializationFailure(source, e.targetException)
        } catch (e: ExceptionInInitializerError) {
            throw initializationFailure(source, e.cause ?: e)
        } catch (e: NoClassDefFoundError) {
            // What every later use of a class whose static initializer threw sees.
            throw initializationFailure(source, e)
        } catch (e: InaccessibleObjectException) {
            throw IllegalStateException("$source can't be accessed: ${e.message}", e)
        }
    }

    private fun construct(
        source: String,
        providerClass: KClass<out ParameterDataProvider<*>>
    ): ParameterDataProvider<*> {
        // Interfaces and sealed classes are abstract in bytecode too.
        require(!Modifier.isAbstract(providerClass.java.modifiers)) { "$source must be a concrete class or an object" }
        val constructor: KFunction<ParameterDataProvider<*>> =
            providerClass.constructors.singleOrNull { it.parameters.isEmpty() }
                ?: providerClass.constructors.filter { it.parameters.all(KParameter::isOptional) }.let {
                    require(it.size < 2) {
                        "$source has more than one constructor whose parameters all have defaults, and none " +
                            "that takes no arguments"
                    }
                    it.singleOrNull()
                }
                ?: throw IllegalArgumentException("$source needs a no-argument constructor or must be an object")
        return callWithoutArguments(constructor)
    }

    /**
     * [KClass.objectInstance] can't read the field of a private object, such as one nested in a test
     * class, or of a companion object that is private or in a private class.
     */
    private fun objectInstance(providerClass: KClass<out ParameterDataProvider<*>>): ParameterDataProvider<*>? =
        try {
            providerClass.objectInstance
        } catch (_: IllegalAccessException) {
            val field = instanceField(providerClass)
            field.isAccessible = true
            field.get(null) as ParameterDataProvider<*>
        }

    private fun instanceField(objectClass: KClass<*>): Field =
        if (objectClass.isCompanion) {
            objectClass.java.declaringClass.getDeclaredField(objectClass.java.simpleName)
        } else {
            objectClass.java.getDeclaredField("INSTANCE")
        }

    private fun initializationFailure(source: String, cause: Throwable) =
        IllegalStateException("$source failed to initialize: ${cause.javaClass.simpleName}: ${cause.message}", cause)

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
