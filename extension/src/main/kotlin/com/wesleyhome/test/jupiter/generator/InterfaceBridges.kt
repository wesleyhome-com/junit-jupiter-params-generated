package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import org.junit.platform.commons.PreconditionViolationException
import org.junit.platform.commons.support.AnnotationSupport
import org.junit.platform.commons.support.HierarchyTraversalMode
import org.junit.platform.commons.support.ReflectionSupport
import java.lang.reflect.Method
import kotlin.reflect.KFunction
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.full.allSuperclasses
import kotlin.reflect.full.declaredFunctions
import kotlin.reflect.full.functions
import kotlin.reflect.jvm.javaMethod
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
    val declarations = (testClass.kotlin.allSuperclasses + testClass.kotlin)
        .flatMap { it.declaredFunctions }
        .filter { it.mayBeBridgedBy(this) }
        .mapNotNull { it.javaMethod }
    return declarations.singleOrNull() ?: throw PreconditionViolationException(
        "@GeneratedParametersTest can't run [$this]: it's a bridge Kotlin adds for a test inherited from an " +
            "interface, and which of these it stands for isn't clear: " +
            declarations.map { "${it.declaringClass.name}.${it.name}" }.sorted() +
            ". Give them different names, or compile the interfaces and the classes that implement them with " +
            "-jvm-default=no-compatibility, which adds no bridges."
    )
}

/** Whether JUnit also finds [declaration] itself in [testClass], which depends on what its type parameter is bound to. */
internal fun discovers(testClass: Class<*>, declaration: Method): Boolean =
    declaration in ReflectionSupport.findMethods(
        testClass,
        { AnnotationSupport.isAnnotated(it, GeneratedParametersTest::class.java) },
        HierarchyTraversalMode.TOP_DOWN
    )

/** A bridge's parameter types, as its class binds them, or null for any other method. */
internal fun Method.bridgedParameterTypes(): List<KType>? =
    if (isInterfaceBridge()) {
        declaringClass.kotlin.functions.single { it.mayBeBridgedBy(this) }.parameters.drop(1)
            .map { it.type.orValueClassBound() }
    } else {
        null
    }

/** A type parameter bounded by a value class compiles to what the value class does. */
private fun KType.orValueClassBound(): KType =
    (classifier as? KTypeParameter)?.upperBounds.orEmpty()
        .map { it.orValueClassBound() }
        .firstOrNull { ValueClassShape.of(it) != null } ?: this

/** The overloads `@JvmOverloads` adds aren't described either, but they aren't bridges. */
private fun Method.isInterfaceBridge(): Boolean = isBridge && kotlinFunction == null

/** By name and parameter count alone. A value class in the signature adds `-` and a seven-character hash to the name. */
private fun KFunction<*>.mayBeBridgedBy(bridge: Method): Boolean {
    val method = javaMethod ?: return false
    return method.parameterCount == bridge.parameterCount && (method.name == bridge.name || name == bridge.name.dropLast(8))
}
