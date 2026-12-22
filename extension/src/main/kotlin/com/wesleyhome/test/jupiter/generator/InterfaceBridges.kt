package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import org.junit.platform.commons.support.AnnotationSupport
import org.junit.platform.commons.support.HierarchyTraversalMode
import org.junit.platform.commons.support.ReflectionSupport
import java.lang.reflect.Method
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.allSuperclasses
import kotlin.reflect.full.declaredFunctions
import kotlin.reflect.full.functions
import kotlin.reflect.jvm.javaMethod
import kotlin.reflect.jvm.jvmErasure
import kotlin.reflect.jvm.kotlinFunction

/**
 * The method that declares the test [this] runs: itself, unless it's a bridge to an interface's method.
 *
 * A Kotlin class that binds an interface's type parameter, as `IntTest : Contract<Int>` does, gets a
 * bridge `f(int)` to the interface's `f(Object)`. The bridge carries the test's annotations, so JUnit
 * discovers it, but Kotlin reflection doesn't describe it.
 */
internal fun Method.declaration(): Method {
    val inherited = bridgedFunction()?.javaMethod ?: return this
    val declarations = declaringClass.kotlin.allSuperclasses.map { it.java }
        .filter { it.isInterface }
        .flatMap { it.declaredMethods.asList() }
        .filter { it.hasSignatureOf(inherited) }
    return declarations.firstOrNull { declared -> declarations.none { it.overrides(declared) } } ?: this
}

/**
 * Whether JUnit runs [this] bridge's test through its [declaration] too. JUnit takes `f(String)` to
 * override `f(Object)` and discovers the bridge alone, but not `f(int)`, and discovers both. An
 * interface compiled with `-jvm-default=disable` has only abstract methods, so the bridge is alone again.
 */
internal fun Method.repeats(declaration: Method, testClass: Class<*>): Boolean =
    declaration != this && ReflectionSupport.findMethods(
        testClass,
        { it.hasSignatureOf(declaration) && AnnotationSupport.isAnnotated(it, GeneratedParametersTest::class.java) },
        HierarchyTraversalMode.TOP_DOWN
    ).isNotEmpty()

/** [kotlinValueParameters], or a bridge's parameters with the types its class binds them to. */
internal fun Method.boundParameters(): List<KParameter>? =
    kotlinValueParameters() ?: bridgedFunction()?.compiledParameters()

private fun Method.bridgedFunction(): KFunction<*>? {
    if (!isBridge || kotlinFunction != null) return null
    val type = declaringClass.kotlin
    return (type.functions - type.declaredFunctions.toSet())
        .singleOrNull { it.compilesToName(name) && it.compilesToParameters(parameterTypes) }
}

/** A value class in the signature adds `-` and a seven-character hash to the name. */
private fun KFunction<*>.compilesToName(compiled: String): Boolean =
    compiled == javaMethod?.name || compiled.startsWith("$name-") && compiled.length == name.length + 8

private fun KFunction<*>.compilesToParameters(compiled: Array<Class<*>>): Boolean {
    val types = compiledParameters().map { it.type }
    return types.size == compiled.size && types.indices.all { types[it].compilesTo(compiled[it]) }
}

private fun KFunction<*>.compiledParameters(): List<KParameter> =
    parameters.filter { it.kind != KParameter.Kind.INSTANCE }

private fun KType.compilesTo(compiled: Class<*>): Boolean =
    generateSequence(jvmErasure) { ValueClassShape.of(it)?.underlying }.any { it == compiled.kotlin }

private fun Method.hasSignatureOf(other: Method): Boolean =
    name == other.name && parameterTypes.contentEquals(other.parameterTypes)

private fun Method.overrides(other: Method): Boolean =
    this != other && other.declaringClass.isAssignableFrom(declaringClass)
