package com.wesleyhome.test.jupiter.generator

import com.wesleyhome.test.jupiter.annotations.DEFAULT_DISPLAY_NAME
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.GenerationStrategy
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.provider.TestModel
import com.wesleyhome.test.jupiter.provider.TestParameter
import com.wesleyhome.test.jupiter.provider.bound
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.platform.commons.annotation.Testable
import org.junit.platform.commons.support.AnnotationSupport
import java.lang.reflect.Method
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.full.allSuperclasses
import kotlin.reflect.full.allSupertypes
import kotlin.reflect.full.declaredFunctions
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubtypeOf
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.javaMethod
import kotlin.reflect.jvm.kotlinFunction
import kotlin.reflect.typeOf

internal class GeneratedParametersTestMethodContext(context: ExtensionContext, declaration: Method) {
    val testModel: TestModel
    val namePattern: String
    val strategy: GenerationStrategy

    /**
     * Why each Kotlin parameter marked [WithNull] can't take its null, by JVM position. Kotlin checks a
     * non-null parameter on entry, so the null invocation fails there.
     */
    val nullsRefused: Map<Int, String>
    private val testClass: Class<*> = context.requiredTestClass
    private val explicitFilterNames: Set<String>
    private val conventionalFilterClasses: List<Class<*>>
    private val conventionalFilterNames: Set<String>
    private val testName: String

    init {
        val requiredTestMethod = declaration.kotlinFunction!!
        testName = requiredTestMethod.name
        val generated = requiredTestMethod.findAnnotation<GeneratedParametersTest>()
        namePattern = generated?.name ?: DEFAULT_DISPLAY_NAME
        explicitFilterNames = generated?.filters?.toSet() ?: emptySet()
        conventionalFilterClasses = conventionalFilterClasses(requiredTestMethod.name)
        conventionalFilterNames = conventionalFilterNames(requiredTestMethod.name, conventionalFilterClasses)
        strategy = generated?.strategy ?: GenerationStrategy.CARTESIAN
        val leading = requiredTestMethod.parameters
            .filter { it.kind != KParameter.Kind.INSTANCE && it.kind != KParameter.Kind.VALUE }
        val parameters = requiredTestMethod.parameters.filter { it.kind == KParameter.Kind.VALUE }
        val jvmTypes = context.requiredTestMethod.parameterTypes
        testModel = TestModel(
            testParameters = leading.map(::notGenerated) + parameters.mapIndexed { valueIndex, parameter ->
                val index = leading.size + valueIndex
                TestParameter(
                    // Java parameter names need -parameters at compile time; fall back to the
                    // position so a display name stays readable without it.
                    name = parameter.name ?: "arg$index",
                    type = classOf(parameter.type),
                    isNullable = generatesNull(parameter, jvmTypes[index]),
                    annotations = parameter.annotations.toList()
                )
            },
            declaredNames = declaration.declaredParameterNames(),
            sourcedOnly = parameters.withIndex()
                .filter { it.value.type.classifier is KTypeParameter }
                .mapTo(mutableSetOf()) { leading.size + it.index },
            types = (leading + parameters).map { lazy { it.type.bound(::bindingOf) } }
        )
        nullsRefused = if (context.requiredTestMethod.declaringClass.isAnnotationPresent(Metadata::class.java)) {
            val bridgedTypes = context.requiredTestMethod.bridgedParameterTypes()
            parameters.withIndex()
                .filter { (_, parameter) -> parameter.annotations.any { it is WithNull } }
                .mapNotNull { (valueIndex, parameter) ->
                    val index = leading.size + valueIndex
                    val refusing = parameter.type.takeIf { requiredTestMethod.refusesNullAt(valueIndex) }
                        ?: bridgedTypes?.get(index)?.takeIf { it.isNonNullValueClass() }
                    refusing?.let { index to "@WithNull cannot be applied to [${parameter.name}]: $it cannot hold null" }
                }
                .toMap()
        } else {
            emptyMap()
        }
    }

