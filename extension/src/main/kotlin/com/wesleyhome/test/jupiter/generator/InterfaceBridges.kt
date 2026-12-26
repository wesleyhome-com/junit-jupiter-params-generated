package com.wesleyhome.test.jupiter.generator

import org.junit.platform.commons.PreconditionViolationException
import org.junit.platform.commons.support.HierarchyTraversalMode
import org.junit.platform.commons.support.ReflectionSupport
import java.lang.reflect.Method
import kotlin.reflect.KFunction
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.KVisibility
import kotlin.reflect.full.allSuperclasses
import kotlin.reflect.full.declaredFunctions
import kotlin.reflect.full.functions
import kotlin.reflect.full.instanceParameter
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.javaMethod
import kotlin.reflect.jvm.jvmErasure
import kotlin.reflect.jvm.kotlinFunction

/**
 * The method that declares the test [this] runs in [testClass]: itself, unless Kotlin added it.
 *
 * `class IntTest : Contract<Int>` gets a bridge `f(int)` to the interface's `f(Object)`, with the
 * test's annotations, so JUnit discovers it, but Kotlin reflection doesn't describe it. With a single
 * declaration of the test, no other body can run. With an override or an overload beside it, that
 * takes both Kotlin's and JUnit's rules to tell, and a mistake would pass a test that never ran.
 */
internal fun Method.declaringTest(testClass: Class<*>): Method {
    if (!isInterfaceBridge()) return this
    val declarations = (testClass.kotlin.allSuperclasses.toSet() + testClass.kotlin)
        .flatMap { it.declaredFunctions }
        .thatMayBeBridgedBy(this)
    return declarations.singleOrNull()?.javaMethod ?: throw PreconditionViolationException(
        "@GeneratedParametersTest can't run [$this]: it's a bridge Kotlin adds for a test inherited from an " +
            "interface, and which of these it stands for isn't clear: " +
            declarations.map { "${it.instanceParameter!!.type.jvmErasure.java.name}.${it.name}" }.sorted() +
            ". Give them different names, or compile the interfaces and the classes that implement them with " +
            "-jvm-default=no-compatibility, which adds no bridges."
    )
}

/** Whether JUnit also finds [declaration] itself in [testClass], which depends on what its type parameter is bound to. */
internal fun discovers(testClass: Class<*>, declaration: Method): Boolean =
    ReflectionSupport.findMethods(testClass, { it == declaration }, HierarchyTraversalMode.TOP_DOWN).isNotEmpty()

/** A bridge's parameter types, as its class binds them, or null for any other method. */
internal fun Method.bridgedParameterTypes(): List<KType>? =
    if (isInterfaceBridge()) {
        declaringClass.kotlin.functions.thatMayBeBridgedBy(this).single().parameters.drop(1)
            .map { it.type.orValueClassBound() }
    } else {
        null
    }

/** A type parameter bounded by a value class compiles to what the value class does. */
private fun KType.orValueClassBound(): KType =
    (classifier as? KTypeParameter)?.upperBounds.orEmpty()
        .map { it.orValueClassBound() }
        .firstOrNull { ValueClassShape.of(it) != null }
        ?.let { it.withNullability(it.isMarkedNullable || isMarkedNullable) } ?: this

/** The overloads `@JvmOverloads` adds aren't described either, but they aren't bridges. */
private fun Method.isInterfaceBridge(): Boolean = isBridge && kotlinFunction == null

/**
 * An override has the name and the number of parameters of what it overrides, as Kotlin declares them, so
 * only a difference in one of those proves that a function is another test. How it compiles proves
 * nothing: an override can have a compiled name and types that the bridge doesn't have. So the bridge's
 * compiled name only serves to find the names it may have been declared with.
 */
private fun Collection<KFunction<*>>.thatMayBeBridgedBy(bridge: Method): List<KFunction<*>> {
    val sameCount = filter { it.compiledParameterCount() == bridge.parameterCount }
    val compiledNames = setOf(bridge.name, bridge.name.replace(VALUE_CLASS_HASH, ""))
    val names = compiledNames + sameCount.filter { it.compiledName() in compiledNames }.map { it.name }
    return sameCount.filter { it.name in names }
}

private fun KFunction<*>.compiledParameterCount(): Int = parameters.size - 1 + if (isSuspend) 1 else 0

/**
 * Differs from the name for a `@JvmName`, which Kotlin allows here only with its error suppressed. Kotlin
 * reflection fails for an interface's private function, which no class inherits anyway.
 */
private fun KFunction<*>.compiledName(): String? = if (visibility == KVisibility.PRIVATE) null else javaMethod?.name

/** What a value class in the signature adds to the compiled name. */
private val VALUE_CLASS_HASH = Regex("-[\\w-]{7}$")
