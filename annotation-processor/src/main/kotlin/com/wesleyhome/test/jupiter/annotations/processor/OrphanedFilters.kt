package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.isJavaPackagePrivate
import com.google.devtools.ksp.isOpen
import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.Origin
import java.io.File

/**
 * Finds the functions in [file] that are meant as filters but that no test will ever use. The extension
 * says nothing about those, so renaming a test would otherwise drop its filters unnoticed.
 *
 * Some builds treat warnings as errors, so a function is only reported if it could filter a test in this
 * file, and if every test that might be using it is in sight.
 */
internal class OrphanedFilters(private val resolver: Resolver, private val file: KSFile) {

    class Orphan(val function: KSFunctionDeclaration, val message: String)

    private val classes: List<KSClassDeclaration> = classesIn(file.declarations).toList()

    private val functions: List<KSFunctionDeclaration> =
        (listOf(file) + classes).flatMap { it.declarations.filterIsInstance<KSFunctionDeclaration>() }

    private val candidates: List<KSFunctionDeclaration> = functions.filter { FILTER_NAME.matches(it.name) }

    private val tests: List<GeneratedTest> by lazy {
        classes.flatMap { generatedTestsOf(it) }.sortedBy { it.isInherited }
    }

    private val source: String by lazy { File(file.filePath).readText() }

    /** Whether a type that decides the answer isn't there, as when another processor has yet to generate it. */
    fun lackTypes(): Boolean = candidates.isNotEmpty() && (
        classes.flatMap { supertypesOf(it) }.any { type -> type.superTypes.any { it.resolve().isError } } ||
            candidates.flatMap { it.parameters }.any { it.type.resolve().isError }
        )

    fun find(): List<Orphan> {
        val unused = candidates
            .filter { it.couldFilter() && !it.isTest() && !isReferredTo(it) }
            .mapNotNull { function -> testsInSightOf(function)?.let { function to it } }
            .toMap()
            .filterNot { (function, inSight) -> isUsed(function, inSight) }
        val misplaced = unused.keys.mapNotNull { function -> misplacement(function)?.let { Orphan(function, it) } }
        return misplaced + misnamed(unused - misplaced.map { it.function }.toSet())
    }

    /** An override may be called through the function it overrides, whose name says nothing about a test. */
    private fun KSFunctionDeclaration.couldFilter(): Boolean =
        returnType?.resolve()?.declaration?.qualifiedName?.asString() == "kotlin.Boolean" &&
            extensionReceiver == null &&
            Modifier.SUSPEND !in modifiers &&
            Modifier.OVERRIDE !in modifiers

    /** KSP doesn't say what calls a function, so this looks for its name in the source, besides where it's declared. */
    private fun isReferredTo(function: KSFunctionDeclaration): Boolean {
        val mentions = Regex("(?<![\\p{L}\\p{N}_])${Regex.escape(function.name)}(?![\\p{L}\\p{N}_])")
        return mentions.findAll(source).count() > functions.count { it.name == function.name }
    }

    @OptIn(KspExperimental::class)
    private fun isUsed(function: KSFunctionDeclaration, inSight: List<GeneratedTest>): Boolean {
        val names = listOfNotNull(function.name, resolver.getJvmName(function))
        return (inSight + tests).any { it.mightList(names) } ||
            inSight.any { it.isNamedIn(function.name) && it.reaches(function) }
    }

    /** The tests run by the classes that find [function], or null if some of those could be out of sight. */
    private fun testsInSightOf(function: KSFunctionDeclaration): List<GeneratedTest>? {
        val owner = function.parentDeclaration as? KSClassDeclaration ?: return emptyList()
        val holder = if (owner.isCompanionObject) owner.parentDeclaration as KSClassDeclaration else owner
        return withSubclasses(holder)
            ?.flatMap { type -> classesIn(sequenceOf(type)).filter { type in enclosingClassesOf(it) } }
            ?.flatMap { generatedTestsOf(it) }
    }

