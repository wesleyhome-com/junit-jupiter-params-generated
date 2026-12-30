package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.isAbstract
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.Origin
import java.io.File

/**
 * Finds the functions in [file] that are meant as filters but that no test uses. Some builds treat
 * warnings as errors, so it reports nothing that 4.1.3 didn't. [classesInSight] is only read for a filter
 * that no test of its own class uses, because going through them resolves the supertypes of each.
 */
internal class OrphanedFilters(
    private val resolver: Resolver,
    private val file: KSFile,
    private val classesInSight: Sequence<KSClassDeclaration>
) {

    class Orphan(val function: KSFunctionDeclaration, val message: String)

    private val classes: List<KSClassDeclaration> = classesIn(file.declarations).toList()

    private val functions: List<KSFunctionDeclaration> =
        (listOf(file) + classes).flatMap { it.declarations.filterIsInstance<KSFunctionDeclaration>() }

    private val candidates: List<KSFunctionDeclaration> =
        functions.filter { it.parentDeclaration != null && FILTER_NAME.matches(it.name) }

    private val source: String by lazy { File(file.filePath).readText() }

    fun lackTypes(): Boolean = candidates.isNotEmpty() && (
        classes.flatMap { supertypesOf(it) }.any { type -> type.superTypes.any { it.resolve().isError } } ||
            candidates.flatMap { it.parameters }.any { it.type.resolve().isError }
        )

    fun find(): List<Orphan> = candidates
        .filter { it.couldFilter() && !it.isTest() && !isReferredTo(it) }
        .mapNotNull { function -> warningAbout(function)?.let { Orphan(function, it) } }

    private fun KSFunctionDeclaration.couldFilter(): Boolean =
        returnType?.resolve()?.declaration?.qualifiedName?.asString() == "kotlin.Boolean" &&
            extensionReceiver == null &&
            Modifier.SUSPEND !in modifiers &&
            Modifier.OVERRIDE !in modifiers

    /** KSP doesn't show calls, so this looks for the function's name in the source, besides where it's declared. */
    private fun isReferredTo(function: KSFunctionDeclaration): Boolean {
        val mentions = Regex("(?<![\\p{L}\\p{N}_])${Regex.escape(function.name)}(?![\\p{L}\\p{N}_])")
        return mentions.findAll(source).count() > functions.count { it.name == function.name }
    }

    private fun warningAbout(function: KSFunctionDeclaration): String? {
        val owner = function.parentDeclaration as KSClassDeclaration
        val holder = if (owner.isCompanionObject) owner.parentDeclaration as KSClassDeclaration else owner
        val isFoundInHolder = generatedTestsOf(holder).any { !it.isInherited && it.findsByName(function) }
        if (!isFoundInHolder || holder.isAbstract() || Modifier.SEALED in holder.modifiers) return null
        val inSight = testsInSightOf(holder)
        if (isUsed(function, inSight)) return null
        val advice = adviceFor(function, holder, inSight) ?: return null
        return "[${function.name}] looks like a filter, but there's no @GeneratedParametersTest named " +
            "[${testNameIn(function.name)}] that would use it, so it filters nothing. $advice"
    }

    /** Subclasses count even if [holder] is final here, because KSP doesn't see what the all-open plugin opens. */
    private fun testsInSightOf(holder: KSClassDeclaration): Sequence<GeneratedTest> =
        (sequenceOf(holder) + classesInSight.filter { it != holder && holder in supertypesOf(it) })
            .flatMap { type -> classesIn(sequenceOf(type)).filter { type in enclosingClassesOf(it) } }
            .flatMap { generatedTestsOf(it) }

    @OptIn(KspExperimental::class)
    private fun isUsed(function: KSFunctionDeclaration, inSight: Sequence<GeneratedTest>): Boolean {
        val names = listOfNotNull(function.name, resolver.getJvmName(function))
        return inSight.any { it.mightList(names) || (it.isNamedIn(function.name) && it.reaches(function)) }
    }

    private fun adviceFor(
        function: KSFunctionDeclaration,
        holder: KSClassDeclaration,
        inSight: Sequence<GeneratedTest>
    ): String? {
        val namesake = classes.flatMap { generatedTestsOf(it) }
            .firstOrNull { it.isNamedIn(function.name) && it.fits(function) }
        if (namesake != null) {
            return "[${namesake.name}] in ${namesake.running.name} doesn't look for filters in ${holder.name}."
        }
        return inSight
            .firstOrNull { it.reaches(function) && it.findsByName(function) && it.fits(function) }
            ?.let { renaming(function, it) }
    }

    /** An inherited test isn't told to list a filter, because its other subclasses would then look for it too. */
    private fun renaming(function: KSFunctionDeclaration, test: GeneratedTest): String {
        val missingTest = testNameIn(function.name)
        val renamed = test.name + function.name.removePrefix(missingTest)
        val suggestion = if (test.isFilteredBy(renamed)) "${renamed}_$missingTest" else renamed
        val list = if (test.function.origin == Origin.JAVA) "{\"${function.name}\"}" else "[\"${function.name}\"]"
        val orListed = if (test.isInherited) "" else ", or add filters = $list to that test"
        return "Rename it after the test it filters, such as [$suggestion]$orListed."
    }

    private fun testNameIn(filterName: String): String = FILTER_NAME.matchEntire(filterName)!!.groupValues[1]

    private companion object {
        val FILTER_NAME = Regex("(.+?)$FILTER_SUFFIX(_.+)?")
    }
}
