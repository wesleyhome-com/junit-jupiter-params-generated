package com.wesleyhome.test.jupiter.provider

import com.wesleyhome.test.jupiter.InvalidValuesFromException
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.validation.ValuesFromReference
import com.wesleyhome.test.jupiter.generator.findOverloads
import com.wesleyhome.test.jupiter.generator.hasInstanceFunction
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.createType
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.jvm.kotlinFunction

internal class ValuesFromDataProvider : ParameterDataProvider<Any> {

    override fun providesDataFor(testParameter: TestParameter): Boolean =
        testParameter.annotations.any { it is ValuesFrom }

    /** The extension calls [valuesFor] instead, because finding the function needs the test class. */
    override fun createParameterOptionsData(testParameter: TestParameter): List<Any?> =
        throw UnsupportedOperationException("@ValuesFrom needs the test class to find its function")

    /**
     * Reads no more than one value past [limit], so a function returning an endless [Sequence] fails
     * with a message instead of never returning.
     */
    fun valuesFor(testParameter: TestParameter, type: Lazy<KType>, testClass: Class<*>, limit: Long): List<Any?> {
        val reference = referenceFor(testParameter)
        val owner = if (reference.className == null) {
            testClass
        } else {
            reference.findClass { load(it, testClass.classLoader) }
                ?: throw InvalidValuesFromException(reference.missingClass())
        }
        // Only an overload taking no arguments can be called. Without one, reporting the fewest any
        // overload takes keeps the error the same in every build.
        val function = reference.findFunction { name ->
            findOverloads(owner, name).flatten().minByOrNull { it.method.parameterCount }
        } ?: throw InvalidValuesFromException(
            if (reference.findFunction { name -> name.takeIf { hasInstanceFunction(owner, it) } } != null) {
                reference.instanceFunction()
            } else {
                reference.missingFunction(owner.simpleName)
            }
        )
        val method = function.method
        if (method.parameterCount != 0) {
            throw InvalidValuesFromException(reference.takesArguments(method.parameterCount))
        }
        checkDeclaredType(method, testParameter, type, reference)
        method.isAccessible = true
        val returned = try {
            method.invoke(function.receiver)
        } catch (e: InvocationTargetException) {
            throw InvalidValuesFromException(reference.threw(e.targetException), e.targetException)
        }
        val values = elementsOf(returned)
            ?.take(limit.coerceAtMost(Int.MAX_VALUE - 1L).toInt() + 1)
            ?.toList()
            ?: throw InvalidValuesFromException(reference.wrongReturnType("null"))
        if (values.size > limit) {
            throw InvalidValuesFromException(reference.tooMany(limit, MAX_PERMUTATIONS_PROPERTY))
        }
        values.forEachIndexed { position, value -> check(value, position, testParameter, type, reference) }
        return values
    }

    /** Left to the caller to throw, because another source or a null may still give the parameter a value. */
    fun noValues(testParameter: TestParameter) = InvalidValuesFromException(referenceFor(testParameter).noValues())

    private fun referenceFor(testParameter: TestParameter): ValuesFromReference {
        val raw = testParameter.annotations.filterIsInstance<ValuesFrom>().first().value
        return ValuesFromReference.parse(raw, testParameter.name)
            ?: throw InvalidValuesFromException(ValuesFromReference.malformed(raw, testParameter.name))
    }

    private fun load(binaryName: String, classLoader: ClassLoader): Class<*>? =
        try {
            Class.forName(binaryName, true, classLoader)
        } catch (_: ClassNotFoundException) {
            null
        } catch (e: NoClassDefFoundError) {
            if (e.isForWrongLetterCaseOf(binaryName)) null else throw e
        }

    /** A file system that ignores letter case has a file for `Outer$nested`, though it holds `Outer$Nested`. */
    private fun NoClassDefFoundError.isForWrongLetterCaseOf(binaryName: String): Boolean =
        message.orEmpty().startsWith("${binaryName.replace('.', '/')} (wrong name: ")

    private fun checkDeclaredType(
        method: Method,
        testParameter: TestParameter,
        type: Lazy<KType>,
        reference: ValuesFromReference
    ) {
        val returnType = method.returnType
        if (!Iterable::class.java.isAssignableFrom(returnType) &&
            !Sequence::class.java.isAssignableFrom(returnType) &&
            !returnType.isArray
        ) {
            throw InvalidValuesFromException(reference.wrongReturnType(returnType.kotlin.nameInMessages()))
        }
        val element = method.kotlinFunction?.returnType?.let { elementTypeOf(it, returnType) } ?: return
        val elementClass = element.classifier as? KClass<*> ?: return
        if (!elementClass.isSubclassOf(testParameter.type) &&
            !(testParameter.type.java.isArray && ifReadable { type.value.takesArray(element) } == true)
        ) {
            throw InvalidValuesFromException(
                reference.wrongElementType(nameOf(elementClass) { element }, nameOf(testParameter.type) { type.value })
            )
        }
        if (element.isMarkedNullable && !testParameter.isNullable) {
            throw InvalidValuesFromException(reference.nullableElements())
        }
    }

    /** A `LongArray` has no type argument; its component type is the element. */
    private fun elementTypeOf(returnType: KType, jvmType: Class<*>): KType? =
        if (jvmType.isArray && jvmType.componentType.isPrimitive) {
            jvmType.componentType.kotlin.createType()
        } else {
            returnType.arguments.singleOrNull()?.type
        }

    /**
     * Catches what the declared type could not: a generic function or a Java raw type can return
     * anything, and a value that reached the test as the wrong type would fail far from its cause.
     */
    private fun check(
        value: Any?,
        position: Int,
        testParameter: TestParameter,
        type: Lazy<KType>,
        reference: ValuesFromReference
    ) {
        if (value == null) {
            if (!testParameter.isNullable) throw InvalidValuesFromException(reference.nullElement(position))
        } else if (!testParameter.type.javaObjectType.isInstance(value) &&
            !(testParameter.type.java.isArray && ifReadable { type.value.takesInstanceOf(value.javaClass) } == true)
        ) {
            throw InvalidValuesFromException(
                reference.wrongElement(nameOf(value.javaClass), position, nameOf(testParameter.type) { type.value })
            )
        }
    }

    private fun nameOf(type: KClass<*>, declared: () -> KType): String =
        if (type.java.isArray) ifReadable { declared().arrayName() } ?: nameOf(type.java) else type.nameInMessages()

    /** kotlin-reflect throws exceptions and errors for some types inside others, such as a `suspend` function's. */
    private fun <T> ifReadable(read: () -> T): T? = runCatching(read).getOrNull()

    private fun nameOf(type: Class<*>): String {
        val component = type.componentType
        return if (component == null || component.isPrimitive) type.kotlin.nameInMessages() else "Array<${nameOf(component)}>"
    }

    private fun elementsOf(returned: Any?): Sequence<Any?>? = when (returned) {
        is Iterable<*> -> returned.asSequence()
        is Sequence<*> -> returned
        is Array<*> -> returned.asSequence()
        null -> null
        else -> (0 until java.lang.reflect.Array.getLength(returned)).asSequence()
            .map { java.lang.reflect.Array.get(returned, it) }
    }
}
