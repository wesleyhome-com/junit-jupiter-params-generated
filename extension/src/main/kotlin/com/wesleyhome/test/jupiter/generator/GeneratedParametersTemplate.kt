package com.wesleyhome.test.jupiter.generator

import org.junit.jupiter.api.extension.ParameterContext
import org.junit.jupiter.api.extension.ParameterResolutionException
import org.junit.platform.commons.JUnitException
import java.lang.reflect.Method
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.jvm.kotlinFunction

internal class GeneratedParametersTemplate(
    private val testMethod: Method,
    val formatter: InvocationDisplayNameFormatter,
    private val layout: GeneratedParameterLayout,
    val reportValues: Boolean = false,
    /** Why a null generated for a slot can't reach the test method, for the slots where it can't. */
    private val nullsRefused: Map<Int, String> = emptyMap()
) {

    /**
     * The value classes each of the test method's parameters takes unboxed, as its Kotlin type says.
     * Null when the Kotlin parameters don't line up with the compiled ones, as for a Java test or a
     * suspending one.
     */
    private val unboxing: Array<Array<ValueClassShape>>? =
        (testMethod.kotlinValueParameters()?.map { it.type } ?: testMethod.bridgedParameterTypes())?.let { types ->
            Array(types.size) { index -> unboxedLayers(types[index], testMethod.parameterTypes[index]) }
        }

    /** Read now rather than when JUnit fails, so a failure to read it can't hide JUnit's. */
    private val suspendsInContext: Boolean = testMethod.kotlinFunction?.suspendsInContext() == true

    /**
     * A resolver is consulted for constructor and lifecycle-method parameters too, so matching on
     * index alone would claim a constructor parameter that happens to sit at a generated position.
     */
    fun slotOf(parameterContext: ParameterContext): Int =
        if (parameterContext.declaringExecutable == testMethod) {
            layout.slotOf(parameterContext.index)
        } else {
            GeneratedParameterLayout.NO_SLOT
        }

    fun resolve(parameterContext: ParameterContext, values: Array<Any?>): Any? {
        val slot = slotOf(parameterContext)
        val value = values[slot]
        if (value is RejectedValue) {
            throw ParameterResolutionException(
                "Generated value [${value.raw}] for parameter [${layout.nameOf(slot)}] was rejected by " +
                    "${value.valueClass.simpleName}: ${value.cause.javaClass.simpleName}: ${value.cause.message}",
                value.cause
            )
        }
        if (value == null) {
            nullsRefused[slot]?.let { throw ParameterResolutionException(it) }
        }
        val unboxing = unboxing ?: return value.adaptedTo(parameterContext.parameter.type)
        return value.unboxedFrom(unboxing[parameterContext.index])
    }

    /**
     * The test method's [arguments] as its compiled signature takes them, for calling it with
     * `Method.invoke` as JUnit 6.0 does, or null to leave the call to JUnit. JUnit 6.1 calls it
     * through kotlin-reflect when an argument is a value class's box, and kotlin-reflect takes every
     * value-class argument to be boxed, which the `long` a `Money` compiles to isn't. Without a box
     * among them, both versions make the call this would. [resolve] has already compiled each
     * generated value. Another resolver's box is unboxed, as kotlin-reflect does.
     */
    fun compiledArguments(arguments: List<Any?>): Array<Any?>? {
        val unboxing = unboxing ?: return null
        if (arguments.none { it != null && it.javaClass.isAnnotationPresent(JvmInline::class.java) }) return null
        return Array(arguments.size) { index ->
            if (layout.slotOf(index) == GeneratedParameterLayout.NO_SLOT) {
                arguments[index].unboxedFrom(unboxing[index])
            } else {
                arguments[index]
            }
        }
    }

    /**
     * JUnit's [failure], with the reason when it couldn't call a suspending test that has context
     * parameters. Such a test isn't refused beforehand, because it runs when an interceptor of the
     * user's own calls it, and will on a JUnit that can.
     */
    fun explained(failure: JUnitException): JUnitException =
        if (suspendsInContext && failure.message == "Unsupported parameter kind: CONTEXT") {
            JUnitException(
                "@GeneratedParametersTest can't run [$testMethod]: JUnit can't call a suspend function that has " +
                    "context parameters. Remove suspend from the test and wrap its body in runBlocking<Unit>.",
                failure
            )
        } else {
            failure
        }

    @OptIn(ExperimentalContextParameters::class)
    private fun KFunction<*>.suspendsInContext(): Boolean =
        isSuspend && parameters.any { it.kind == KParameter.Kind.CONTEXT }

    fun valuesByName(values: Array<Any?>): Map<String, String> =
        (0 until layout.size).associate { slot ->
            "generated.${layout.nameOf(slot)}" to reported(values[slot].display())
        }

    /**
     * JUnit refuses a blank report entry value by failing the invocation, so a blank value is quoted,
     * with anything but spaces escaped so it shows. Blank is as JUnit decides it, by Java's
     * `Character.isWhitespace`, so a value JUnit accepts, such as a no-break space, is left alone.
     */
    private fun reported(text: String): String =
        if (text.any { !Character.isWhitespace(it) }) {
            text
        } else {
            text.map { char ->
                when (char) {
                    ' ' -> " "
                    '\t' -> "\\t"
                    '\n' -> "\\n"
                    '\r' -> "\\r"
                    else -> "\\u%04X".format(char.code)
                }
            }.joinToString("", "\"", "\"")
        }
}
