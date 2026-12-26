package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeAlias
import com.google.devtools.ksp.symbol.KSTypeArgument
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.Nullability
import com.google.devtools.ksp.symbol.Variance

/**
 * Whether [expected] takes a [value] for some choice of its type parameters. The class running the test
 * makes that choice, and may not be in this module, so only a value that no choice takes is a mistake.
 */
internal fun Resolver.canTake(expected: KSType, value: KSType): Boolean {
    if (expected.isAssignableFrom(value)) return true
    return expected.mentionsTypeParameter() && requirementsOf(expected).all { required ->
        val type = if (value.mentionsTypeParameter()) readOnlyIfJava(required).starProjection() else required
        type.makeNotNullable().isAssignableFrom(value)
    }
}

private fun KSType.mentionsTypeParameter(): Boolean =
    declaration is KSTypeParameter || arguments.any { it.mentionsTypeParameter() }

private fun KSTypeArgument.mentionsTypeParameter(): Boolean = type?.resolve()?.mentionsTypeParameter() == true

/**
 * What every value of [type] is, whatever its type parameters stand for: with `T : Number`, a `Number` for
 * `T`, and a `List<*>` and `List<out Number>` for `List<T>`. A bound can mention its own type parameter, as
 * in `T : Comparable<T>`, so one that's already being [resolved] adds nothing.
 */
private fun Resolver.requirementsOf(type: KSType, resolved: Set<KSDeclaration> = emptySet()): List<KSType> {
    if (!type.mentionsTypeParameter()) return listOf(type)
    val declaration = type.declaration
    val requirements = when (declaration) {
        in resolved -> emptyList()
        is KSTypeParameter -> declaration.bounds.toList().flatMap { requirementsOf(it.resolve(), resolved + declaration) }
        is KSTypeAlias -> requirementsOf(declaration.type.resolve(), resolved + declaration)
        else -> genericRequirementsOf(readOnlyIfJava(type), resolved)
    }
    return if (type.nullability == Nullability.NOT_NULL) requirements else requirements.map { it.makeNullable() }
}

private fun Resolver.genericRequirementsOf(type: KSType, resolved: Set<KSDeclaration>): List<KSType> {
    val open = type.arguments.zip(type.starProjection().arguments) { argument, star ->
        if (argument.mentionsTypeParameter()) star else argument
    }
    val bounded = type.arguments.zip(type.declaration.typeParameters).flatMapIndexed { index, (argument, parameter) ->
        if (!argument.mentionsTypeParameter() || Variance.CONTRAVARIANT in listOf(argument.variance, parameter.variance)) {
            emptyList()
        } else {
            requirementsOf(argument.type!!.resolve(), resolved).map { required ->
                val bound = getTypeArgument(createKSTypeReferenceFromKSType(required), Variance.COVARIANT)
                open.take(index) + bound + open.drop(index + 1)
            }
        }
    }
    return (listOf(open) + bounded).map(type::replace)
}

/** Java's `List` is also a read-only Kotlin one, but KSP makes it a `MutableList` when it replaces its arguments. */
@OptIn(KspExperimental::class)
private fun Resolver.readOnlyIfJava(type: KSType): KSType =
    type.declaration.qualifiedName
        ?.let { mapKotlinNameToJava(it) }
        ?.let { mapJavaNameToKotlin(it) }
        ?.let { getClassDeclarationByName(it) }
        ?.asType(type.arguments)
        ?.takeIf { type.isAssignableFrom(it) }
        ?: type
