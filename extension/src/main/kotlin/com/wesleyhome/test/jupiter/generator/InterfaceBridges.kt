package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import org.junit.platform.commons.support.AnnotationSupport
import org.junit.platform.commons.support.HierarchyTraversalMode
import org.junit.platform.commons.support.ReflectionSupport
import org.junit.platform.commons.util.Preconditions
import java.lang.reflect.Method
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.KVisibility
import kotlin.reflect.full.allSuperclasses
import kotlin.reflect.full.allSupertypes
import kotlin.reflect.full.declaredFunctions
import kotlin.reflect.full.functions
import kotlin.reflect.jvm.javaMethod
import kotlin.reflect.jvm.jvmErasure
import kotlin.reflect.jvm.kotlinFunction

/**
 * The method that declares the test [this] runs in [testClass]: itself, unless it's a bridge to an
 * interface's method.
 *
 * A Kotlin class that binds an interface's type parameter, as `IntTest : Contract<Int>` does, gets a
 * bridge `f(int)` to the interface's `f(Object)`. The bridge carries the test's annotations, so JUnit
 * discovers it, but Kotlin reflection doesn't describe it.
 *
 * A bridge calls what its own class inherits, which an override elsewhere in [testClass] doesn't
 * change: `Numbers<N : Number> : Contract<N>` has `f(Number)`, and overriding `f` for `Numbers<Int>`
 * overrides only `f(int)`. So the test is refused unless the bridge calls the override of all others.
 */
internal fun Method.declaration(testClass: Class<*>): Method {
    val bridged = bridgedFunction() ?: return this
    val declarations = testClass.declarationsOf(bridged)
    val called = declarations.firstOrNull { it.overridesAll(declarations) && it.declaringClass.isAssignableFrom(declaringClass) }
    val discovered = discoveredTests(testClass).filter { it in declarations }
    return Preconditions.notNull(
        called?.takeIf { it.isGeneratedTest() && (discovered.isEmpty() || it in discovered) }
    ) {
        "@GeneratedParametersTest can't run [$this]: it's a bridge Kotlin adds for a test inherited from an interface, " +
            "and [${testClass.name}] has more than one declaration of that test: " +
            declarations.map { "${it.declaringClass.name}.${bridged.name}" } +
            ". JUnit could run one without the values or the body of another. Declare the test once, or give each " +
            "declaration a name of its own."
    }
}

/**
 * Whether JUnit runs [this] bridge's test through its [declaration] too. JUnit takes `f(String)` to
 * override `f(Object)` and discovers the bridge alone, but not `f(int)`, and discovers both. An
 * interface compiled with `-jvm-default=disable` has only abstract methods, so the bridge is alone again.
 */
internal fun Method.repeats(declaration: Method, testClass: Class<*>): Boolean =
    declaration != this && declaration in discoveredTests(testClass)

private fun discoveredTests(testClass: Class<*>): List<Method> =
    ReflectionSupport.findMethods(testClass, { it.isGeneratedTest() }, HierarchyTraversalMode.TOP_DOWN)

private fun Method.isGeneratedTest(): Boolean = AnnotationSupport.isAnnotated(this, GeneratedParametersTest::class.java)

private fun Method.overridesAll(declarations: List<Method>): Boolean =
    declarations.all { it.declaringClass.isAssignableFrom(declaringClass) }

/** Every declaration of [function] this class has or inherits, whatever each one's compiled signature is. */
private fun Class<*>.declarationsOf(function: KFunction<*>): List<Method> {
    val types = function.typesIn(this)
    return (listOf(kotlin) + kotlin.allSuperclasses)
        .flatMap { it.declaredFunctions }
        .filter { it.name == function.name && it.visibility != KVisibility.PRIVATE && it.typesIn(this) == types }
        .mapNotNull { it.javaMethod }
}

/** The parameters' classes, and whether each is nullable, with what [testClass] binds type parameters to. */
private fun KFunction<*>.typesIn(testClass: Class<*>): List<Pair<KClass<*>, Boolean>> =
    compiledParameters().map { testClass.classOf(it.type) to testClass.isNullable(it.type) }

private fun Class<*>.isNullable(type: KType): Boolean =
    type.isMarkedNullable || (type.classifier as? KTypeParameter)?.let(::bindingOf)?.let(::isNullable) == true

/**
 * A type parameter takes the type this test class binds it to, so a contract test inherited from a
 * generic base generates for its subclass's type. Unbound, as on a generic function, it takes its
 * upper bound.
 */
internal fun Class<*>.classOf(type: KType): KClass<*> = when (val classifier = type.classifier) {
    is KClass<*> -> classifier
    is KTypeParameter -> classOf(bindingOf(classifier) ?: classifier.upperBounds.first())
    else -> Any::class
}

private fun Class<*>.bindingOf(typeParameter: KTypeParameter): KType? =
    kotlin.allSupertypes.firstNotNullOfOrNull { supertype ->
        val index = (supertype.classifier as? KClass<*>)?.typeParameters?.indexOf(typeParameter) ?: -1
        if (index < 0) null else supertype.arguments[index].type
    }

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
