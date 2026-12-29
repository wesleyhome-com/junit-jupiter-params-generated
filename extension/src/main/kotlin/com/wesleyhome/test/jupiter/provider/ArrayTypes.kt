package com.wesleyhome.test.jupiter.provider

import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.KTypeProjection
import kotlin.reflect.KVariance
import kotlin.reflect.full.createType
import kotlin.reflect.full.isSubtypeOf
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.jvmErasure
import kotlin.reflect.typeOf

/**
 * This type with each type parameter that [bindingOf] knows replaced by the type it's bound to. One in a
 * mutable collection stays, so that nothing fits it: a type can't be built with `MutableList`.
 */
internal fun KType.bound(bindingOf: (KTypeParameter) -> KType?): KType {
    val classifier = classifier
    if (classifier is KTypeParameter) {
        val binding = bindingOf(classifier) ?: return this
        return when {
            isMarkedNullable -> binding.withNullability(true)
            isSubtypeOf(typeOf<Any>()) -> binding.withNullability(false)
            else -> binding
        }
    }
    val bound = arguments.map { it.copy(type = it.type?.bound(bindingOf)) }
    if (bound == arguments || asReadOnly() != null) return this
    val projected = if (isJavaArray()) bound.map { it.copy(variance = KVariance.OUT) } else bound
    return (classifier as KClass<*>).createType(projected, isMarkedNullable)
}

/**
 * Whether a parameter of this array type takes a [value]. A type parameter still in this type is the
 * test function's own, so it stands for whatever type [value] gives it, within its bounds.
 */
internal fun KType.takesArray(value: KType): Boolean {
    if (!isReadable() || !value.isReadable()) return false
    val solutions = mutableMapOf<KTypeParameter, KType>()
    solve(value, solutions)
    return !hasJavaCollection() && solutions.all { (parameter, solution) ->
        parameter.upperBounds.all { !it.hasJavaCollection() && solution.isSubtypeOf(it.bound(solutions::get)) }
    } && value.withNullability(false).isSubtypeOf(capturing().bound(solutions::get))
}

/** Kotlin 2.2 has no classifier for a `suspend` function's type, so nothing can be said about what fits it. */
private fun KType.isReadable(): Boolean = classifier != null && arguments.all { it.type?.isReadable() != false }

/** Finds what the type parameters in this type have to be for [value] to fit, where it does. */
private fun KType.solve(value: KType, solutions: MutableMap<KTypeParameter, KType>) {
    val parameter = classifier
    if (parameter is KTypeParameter) {
        val solution = parameter.upperBounds.firstOrNull { it.isSubtypeOf(value) }
            ?: if (isMarkedNullable) value.withNullability(false) else value
        if (solutions.putIfAbsent(parameter, solution) == null) {
            parameter.upperBounds.forEach { it.solve(solution, solutions) }
        }
    } else {
        arguments.zip(value.arguments) { mine, other -> other.type?.let { mine.type?.solve(it, solutions) } }
    }
}

/** An `Array<out Int>` fits `Array<T>`, because Kotlin gives `T` the unknown type behind the `out`. */
private fun KType.capturing(): KType {
    val element = arguments.singleOrNull()
    return if (element?.type?.classifier is KTypeParameter && element.variance == KVariance.INVARIANT) {
        arrayType(KTypeProjection.covariant(element.type!!))
    } else {
        this
    }
}

/**
 * What a `MutableList<T>`, or a Java `List<T>`, becomes when it's built from its classifier: a read-only
 * `List<T>`, whose elements are covariant. Null for a type that isn't changed by that.
 */
private fun KType.asReadOnly(): KType? {
    val mutable = MUTABLE.firstOrNull { isSubtypeOf(it) } ?: return null
    val rebuilt = (classifier as? KClass<*>)?.createType(arguments, isMarkedNullable)
    return rebuilt?.takeUnless { it.isSubtypeOf(mutable) }
}

/** Kotlin lets a Java `List<Number>` take an `ArrayList<Int>`, though the test could add another `Number` to it. */
private fun KType.hasJavaCollection(): Boolean {
    val isJavaCollection = asReadOnly()?.isSubtypeOf(this) == true
    return arguments.any { argument ->
        isJavaCollection && argument.variance == KVariance.INVARIANT ||
            argument.type?.hasJavaCollection() == true
    }
}

private val MUTABLE: List<KType> = listOf(
    typeOf<MutableIterable<*>?>(),
    typeOf<MutableIterator<*>?>(),
    typeOf<MutableMap<*, *>?>(),
    typeOf<MutableMap.MutableEntry<*, *>?>()
)

/**
 * Whether a parameter of this type can hold an instance of [valueClass], as the JVM sees both. It
 * compiles an `Array<in Int>` to an `Object[]`.
 */
internal fun KType.takesInstanceOf(valueClass: Class<*>): Boolean {
    val component = valueClass.componentType
    val element = arguments.singleOrNull()
    if (component == null || element == null || !jvmErasure.java.isArray) {
        return jvmErasure.javaObjectType.isAssignableFrom(valueClass)
    }
    val type = element.type ?: return !component.isPrimitive
    return if (element.variance == KVariance.IN) {
        component.isAssignableFrom(type.jvmErasure.javaObjectType)
    } else {
        type.takesInstanceOf(component)
    }
}

/** Names an array with its elements' type, as `Array<out Number>`. */
internal fun KType.arrayName(): String {
    val className = (classifier as? KTypeParameter)?.name ?: jvmErasure.simpleName
    val name = if (asReadOnly() == null) className else "Mutable$className"
    val typeArguments = arguments.joinToString(", ") { argument ->
        val variance = when {
            argument.variance == KVariance.IN -> "in "
            argument.variance == KVariance.OUT || isJavaArray() -> "out "
            else -> ""
        }
        argument.type?.let { variance + it.arrayName() + if (it.isMarkedNullable) "?" else "" } ?: "*"
    }
    return if (typeArguments.isEmpty()) "$name" else "$name<$typeArguments>"
}

/** Java's arrays are covariant: Kotlin sees a `Number[]` as either an `Array<Number>` or an `Array<out Number>`. */
private fun KType.isJavaArray(): Boolean {
    val element = arguments.singleOrNull()?.takeIf { it.variance == KVariance.INVARIANT } ?: return false
    return arrayType(KTypeProjection.covariant(element.type!!)).isSubtypeOf(this)
}

private fun arrayType(element: KTypeProjection): KType = Array::class.createType(listOf(element))
