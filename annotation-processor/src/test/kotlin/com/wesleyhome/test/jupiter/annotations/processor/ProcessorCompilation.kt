package com.wesleyhome.test.jupiter.annotations.processor

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

/** Followed by `<path>:<line>: <message>`. */
private const val KSP_ERROR = "e: [ksp] "

/** Compiles [source] through the processor and returns the errors a build reports, without their location. */
@OptIn(ExperimentalCompilerApi::class)
internal fun processorErrors(source: String): List<String> {
    val result = KotlinCompilation().apply {
        sources = listOf(SourceFile.kotlin("Sample.kt", source))
        inheritClassPath = true
        configureKsp { symbolProcessorProviders += AnnotationProcessorProvider() }
    }.compile()
    val errors = result.messages.lines()
        .filter { it.startsWith("e: ") && it != "e: Error occurred in KSP, check log for detail" }
        .map { if (it.startsWith(KSP_ERROR)) it.removePrefix(KSP_ERROR).substringAfter(": ") else it }
    check(errors.isNotEmpty() || result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
    return errors
}
