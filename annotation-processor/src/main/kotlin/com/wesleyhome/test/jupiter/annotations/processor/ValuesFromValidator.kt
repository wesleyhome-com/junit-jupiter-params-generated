package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.getFunctionDeclarationsByName
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeAlias
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.symbol.Variance
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.validation.ValuesFromReference
import java.util.Locale

/**
 * Applies the checks the extension makes when the test runs, so a misnamed or mistyped function
 * fails the build instead of the test run.
 */
internal class ValuesFromValidator(private val resolver: Resolver) {

    fun validate(parameter: KSValueParameter, raw: String): List<String> {
        val parameterName = parameter.name?.asString() ?: return emptyList()
        val reference = ValuesFromReference.parse(raw, parameterName)
            ?: return listOf(ValuesFromReference.malformed(raw, parameterName))
        val function = when (val lookup = lookUp(parameter, reference)) {
            is Lookup.Found -> lookup.function
            is Lookup.Problem -> return listOf(lookup.message)
        }
        val arguments = argumentsOf(function)
        if (arguments != 0) {
            return listOf(reference.takesArguments(arguments))
        }
        val returned = function.returnType?.resolve() ?: return emptyList()
        return checkReturnType(returned, parameter, reference)
    }

    private sealed interface Lookup {
        class Found(val function: KSFunctionDeclaration) : Lookup
        class Problem(val message: String) : Lookup
    }

    private fun lookUp(parameter: KSValueParameter, reference: ValuesFromReference): Lookup {
        if (reference.className == null) {
            val testClass = (parameter.parent as? KSFunctionDeclaration)?.parentDeclaration as? KSClassDeclaration
                ?: return Lookup.Problem(reference.missingFunction("the test class"))
            return lookUpInClass(testClass, reference)
        }
        return reference.findClass { binaryName ->
            classNamed(binaryName)?.let { lookUpInClass(it, reference) } ?: lookUpInFile(binaryName, reference)
        } ?: Lookup.Problem(reference.missingClass())
    }

    private fun lookUpInClass(owner: KSClassDeclaration, reference: ValuesFromReference): Lookup {
        nearest(reference, callableFunctions(owner))?.let { return Lookup.Found(it) }
        val instanceFunction = nearest(reference, scopesOf(owner).map { it.getDeclaredFunctions() })
        return Lookup.Problem(
            if (instanceFunction != null) {
                reference.instanceFunction()
            } else {
                reference.missingFunction(owner.simpleName.asString())
            }
        )
    }

    /** Returns `null` when no file's top-level functions and properties compile into [binaryName]. */
    private fun lookUpInFile(binaryName: String, reference: ValuesFromReference): Lookup? {
        val callables = topLevelCallablesOf(binaryName)
        if (callables.isEmpty()) return null
        return nearest(reference, sequenceOf(callables.asSequence().filterIsInstance<KSFunctionDeclaration>()))
            ?.let { Lookup.Found(it) }
            ?: Lookup.Problem(reference.missingFunction(binaryName.substringAfterLast('.')))
    }

    @OptIn(KspExperimental::class)
    private fun topLevelCallablesOf(binaryName: String): List<KSDeclaration> {
        val fileClass = withoutDollarSigns(binaryName)
        val callables = resolver.getDeclarationsFromPackage(binaryName.substringBeforeLast('.', ""))
            .mapNotNull { declaration -> ownerOf(declaration)?.let { TopLevelCallable(declaration, it) } }
            .toList()
        return callables.filter { it.owner == fileClass || isPartOfMultifileClass(it, fileClass) }
            .ifEmpty { callables.filter { mayBePartOfMultifileClass(it, fileClass) } }
            .map { it.declaration }
    }

    private class TopLevelCallable(val declaration: KSDeclaration, val owner: String)