    /**
     * Filters named `<test>_filter` and `<test>_filter_<something>` apply to their test without
     * being listed, so the common case needs no attribute. They are unioned with any named
     * explicitly rather than overridden by them, so adding one can never silently do nothing.
     *
     * A conventional name is resolved only in the classes it was looked for in, so a misplaced
     * instance filter fails rather than falling through to an enclosing test's filter of that name.
     * An explicit name is looked for in every enclosing class. A filter reached by two names, such
     * as an `internal` one's declared and compiled names, applies once.
     */
    fun filters(layout: GeneratedParameterLayout): List<ParameterFilter> =
        (ParameterFilter.resolve(conventionalFilterClasses, conventionalFilterNames, layout) +
            ParameterFilter.resolve(enclosingClassesOf(testClass).toList(), explicitFilterNames, layout))
            .distinctBy { it.method }
            .onEach { it.warnIfBoundByPosition(testName) }
            .also(ParameterFilter::requireNullsHeld)

    /**
     * Conventional filters are looked for from the class running the test, where explicit filters
     * are resolved, rather than the one declaring it: an inherited test takes its subclass's
     * filters, and an interface's default test reaches the extension as a bridge in the
     * implementing class. A `@Nested` test also takes them from enclosing classes, out to the first
     * that has a test of the same name, declared or inherited; a filter there was written for it.
     */
    private fun conventionalFilterClasses(testName: String): List<Class<*>> =
        listOf(testClass) + enclosingClassesOf(testClass).drop(1).takeWhile { !it.hasTestNamed(testName) }

    private fun conventionalFilterNames(testName: String, classes: List<Class<*>>): Set<String> {
        val prefix = "$testName$FILTER_SUFFIX"
        return classes.asSequence()
            .flatMap { declaredFunctionsOf(it) }
            .filter { it.name.startsWith(prefix) && it.couldBeAFilter() }
            .map { it.kotlinName() }
            .filter { it == prefix || it.startsWith("${prefix}_") }
            .toSet()
    }

    private fun Class<*>.hasTestNamed(testName: String): Boolean =
        declaredFunctionsOf(this).any { it.name.startsWith(testName) && it.isTest() && it.kotlinName() == testName }

    /**
     * The compiler names what it generates for a function after that function:
     * `ordered_filter_small$default` for default arguments, and `ordered_filter_small$lambda$0` or
     * `ordered_filter_small$check` for a lambda or local function inside it. An `internal` function's
     * mangled name contains a `$` as well, but maps back to a declared function. Being synthetic is
     * not a reason to skip a method on its own: a `@JvmSynthetic` filter is the user's, and failing on
     * it is better than ignoring it. `@Testable` is on every JUnit test annotation,
     * `@GeneratedParametersTest` included.
     */
    private fun Method.couldBeAFilter(): Boolean = ('$' !in name || kotlinFunction != null) && !isTest()

    private fun Method.isTest(): Boolean = AnnotationSupport.isAnnotated(this, Testable::class.java)

    /**
     * A Kotlin nullable type still implies a null case, so tests written before [WithNull] keep
     * working. The annotation says it explicitly and is the only form Java can express, since
     * Kotlin reflection reports every Java type as platform-typed and never as nullable.
     *
     * The compiled signature decides what can hold null, not the Kotlin type: a non-null value class
     * over Long is a `long` there.
     */
    private fun generatesNull(parameter: KParameter, jvmType: Class<*>): Boolean {
        val withNull = parameter.annotations.any { it is WithNull }
        if (withNull) {
            require(!jvmType.isPrimitive) {
                "@WithNull cannot be applied to [${parameter.name}]: ${jvmType.typeName} cannot hold null"
            }
        }
        return withNull || parameter.type.isMarkedNullable
    }

    /** Kotlin doesn't check a suspending function's parameters, so the null reaches it whatever their types. */
    private fun KFunction<*>.refusesNullAt(valueIndex: Int): Boolean {
        if (isSuspend) return false
        val type = asDeclared().valueParameters[valueIndex].type
        return type.refusesNull() || type.isDefinitelyNonNull()
    }

