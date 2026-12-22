package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSValueArgument
import com.google.devtools.ksp.symbol.Origin
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest

/** What a filter's name has after its test's, as in `<test>_filter` or `<test>_filter_<rule>`. */
internal const val FILTER_SUFFIX: String = "_filter"

internal val KSDeclaration.name: String get() = simpleName.asString()

/** The generated tests [type] runs, its own and those it inherits. */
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
    annotation: KSAnnotation
) {
    val name: String = function.name

    private val listedFilters: KSValueArgument? = annotation.arguments.firstOrNull { it.name?.asString() == "filters" }

    /** Where filters are looked for by the test's name. An enclosing class with a test of that name keeps its own. */
    val searched: List<KSClassDeclaration> =
        listOf(running) + enclosingClassesOf(running).drop(1).takeWhile { !it.hasTestNamed(name) }

    private val inReach: List<KSFunctionDeclaration> by lazy { searched.flatMap { declaredFunctionsOf(it) } }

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

    /** Whether `filters = [...]` lists one of [names], or might: KSP leaves out a constant it can't evaluate. */
    fun mightList(names: List<String>): Boolean {
        val listed = listedFilters?.value.let { it as? List<*> ?: listOf(it) }
        return listed.any { it in names } || (listed.isEmpty() && listedFilters?.origin == Origin.KOTLIN)
    }

    /** Whether each parameter of [filter] is one of the test's, by name and type. */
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

/** Whether JUnit runs [this] as a test of any kind, `@GeneratedParametersTest` or not. */
internal fun KSFunctionDeclaration.isTest(): Boolean = annotations.any { it.isTestable(emptySet()) }

/** JUnit's test annotations, and those made from them, all carry `@Testable`. */
private fun KSAnnotation.isTestable(seen: Set<KSClassDeclaration>): Boolean {
    val type = classOf(annotationType.resolve()) ?: return false
    return type.qualifiedName?.asString() == TESTABLE ||
        type !in seen && type.annotations.any { it.isTestable(seen + type) }
}

private val GENERATED_TEST = GeneratedParametersTest::class.qualifiedName

private const val TESTABLE = "org.junit.platform.commons.annotation.Testable"