    @OptIn(KspExperimental::class)
    private fun ownerOf(declaration: KSDeclaration): String? =
        when (declaration) {
            is KSFunctionDeclaration -> resolver.getOwnerJvmClassName(declaration)
            is KSPropertyDeclaration -> resolver.getOwnerJvmClassName(declaration)
            else -> null
        }?.let(::withoutDollarSigns)

    /**
     * From 2.3.16 on, KSP puts a dot for each `$` in the class name of another module's file. Comparing
     * names this way confuses no two classes of a package, since a class name has no dots of its own.
     */
    private fun withoutDollarSigns(className: String): String = className.replace('$', '.')

    /**
     * A `@file:JvmMultifileClass` compiles into `Name`, which callers see, and a hidden `Name__FileKt`
     * for each file, which a reference can name too. KSP gives `Name` as the owner of a function in
     * this module's file. For another module's it gives `Name__FileKt` before 2.3.16, and `Name` since.
     */
    private fun isPartOfMultifileClass(callable: TopLevelCallable, fileClass: String): Boolean {
        val file = callable.declaration.containingFile ?: return callable.owner.startsWith("${fileClass}__")
        return file.annotations.any { it.shortName.asString() == JvmMultifileClass::class.simpleName } &&
            fileClass == "${callable.owner}__${defaultClassNameOf(file)}"
    }

    /** When KSP gives only `Name`, any `Name__` class may be the hidden one, and the test run finds out. */
    private fun mayBePartOfMultifileClass(callable: TopLevelCallable, fileClass: String): Boolean =
        callable.declaration.containingFile == null &&
            fileClass.startsWith("${callable.owner}__") &&
            !kspGivesHiddenClasses

    /** KSP gives 2.0 as its own version in every release, so this asks about a function in a hidden class. */
    private val kspGivesHiddenClasses: Boolean by lazy {
        resolver.getFunctionDeclarationsByName("kotlin.collections.emptyList", includeTopLevel = true)
            .any { "__" in ownerOf(it).orEmpty() }
    }