    /**
     * A class gets a copy of each default method it inherits from an interface, typed by the class's type
     * arguments. The copy only calls the interface's method, so Kotlin checks the types declared there.
     */
    private fun KFunction<*>.asDeclared(): KFunction<*> {
        val method = javaMethod!!
        val owner = method.declaringClass.kotlin
        if (this in owner.declaredFunctions) return this
        return owner.allSuperclasses
            .filter { it.java.isInterface }
            .mapNotNull { type -> type.java.declaredMethods.find { it.hasSignatureOf(method) }?.kotlinFunction }
            .filterNot { it.isAbstract }
            .reduceOrNull { inherited, other -> if (other.overrides(inherited)) other else inherited }
            ?: this
    }

    private fun Method.hasSignatureOf(other: Method): Boolean =
        name == other.name && parameterTypes.contentEquals(other.parameterTypes)

    /** For functions of the same signature. */
    private fun KFunction<*>.overrides(other: KFunction<*>): Boolean =
        other.javaMethod!!.declaringClass.isAssignableFrom(javaMethod!!.declaringClass)

    /**
     * A value class compiles to the type it wraps, so one over a nullable type takes a null without a
     * check. So does a type parameter whose bound is nullable, as an unbounded one's is, whatever the
     * test class binds it to: Kotlin checks only what the declaration rules out.
     */
    private fun KType.refusesNull(): Boolean {
        if (isMarkedNullable) return false
        val classifier = classifier
        if (classifier is KTypeParameter) return classifier.upperBounds.any { it.refusesNull() }
        val shape = ValueClassShape.of(this) ?: return true
        return shape.underlyingType.refusesNull()
    }

    /** A bridge would box the null, and the test would receive a value class around it. */
    private fun KType.isNonNullValueClass(): Boolean = !isMarkedNullable && ValueClassShape.of(this) != null

    /**
     * `T & Any` has the classifier and the nullable bounds of `T`, so only its subtyping tells them apart.
     * One bounded by a value class compiles to what its bound does, and Kotlin checks it as it checks that.
     */
    private fun KType.isDefinitelyNonNull(): Boolean =
        classifier is KTypeParameter && !isBoundedByValueClass() && isSubtypeOf(typeOf<Any>())

    private fun KType.isBoundedByValueClass(): Boolean = when (val classifier = classifier) {
        is KClass<*> -> classifier.isValue
        is KTypeParameter -> classifier.upperBounds.any { it.isBoundedByValueClass() }
        else -> false
    }

    /**
     * A type parameter takes the type the test class binds it to, so a contract test inherited from a
     * generic base generates for its subclass's type. Unbound, as on a generic function, it takes its
     * upper bound, the first one declared if there are several.
     */
    private fun classOf(type: KType): KClass<*> = when (val classifier = type.classifier) {
        is KClass<*> -> classifier
        is KTypeParameter -> classOf(bindingOf(classifier) ?: classifier.upperBounds.first())
        else -> Any::class
    }

    private fun bindingOf(typeParameter: KTypeParameter): KType? =
        testClass.kotlin.allSupertypes.firstNotNullOfOrNull { supertype ->
            val index = (supertype.classifier as? KClass<*>)?.typeParameters?.indexOf(typeParameter) ?: -1
            if (index < 0) null else supertype.arguments[index].type
        }

    /**
     * An extension receiver or a context parameter is a JVM parameter ahead of the value parameters,
     * so it holds its position in the model, where it's never generated: no provider takes an
     * unannotated `Any`. Generating one was never supported, and another resolver supplies it.
     */
    private fun notGenerated(parameter: KParameter): TestParameter =
        TestParameter(name = parameter.name ?: "\$receiver", type = Any::class)

    companion object {
        const val FILTER_SUFFIX: String = "_filter"
    }
}
