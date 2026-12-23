package com.wesleyhome.test.jupiter.annotations.processor

import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

/** What KSP, the Kotlin compiler and the Java compiler put before an error's message. */
private val ERROR_LOCATION = Regex("^(e: \\[ksp] .*?: |e: file:.*?:\\d+:\\d+ |error: .*?: error: )")

private val WARNING_LOCATION = Regex("^w: \\[ksp] .*?: ")

/** Compiles [source] through the processor and returns the errors a build reports, without their location. */
internal fun processorErrors(source: String): List<String> =
    processorErrors(listOf(SourceFile.kotlin("Sample.kt", source)))

@OptIn(ExperimentalCompilerApi::class)
internal fun processorErrors(sources: List<SourceFile>): List<String> {
    val result = compiledWithProcessor(sources)
    val errors = result.messages.lines()
        .filter { (it.startsWith("e: ") || it.startsWith("error: ")) && it != "e: Error occurred in KSP, check log for detail" }
        .map { it.replaceFirst(ERROR_LOCATION, "") }
    check(errors.isNotEmpty() || result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return errors
}

/** Compiles [source] through the processor and returns the warnings KSP reports, without their location. */
internal fun processorWarnings(source: String): List<String> =
    processed(listOf(SourceFile.kotlin("Sample.kt", source))).warnings

/** The [warnings] KSP reported, without their location, and the classes the same build compiled. */
internal class ProcessedSources(val warnings: List<String>, val classLoader: ClassLoader)

/**
 * Compiles [sources] through the processor, along with any [others]. [parameterNames] turns on Kotlin's
 * `javaParameters`, which is off by default.
 */
@OptIn(ExperimentalCompilerApi::class)
internal fun processed(
    sources: List<SourceFile>,
    vararg others: SymbolProcessorProvider,
    parameterNames: Boolean = false
): ProcessedSources {
    val result = compiledWithProcessor(sources, *others, parameterNames = parameterNames)
    check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    val warnings = result.messages.lines()
        .filter { it.startsWith("w: [ksp] ") }
        .map { it.replaceFirst(WARNING_LOCATION, "") }
    return ProcessedSources(warnings, result.classLoader)
}

/** Compiles [sources] without the processor, so that a test the processor refuses can still be run. */
@OptIn(ExperimentalCompilerApi::class)
internal fun compiledWithoutProcessor(sources: List<SourceFile>): ClassLoader {
    val result = compilationOf(sources).compile()
    check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return result.classLoader
}

@OptIn(ExperimentalCompilerApi::class)
private fun compiledWithProcessor(
    sources: List<SourceFile>,
    vararg others: SymbolProcessorProvider,
    parameterNames: Boolean = false
): JvmCompilationResult =
    compilationOf(sources).apply {
        javaParameters = parameterNames
        configureKsp { symbolProcessorProviders += listOf(AnnotationProcessorProvider(), *others) }
    }.compile()

@OptIn(ExperimentalCompilerApi::class)
private fun compilationOf(sourceFiles: List<SourceFile>) = KotlinCompilation().apply {
    sources = sourceFiles
    inheritClassPath = true
    javacArguments += "-parameters"
}
