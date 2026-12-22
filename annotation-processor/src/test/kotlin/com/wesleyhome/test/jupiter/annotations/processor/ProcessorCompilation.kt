package com.wesleyhome.test.jupiter.annotations.processor

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

/** Followed by `<path>:<line>: <message>`. */
private const val KSP_ERROR = "e: [ksp] "

/** Compiles [source] through the processor and returns the errors a build reports, without their location. */
internal fun processorErrors(source: String): List<String> =
    processorErrors(listOf(SourceFile.kotlin("Sample.kt", source)))

@OptIn(ExperimentalCompilerApi::class)
internal fun processorErrors(sources: List<SourceFile>): List<String> {
    val result = compilationOf(sources).apply {
        configureKsp { symbolProcessorProviders += AnnotationProcessorProvider() }
    }.compile()
    val errors = result.messages.lines()
        .filter { it.startsWith("e: ") && it != "e: Error occurred in KSP, check log for detail" }
        .map { if (it.startsWith(KSP_ERROR)) it.removePrefix(KSP_ERROR).substringAfter(": ") else it }
    check(errors.isNotEmpty() || result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return errors
}

/** Compiles [sources] without the processor, so that a test the processor refuses can still be run. */
@OptIn(ExperimentalCompilerApi::class)
internal fun compiledWithoutProcessor(sources: List<SourceFile>): ClassLoader {
    val result = compilationOf(sources).compile()
    check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return result.classLoader
}

@OptIn(ExperimentalCompilerApi::class)
private fun compilationOf(sourceFiles: List<SourceFile>) = KotlinCompilation().apply {
    sources = sourceFiles
    inheritClassPath = true
    javacArguments += "-parameters"
}