    /**
     * Null if [type] could have subclasses in another module, or in a file that KSP leaves out of an
     * incremental build. A package's classes include those of the files it leaves out.
     */
    @OptIn(KspExperimental::class)
    private fun withSubclasses(type: KSClassDeclaration): List<KSClassDeclaration>? {
        if (!type.isOpen()) return listOf(type)
        if (!type.isHiddenOutsideItsPackage()) return null
        val subclasses = classesIn(resolver.getDeclarationsFromPackage(file.packageName.asString()))
            .filter { it != type && type in supertypesOf(it) }
            .toList()
        return (listOf(type) + subclasses).takeIf { all -> all.none { it.isOpen() && !it.isHiddenOutsideItsPackage() } }
    }

    private fun KSClassDeclaration.isHiddenOutsideItsPackage(): Boolean = isPrivate() || isJavaPackagePrivate()

    /** The message for a function named after a test that doesn't look for filters where it's declared. */
    private fun misplacement(function: KSFunctionDeclaration): String? {
        val test = tests.firstOrNull {
            it.isNamedIn(function.name) && !it.isFilteredBy(function.name) && it.fits(function)
        } ?: return null
        val advice = placementAdvice(function, test) ?: return null
        return "[${function.name}] looks like a filter for [${test.name}] in ${test.running.name}, but filters for " +
            "that test aren't looked for where it's declared, so it filters nothing. $advice"
    }

    /** An inherited test isn't told to list a filter, because its other subclasses would then look for it too. */
    private fun placementAdvice(function: KSFunctionDeclaration, test: GeneratedTest): String? {
        val outermost = enclosingClassesOf(test.running).last()
        return when {
            test.findsByName(function) -> "Add ${listing(function, test)} to that test.".takeUnless { test.isInherited }
            outermost !in test.searched || outermost.classKind == ClassKind.OBJECT -> null
            outermost.origin == Origin.JAVA -> "Make it a static method of ${outermost.name}."
            else -> "Move it to the companion object of ${outermost.name}."
        }
    }

    /**
     * Functions named after no test, although one that would find them has their parameters. A name that
     * goes on after `_filter` could be a helper's, such as `is_filter_enabled`, so it takes two that start
     * alike, as the filters of one test do.
     */
    private fun misnamed(unused: Map<KSFunctionDeclaration, List<GeneratedTest>>): List<Orphan> {
        val fitting = unused.mapNotNull { (function, inSight) ->
            inSight
                .firstOrNull { it.reaches(function) && it.findsByName(function) && it.fits(function) }
                ?.let { function to it }
        }
        val namesByTest = fitting.map { it.first.name }.distinct().groupBy { testNameIn(it) }
        return fitting
            .filter { (function) ->
                function.name.endsWith(FILTER_SUFFIX) || namesByTest.getValue(testNameIn(function.name)).size > 1
            }
            .map { (function, test) -> Orphan(function, misnaming(function, test)) }
    }

    private fun misnaming(function: KSFunctionDeclaration, test: GeneratedTest): String {
        val missingTest = testNameIn(function.name)
        val renamed = test.name + function.name.removePrefix(missingTest)
        val suggestion = if (test.isFilteredBy(renamed)) "${renamed}_$missingTest" else renamed
        val orListed = if (test.isInherited) "" else ", or add ${listing(function, test)} to that test"
        return "[${function.name}] looks like a filter, but there's no @GeneratedParametersTest named " +
            "[$missingTest] that would use it, so it filters nothing. Rename it after the test it filters, " +
            "such as [$suggestion]$orListed."
    }

    private fun listing(function: KSFunctionDeclaration, test: GeneratedTest): String =
        if (test.function.origin == Origin.JAVA) "filters = {\"${function.name}\"}" else "filters = [\"${function.name}\"]"

    private fun testNameIn(filterName: String): String = FILTER_NAME.matchEntire(filterName)!!.groupValues[1]

    private companion object {
        val FILTER_NAME = Regex("(.+?)$FILTER_SUFFIX(_.+)?")

        fun classesIn(declarations: Sequence<KSDeclaration>): Sequence<KSClassDeclaration> =
            declarations.filterIsInstance<KSClassDeclaration>().flatMap { sequenceOf(it) + classesIn(it.declarations) }
    }
}
