package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.DEFAULT_MAX_PERMUTATIONS
import com.wesleyhome.test.jupiter.GeneratedParametersClock
import com.wesleyhome.test.jupiter.InvalidFilterException
import com.wesleyhome.test.jupiter.GeneratedParametersReport
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.GenerationStrategy
import org.junit.jupiter.api.RepeatedTest
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.ExtensionContext.Namespace.create
import org.junit.jupiter.api.extension.TestTemplateInvocationContext
import org.junit.jupiter.api.extension.TestTemplateInvocationContextProvider
import org.junit.jupiter.params.ParameterizedTest
import org.junit.platform.commons.support.AnnotationSupport
import org.junit.platform.commons.util.Preconditions
import java.lang.reflect.Method
import java.util.stream.Stream
import java.util.stream.StreamSupport
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.jvm.kotlinFunction

internal class GeneratedParametersTestExtension : TestTemplateInvocationContextProvider {
    override fun supportsTestTemplate(context: ExtensionContext): Boolean {
        return if (!context.testMethod.isPresent) false else {
            val testMethod = context.requiredTestMethod
            val declaration = testMethod.declaration(context.requiredTestClass)
            val kFunction = Preconditions.notNull(declaration.kotlinFunction) { undescribed(testMethod) }
            if (kFunction.hasAnnotation<GeneratedParametersTest>()) {
                val isParameterizedTest = kFunction.hasAnnotation<ParameterizedTest>()
                Preconditions.condition(
                    !isParameterizedTest,
                    "Test annotated with @GeneratedParametersTest cannot be annotated with @ParameterizedTest"
                )
                val alreadyRuns = testMethod.repeats(declaration, context.requiredTestClass)
                if (!alreadyRuns || context.isRepeatedTest()) {
                    val methodContext = GeneratedParametersTestMethodContext(context)
                    requireNoRepetitionsOfGeneratedParameters(context, methodContext)
                    if (!alreadyRuns) {
                        getStore(context).put(METHOD_CONTEXT_KEY, methodContext)
                    }
                }
                true
            } else false
        }
    }

    /** Only a bridge to a test that already runs has no method context, and it runs nothing. */
    override fun mayReturnZeroTestTemplateInvocationContexts(context: ExtensionContext): Boolean =
        methodContextOf(context) == null

    private fun undescribed(testMethod: Method): String =
        "@GeneratedParametersTest can't run [$testMethod]: " +
            if (testMethod.isBridge) {
                "it's a bridge Kotlin adds for a test inherited from an interface, and more than one inherited " +
                    "function could be that test. Give the inherited functions different names."
            } else {
                "Kotlin reflection doesn't describe it, as happens for the overloads @JvmOverloads adds. Remove " +
                    "@JvmOverloads from the test."
            }

    /**
     * `@RepeatedTest`'s repetitions run alongside the generated invocations, and none of them can
     * resolve a generated parameter. A test that generates nothing still passes with both, so only one
     * that generates something is refused.
     */
    private fun requireNoRepetitionsOfGeneratedParameters(
        context: ExtensionContext,
        methodContext: GeneratedParametersTestMethodContext
    ) {
        if (!context.isRepeatedTest()) {
            return
        }
        val generated = ParametersGenerator.generatedIn(methodContext.testModel)
        Preconditions.condition(generated.isEmpty()) {
            "Test annotated with @GeneratedParametersTest cannot be annotated with @RepeatedTest: its " +
                "repetitions can't resolve the generated parameters " +
                generated.joinToString(", ", "[", "]") { it.name }
        }
    }

    private fun ExtensionContext.isRepeatedTest(): Boolean =
        AnnotationSupport.isAnnotated(requiredTestMethod, RepeatedTest::class.java)

    override fun provideTestTemplateInvocationContexts(extensionContext: ExtensionContext): Stream<TestTemplateInvocationContext> {
        val methodContext = methodContextOf(extensionContext) ?: return Stream.empty()
        Preconditions.condition(methodContext.namePattern.isNotBlank()) {
            "Configuration error: @GeneratedParametersTest on method " +
                "[${extensionContext.requiredTestMethod.toGenericString()}] must be declared with a non-empty name."
        }
        val generator = ParametersGenerator(
            methodContext.testModel,
            GeneratedParametersClock.resolve(extensionContext),
            maxPermutations(extensionContext),
            extensionContext.requiredTestClass
        )
        val layout = generator.layout
        val nullsRefusedBySlot = generator.parameters.withIndex()
            .mapNotNull { (slot, parameter) -> methodContext.nullsRefused[parameter.index]?.let { slot to it } }
            .toMap()
        val template = GeneratedParametersTemplate(
            extensionContext.requiredTestMethod,
            InvocationDisplayNameFormatter.compile(methodContext.namePattern, extensionContext.displayName, layout),
            layout,
            GeneratedParametersReport.valuesEnabled(extensionContext),
            nullsRefusedBySlot
        )
        val arguments = generator.arguments()
        val filters = methodContext.filters(layout)
        // A filter may drop every null combination, which lets such a test pass, so only an
        // unfiltered one is sure to fail and is refused before it runs.
        if (filters.isEmpty()) {
            nullsRefusedBySlot.values.firstOrNull()?.let { throw IllegalArgumentException(it) }
        }
        if (GeneratedParametersReport.summaryEnabled(extensionContext)) {
            extensionContext.publishReportEntry(
                summary(generator, arguments, namesOf(filters), methodContext.strategy)
            )
        }
        return valuesOf(arguments, filters, methodContext)
            .map { values -> GeneratedParametersTestInvocationContext(template, values) }
    }

