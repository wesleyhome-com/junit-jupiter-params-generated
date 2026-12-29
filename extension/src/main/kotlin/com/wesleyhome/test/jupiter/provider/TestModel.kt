package com.wesleyhome.test.jupiter.provider

import java.time.Clock
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.starProjectedType

internal data class TestModel(
    val testParameters: List<TestParameter>,
    /**
     * The names the test method's parameters were declared with, by position, or null when its class
     * file doesn't record them. A [TestParameter.name] is what display names use, which for Java
     * compiled without `-parameters` is `arg0`, `arg1` even when these are known.
     */
    val declaredNames: List<String>? = testParameters.map { it.name },
    /**
     * Positions generated only through a source annotation: a type parameter's, which without one is
     * left to another resolver even when it's bound to a type such as Boolean that would otherwise be
     * generated.
     */
    val sourcedOnly: Set<Int> = emptySet(),
    /**
     * The parameters' Kotlin types, by position, with their type parameters bound as the test class
     * binds them. A [TestParameter.type] doesn't say how an array's elements may vary.
     */
    val types: List<Lazy<KType>> = testParameters.map { lazyOf(it.type.starProjectedType) },
)

/**
 * Represents a parameter for a test method.
 *
 * @property name The name of the parameter.
 * @property type The type of the parameter.
 * @property isNullable Whether the parameter is nullable.
 * @property annotations The annotations associated with the parameter.
 * @property clock The clock a time-based provider should read "now" from.
 */
data class TestParameter @JvmOverloads constructor(
    val name: String,
    val type: KClass<*>,
    val isNullable: Boolean = false,
    val annotations: List<Annotation> = emptyList(),
    val clock: Clock = Clock.systemUTC()
)
