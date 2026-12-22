package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.findActualType
import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeAlias
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.Origin

/**
 * The classes the extension looks for a function in, nearest first: [type] with its superclasses, then
 * its interfaces, then the same for each class enclosing it.
 */
internal fun scopesOf(type: KSClassDeclaration): Sequence<KSClassDeclaration> =
    enclosingClassesOf(type).flatMap { supertypesOf(it) }

/**
 * What can be called before the test instance exists, one group for each class that can have it. The
 * order has to stay the one in the extension's `StaticFunctions.kt`, since the first group with a
 * function of the name is the one used. That's why the members of an object the extension can't read
 * directly come last, after those of its supertypes.
 */
internal fun callableFunctions(type: KSClassDeclaration): Sequence<Sequence<KSFunctionDeclaration>> =
    scopesOf(type).map { callableIn(it) } +
        sequenceOf(if (type.isHiddenObject()) type.getDeclaredFunctions() else emptySequence())

/** Static methods, an object's members and a companion's members. */
private fun callableIn(type: KSClassDeclaration): Sequence<KSFunctionDeclaration> {
    val own = type.getDeclaredFunctions()
        .filter { (type.classKind == ClassKind.OBJECT && !type.isHiddenObject()) || it.isStaticIn(type) }
    return own + companionFunctionsOf(type)
}

/** Every function declared on [type], its supertypes and their companion objects, callable or not. */
internal fun declaredFunctionsOf(type: KSClassDeclaration): Sequence<KSFunctionDeclaration> =
    supertypesOf(type).flatMap { it.getDeclaredFunctions() + companionFunctionsOf(it) }

private fun companionFunctionsOf(type: KSClassDeclaration): Sequence<KSFunctionDeclaration> =
    type.declarations
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.isCompanionObject }
        .flatMap { it.getDeclaredFunctions() }

/** A private object's `INSTANCE` can't be read without forcing access, and a companion has none. */
private fun KSClassDeclaration.isHiddenObject(): Boolean =
    classKind == ClassKind.OBJECT && (isCompanionObject || isPrivate())

/** `@JvmStatic` in a companion object makes the static method in the class around it. */
private fun KSFunctionDeclaration.isStaticIn(type: KSClassDeclaration): Boolean =
    Modifier.JAVA_STATIC in modifiers ||
        (!type.isCompanionObject && annotations.any { it.shortName.asString() == JvmStatic::class.simpleName })

/** [type], then the class enclosing it for as long as it is an inner class. */
internal fun enclosingClassesOf(type: KSClassDeclaration): Sequence<KSClassDeclaration> =
    generateSequence(type) { nested -> (nested.parentDeclaration as? KSClassDeclaration)?.takeIf { nested.isInner() } }

/** KSP doesn't mark an inner class in Java source `INNER`; it marks the nested ones that aren't. */
private fun KSClassDeclaration.isInner(): Boolean =
    Modifier.INNER in modifiers || (origin == Origin.JAVA && Modifier.JAVA_STATIC !in modifiers)

internal fun supertypesOf(type: KSClassDeclaration): Sequence<KSClassDeclaration> {
    val classes = generateSequence(type) { it.directSupertypes(ClassKind.CLASS).firstOrNull() }
        .takeWhile { it.qualifiedName?.asString() != "kotlin.Any" }
    return classes + classes.flatMap { interfacesOf(it) }
}

private fun interfacesOf(type: KSClassDeclaration): Sequence<KSClassDeclaration> =
    type.directSupertypes(ClassKind.INTERFACE).flatMap { sequenceOf(it) + interfacesOf(it) }

private fun KSClassDeclaration.directSupertypes(kind: ClassKind): Sequence<KSClassDeclaration> =
    superTypes
        .mapNotNull { classOf(it.resolve()) }
        .filter { it.classKind == kind }

/** The class [type] names, directly or through a type alias. */
internal fun classOf(type: KSType): KSClassDeclaration? =
    type.declaration.let { if (it is KSTypeAlias) it.findActualType() else it as? KSClassDeclaration }

/** The classes among [declarations], and those nested in them. */
internal fun classesIn(declarations: Sequence<KSDeclaration>): Sequence<KSClassDeclaration> =
    declarations.filterIsInstance<KSClassDeclaration>().flatMap { sequenceOf(it) + classesIn(it.declarations) }