    /**
     * Unfiltered generation streams straight off the odometer. Filtering goes through a sequence so
     * that exhausting it having emitted nothing can say which filters rejected everything - JUnit
     * otherwise reports only that the provider gave no invocation contexts, and advises overriding
     * a method that means nothing to the author of the test.
     */
    private fun valuesOf(
        arguments: ArgumentParameters,
        filters: List<ParameterFilter>,
        methodContext: GeneratedParametersTestMethodContext
    ): Stream<Array<Any?>> {
        val accepts = { values: Array<Any?> -> filters.all { it.accepts(values) } }
        if (methodContext.strategy == GenerationStrategy.PAIRWISE) {
            val rows = PairwiseCovering.rowsFor(arguments, accepts)
            if (rows.isEmpty()) {
                throw rejectedEverything(arguments, filters)
            }
            return rows.stream()
        }
        if (filters.isEmpty()) {
            return arguments.stream()
        }
        val accepted = sequence {
            var emitted = false
            for (permutation in 0 until arguments.totalPermutations) {
                val values = arguments.valuesAt(permutation)
                if (filters.all { it.accepts(values) }) {
                    emitted = true
                    yield(values)
                }
            }
            if (!emitted) {
                throw rejectedEverything(arguments, filters)
            }
        }
        return StreamSupport.stream(accepted.asIterable().spliterator(), false)
    }

    private fun rejectedEverything(arguments: ArgumentParameters, filters: List<ParameterFilter>) =
        InvalidFilterException(
            "All ${arguments.totalPermutations} generated combinations were rejected by " +
                namesOf(filters).sorted().joinToString(", ", "[", "]") +
                ". Relax a filter, or widen the values the parameters generate."
        )

    private fun namesOf(filters: List<ParameterFilter>): Set<String> = filters.map { it.declaredName }.toSet()

    /**
     * `generated.invocations` counts what was generated, not what ran - filters remove combinations
     * afterwards - so the filters are named when there are any, rather than leaving a reader to
     * wonder why the count and the test tree disagree. A report entry value may not be blank, so a
     * method with no generated parameters omits that key entirely.
     */
    private fun summary(
        generator: ParametersGenerator,
        arguments: ArgumentParameters,
        filterNames: Set<String>,
        strategy: GenerationStrategy
    ): Map<String, String> {
        val summary = mutableMapOf("generated.invocations" to arguments.totalPermutations.toString())
        if (generator.parameters.isNotEmpty()) {
            summary["generated.parameters"] =
                generator.parameters.joinToString(" x ") { "${it.name}=${it.options.size}" }
        }
        if (filterNames.isNotEmpty()) {
            summary["generated.filters"] = filterNames.sorted().joinToString(", ")
        }
        if (strategy != GenerationStrategy.CARTESIAN) {
            summary["generated.strategy"] = strategy.name
        }
        return summary
    }

    private fun maxPermutations(context: ExtensionContext): Long =
        context.getConfigurationParameter(MAX_PERMUTATIONS_PROPERTY)
            .map { raw ->
                val maximum = raw.trim().toLongOrNull()
                    ?: throw IllegalArgumentException("$MAX_PERMUTATIONS_PROPERTY must be a number, but was [$raw]")
                require(maximum >= 1) { "$MAX_PERMUTATIONS_PROPERTY must be at least 1, but was [$raw]" }
                maximum
            }
            .orElse(DEFAULT_MAX_PERMUTATIONS)

    private fun methodContextOf(context: ExtensionContext): GeneratedParametersTestMethodContext? =
        getStore(context).get(METHOD_CONTEXT_KEY, GeneratedParametersTestMethodContext::class.java)

    private fun getStore(context: ExtensionContext): ExtensionContext.Store {
        return context.getStore(
            create(GeneratedParametersTestExtension::class.java, context.requiredTestMethod)
        )
    }

    companion object {
        private const val METHOD_CONTEXT_KEY: String = "context"

    }
}
