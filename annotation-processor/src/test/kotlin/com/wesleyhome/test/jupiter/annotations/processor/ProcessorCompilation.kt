package com.wesleyhome.test.jupiter.annotations.processor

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
@OptIn(ExperimentalCompilerApi::class)
internal fun processorWarnings(source: String): List<String> {
    val result = compiledWithProcessor(listOf(SourceFile.kotlin("Sample.kt", source)))
    check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return result.messages.lines().filter { it.startsWith("w: [ksp] ") }.map { it.replaceFirst(WARNING_LOCATION, "") }
}

/** Compiles [sources] without the processor, so that a test the processor refuses can still be run. */
@OptIn(ExperimentalCompilerApi::class)
internal fun compiledWithoutProcessor(sources: List<SourceFile>): ClassLoader {
    val result = compilationOf(sources).compile()
    check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return result.classLoader
}

@OptIn(ExperimentalCompilerApi::class)
private fun compiledWithProcessor(sources: List<SourceFile>): JvmCompilationResult =
    compilationOf(sources).apply {
        configureKsp { symbolProcessorProviders += AnnotationProcessorProvider() }
    }.compile()

@OptIn(ExperimentalCompilerApi::class)
private fun compilationOf(sourceFiles: List<SourceFile>) = KotlinCompilation().apply {
    sources = sourceFiles
    inheritClassPath = true
    javacArguments += "-parameters"
}
