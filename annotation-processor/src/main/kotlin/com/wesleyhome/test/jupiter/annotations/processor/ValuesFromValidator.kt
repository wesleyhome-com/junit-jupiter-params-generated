package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.KSValueParameter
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
    private fun topLevelCallablesOf(fileClass: String): List<KSDeclaration> =
        resolver.getDeclarationsFromPackage(fileClass.substringBeforeLast('.', "")).filter { declaration ->
            val owner = when (declaration) {
                is KSFunctionDeclaration -> resolver.getOwnerJvmClassName(declaration)
                is KSPropertyDeclaration -> resolver.getOwnerJvmClassName(declaration)
                else -> null
            }
            owner != null && (owner == fileClass || isPartOfMultifileClass(declaration.containingFile, owner, fileClass))
        }.toList()

    /**
     * A `@file:JvmMultifileClass` compiles into `Name`, which callers see, and a hidden `Name__FileKt`
     * for each file, which a reference can name too. KSP gives `Name` as the owner of a function in
     * this module's [file], and `Name__FileKt` as the owner of another module's.
     */
    private fun isPartOfMultifileClass(file: KSFile?, owner: String, fileClass: String): Boolean =
        if (file == null) {
            owner.startsWith("${fileClass}__")
        } else {
            file.annotations.any { it.shortName.asString() == JvmMultifileClass::class.simpleName } &&
                fileClass == "${owner}__${defaultClassNameOf(file)}"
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
            else -> return listOf(reference.wrongReturnType(returned.declaration.simpleName.asString()))
        }
        if (element == null || element.declaration is KSTypeParameter) {
            return emptyList()
        }
        val expected = parameter.type.resolve()
        if (!resolver.canTake(expected.makeNotNullable(), element.makeNotNullable())) {
            return listOf(
                reference.wrongElementType(element.declaration.simpleName.asString(), expected.declaration.simpleName.asString())
            )
        }
        val nullable = expected.isMarkedNullable ||
            parameter.annotations.any { it.shortName.asString() == WithNull::class.simpleName }
        if (element.isMarkedNullable && !nullable) {
            return listOf(reference.nullableElements())
        }
        return emptyList()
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
