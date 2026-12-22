package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.symbol.FileLocation
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSValueArgument
import com.google.devtools.ksp.symbol.Origin
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import java.io.File

internal const val FILTER_SUFFIX: String = "_filter"

internal val KSDeclaration.name: String get() = simpleName.asString()

internal fun generatedTestsOf(type: KSClassDeclaration): List<GeneratedTest> =
    supertypesOf(type).flatMap { it.getDeclaredFunctions() }.mapNotNull { function ->
        function.annotations
            .firstOrNull { classOf(it.annotationType.resolve())?.qualifiedName?.asString() == GENERATED_TEST }
            ?.let { GeneratedTest(function, type, it) }
    }.toList()

/** A test as [running] runs it, which finds its filters as `GeneratedParametersTestMethodContext` in the extension does. */
internal class GeneratedTest(
    val function: KSFunctionDeclaration,
    val running: KSClassDeclaration,
    private val annotation: KSAnnotation
) {
    val name: String = function.name

    private val filtersArgument: KSValueArgument? =
        annotation.arguments.firstOrNull { it.name?.asString() == "filters" && it.origin != Origin.SYNTHETIC }

    private val listedFilters: List<Any?> =
        filtersArgument?.let { it.value as? List<*> ?: listOf(it.value) }.orEmpty()

    private val inReach: List<KSFunctionDeclaration> by lazy {
        val enclosing = enclosingClassesOf(running).drop(1).takeWhile { !it.hasTestNamed(name) }
        (sequenceOf(running) + enclosing).flatMap { declaredFunctionsOf(it) }.toList()
    }

    val isInherited: Boolean get() = function.parentDeclaration != running

    fun reaches(filter: KSFunctionDeclaration): Boolean = filter in inReach

    fun isFilteredBy(filterName: String): Boolean = isNamedIn(filterName) && inReach.any { it.name == filterName }

    fun isNamedIn(filterName: String): Boolean =
        filterName == "$name$FILTER_SUFFIX" || filterName.startsWith("$name${FILTER_SUFFIX}_")

    /** Whether `filters = [...]` finds [filter] by its name: the nearest class with a function of that name decides. */
    fun findsByName(filter: KSFunctionDeclaration): Boolean =
        callableFunctions(running)
            .map { group -> group.filter { it.name == filter.name }.toList() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
            .contains(filter)

    fun mightList(names: List<String>): Boolean =
        listedFilters.any { it in names || it !is String } || leavesOutFilters()

    /** In Kotlin, KSP drops an element it can't evaluate, such as `" a_filter ".trim()`. Only the source still has it. */
    private fun leavesOutFilters(): Boolean {
        if (filtersArgument == null || function.origin != Origin.KOTLIN) return false
        val location = annotation.location as? FileLocation ?: return true
        val source = File(location.filePath).readLines().drop(location.lineNumber - 1).joinToString("\n")
        val written = FILTERS_LIST.find(source)?.groupValues?.last()?.split(',')?.count { it.isNotBlank() }
        return written != listedFilters.size
    }

    fun fits(filter: KSFunctionDeclaration): Boolean {
        val types = function.asMemberOf(running.asStarProjectedType()).parameterTypes
        val generated = function.parameters.map { it.name?.asString() }.zip(types).toMap()
        return filter.parameters.isNotEmpty() && filter.parameters.all { parameter ->
            generated[parameter.name?.asString()]?.let { parameter.type.resolve().isAssignableFrom(it) } == true
        }
    }

    private fun KSClassDeclaration.hasTestNamed(name: String): Boolean =
        declaredFunctionsOf(this).any { it.name == name && it.isTest() }
}

internal fun KSFunctionDeclaration.isTest(): Boolean = annotations.any { it.isTestable(emptySet()) }

/** JUnit's test annotations, and those made from them, all carry `@Testable`. */
private fun KSAnnotation.isTestable(seen: Set<KSClassDeclaration>): Boolean {
    val type = classOf(annotationType.resolve()) ?: return false
    return type.qualifiedName?.asString() == TESTABLE ||
        type !in seen && type.annotations.any { it.isTestable(seen + type) }
}

private val GENERATED_TEST = GeneratedParametersTest::class.qualifiedName

private const val TESTABLE = "org.junit.platform.commons.annotation.Testable"

private val FILTERS_LIST = Regex("""\bfilters\s*=\s*\[([^\]]*)\]""")