    private fun defaultClassNameOf(file: KSFile): String {
        val name = file.fileName.substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{Digit}]"), "_")
        val start = if (Character.isJavaIdentifierStart(name.first())) name.take(1).uppercase(Locale.ENGLISH) else "_${name.first()}"
        return start + name.drop(1) + "Kt"
    }

    /**
     * KSP finds a class by its Kotlin name, and a `$` in the JVM's may separate a nested class or be
     * part of a name. It fails on a name with an empty part, such as `com.example.`.
     */
    private fun classNamed(binaryName: String): KSClassDeclaration? {
        val dollarSigns = binaryName.indices.filter { binaryName[it] == '$' }
        return (dollarSigns + binaryName.length).firstNotNullOfOrNull { end ->
            binaryName.substring(0, end)
                .takeUnless { "" in it.split('.') }
                ?.let { resolver.getClassDeclarationByName(resolver.getKSNameFromString(it)) }
                ?.takeIf { it.parentDeclaration == null }
                ?.let { nestedClass(it, binaryName.substring(end)) }
        }
    }

    /** Follows [path], such as `$Nested$Deep`, down from [type]. */
    private fun nestedClass(type: KSClassDeclaration, path: String): KSClassDeclaration? {
        if (path.isEmpty()) return type
        return type.declarations.filterIsInstance<KSClassDeclaration>().firstNotNullOfOrNull { nested ->
            val step = "$" + nested.simpleName.asString()
            if (path.startsWith(step)) nestedClass(nested, path.removePrefix(step)) else null
        }
    }

    /**
     * The extension calls the overload that takes no arguments, so that is the one to check. Without
     * one, the error names the fewest arguments any overload takes, as the extension's does.
     */
    private fun nearest(
        reference: ValuesFromReference,
        scopes: Sequence<Sequence<KSFunctionDeclaration>>
    ): KSFunctionDeclaration? =
        reference.findFunction { name ->
            scopes.firstNotNullOfOrNull { functions ->
                functions.filter { it.simpleName.asString() == name }.minByOrNull { argumentsOf(it) }
            }
        }

    /** An extension function's receiver is one more argument in the compiled method. */
    private fun argumentsOf(function: KSFunctionDeclaration): Int =
        function.parameters.size + if (function.extensionReceiver != null) 1 else 0

    private fun checkReturnType(
        returned: KSType,
        parameter: KSValueParameter,
        reference: ValuesFromReference
    ): List<String> {
        val declared = returned.declaration.qualifiedName?.asString()
        val element = when {
            declared in PRIMITIVE_ARRAYS -> PRIMITIVE_ARRAYS.getValue(declared!!)(resolver)
            isOneOf(returned, ITERABLE, SEQUENCE, ARRAY) -> returned.arguments.singleOrNull()?.type?.resolve()
            else -> return listOf(reference.wrongReturnType(nameOf(returned.declaration)))
        }
        if (element == null || element.declaration is KSTypeParameter) {
            return emptyList()
        }
        val expected = parameter.type.resolve()
        if (!resolver.canTake(expected.makeNotNullable(), element.makeNotNullable())) {
            return listOf(reference.wrongElementType(nameOf(element), nameOf(expected)))
        }
        val nullable = expected.isMarkedNullable ||
            parameter.annotations.any { it.shortName.asString() == WithNull::class.simpleName }
        if (element.isMarkedNullable && !nullable) {
            return listOf(reference.nullableElements())
        }
        return emptyList()
    }

    /** An array is named with its elements' type, as `Array<out Number>`, and any other type by its class alone. */
    private fun nameOf(type: KSType): String =
        if (type.declaration.qualifiedName?.asString() == ARRAY) nameWithArguments(type) else nameOf(type.declaration)

    private fun nameWithArguments(type: KSType): String {
        val arguments = type.arguments.joinToString(", ") { argument ->
            val element = argument.type?.resolve()
            when {
                element == null || argument.variance == Variance.STAR -> "*"
                else -> "${argument.variance.label} ${nameWithArguments(element)}".trim() + if (element.isMarkedNullable) "?" else ""
            }
        }
        val name = nameOf(type.declaration)
        return if (arguments.isEmpty()) name else "$name<$arguments>"
    }

    /** KSP gives an anonymous class no name, so it's named after what it extends or implements, as the test run does. */
    private fun nameOf(declaration: KSDeclaration): String =
        declaration.name.ifEmpty {
            val supertypes = (declaration as KSClassDeclaration).superTypes.map { supertype ->
                generateSequence(supertype.resolve().declaration) { (it as? KSTypeAlias)?.type?.resolve()?.declaration }.last()
            }.toList()
            val superclass = supertypes.firstOrNull {
                it is KSClassDeclaration && it.classKind == ClassKind.CLASS && it.qualifiedName?.asString() != ANY
            }
            "anonymous ${(superclass ?: supertypes.first()).name}"
        }

    private fun isOneOf(type: KSType, vararg names: String): Boolean = names.any { name ->
        resolver.getClassDeclarationByName(resolver.getKSNameFromString(name))
            ?.asStarProjectedType()
            ?.isAssignableFrom(type) == true
    }

    private companion object {
        const val ITERABLE = "kotlin.collections.Iterable"
        const val SEQUENCE = "kotlin.sequences.Sequence"
        const val ARRAY = "kotlin.Array"
        const val ANY = "kotlin.Any"

        val PRIMITIVE_ARRAYS: Map<String, (Resolver) -> KSType> = mapOf(
            "kotlin.BooleanArray" to { it.builtIns.booleanType },
            "kotlin.ByteArray" to { it.builtIns.byteType },
            "kotlin.CharArray" to { it.builtIns.charType },
            "kotlin.ShortArray" to { it.builtIns.shortType },
            "kotlin.IntArray" to { it.builtIns.intType },
            "kotlin.LongArray" to { it.builtIns.longType },
            "kotlin.FloatArray" to { it.builtIns.floatType },
            "kotlin.DoubleArray" to { it.builtIns.doubleType }
        )
    }
}
