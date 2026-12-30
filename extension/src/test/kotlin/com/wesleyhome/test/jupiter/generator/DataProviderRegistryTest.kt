package com.wesleyhome.test.jupiter.generator

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.messageContains
import assertk.assertions.prop
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionAmongFieldsOfItsType
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionHolder
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionOfPrivateClass
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionOfPrivateInterface
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionWithConstOfItsName
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionWithInstanceMember
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionWithJvmFieldOfItsName
import com.wesleyhome.test.jupiter.generator.otherpackage.CompanionWithLateinitOfItsName
import com.wesleyhome.test.jupiter.generator.otherpackage.DollarNamedPrivateCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.NamedInterfaceCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.NamedPrivateCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.ObjectWithInstanceMemberSource
import com.wesleyhome.test.jupiter.generator.otherpackage.OtherPackagePrivateConstructorProvider
import com.wesleyhome.test.jupiter.generator.otherpackage.OuterClass
import com.wesleyhome.test.jupiter.generator.otherpackage.PrivateObjectHolder
import com.wesleyhome.test.jupiter.generator.otherpackage.PrivateObjectSource
import com.wesleyhome.test.jupiter.generator.otherpackage.ProtectedCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.PublicCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.ThrowingPrivateCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.UnnamedInterfaceCompanion
import com.wesleyhome.test.jupiter.generator.otherpackage.UnnamedPrivateCompanion
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import com.wesleyhome.test.jupiter.provider.number.IntRangeDataProvider
import com.wesleyhome.test.jupiter.provider.number.LongRangeDataProvider
import org.junit.jupiter.api.Test
import java.lang.module.ModuleDescriptor
import java.lang.module.ModuleFinder
import java.lang.module.ModuleReader
import java.lang.module.ModuleReference
import java.lang.reflect.InaccessibleObjectException
import java.util.Optional
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.stream.Stream
import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation

class DataProviderRegistryTest {

    private val providerPackage = NamedPrivateCompanion::class.java.packageName

    @Test
    fun testSameKeyReturnsTheCachedInstance() {
        val first = DataProviderRegistry.createInstance("cache.key.Single", IntRangeDataProvider::class)
        val second = DataProviderRegistry.createInstance("cache.key.Single", IntRangeDataProvider::class)
        assertThat(second).isSameInstanceAs(first)
    }

    /**
     * Each key is new, so the provider is built here rather than read from the cache that every test
     * in the JVM shares.
     */
    @Test
    fun testEachProviderShapeIsBuilt() {
        assertThat(build(PrivateProvider::class)).isInstanceOf(PrivateProvider::class)
        assertThat(build(ObjectProvider::class)).isSameInstanceAs(ObjectProvider)
        assertThat(build(OptionalOnlyProvider::class)).isInstanceOf(OptionalOnlyProvider::class)
        assertThat(build(SecondaryNoArgProvider::class)).isInstanceOf(SecondaryNoArgProvider::class)
        assertThat(build(NoArgAndDefaultsProvider::class)).isInstanceOf(NoArgAndDefaultsProvider::class)
        assertThat(build(OtherPackagePrivateConstructorProvider::class))
            .isInstanceOf(OtherPackagePrivateConstructorProvider::class)
        listOf(
            PrivateObjectSource::class,
            PrivateObjectHolder.Source::class,
            ObjectWithInstanceMemberSource::class
        ).map(::providerOf).forEach {
            assertThat(build(it)).isInstanceOf(it)
        }
    }

    @Test
    fun testACompanionObjectIsUsedAsItIs() {
        listOf<Pair<KClass<out Annotation>, CompanionHolder>>(
            PublicCompanion.Source::class to PublicCompanion(),
            NamedPrivateCompanion.Source::class to NamedPrivateCompanion(),
            UnnamedPrivateCompanion.Source::class to UnnamedPrivateCompanion(),
            OuterClass.NestedPrivateCompanion.Source::class to OuterClass.NestedPrivateCompanion(),
            NamedInterfaceCompanion.Source::class to object : NamedInterfaceCompanion {},
            UnnamedInterfaceCompanion.Source::class to object : UnnamedInterfaceCompanion {},
            ProtectedCompanion.Source::class to ProtectedCompanion(),
            CompanionOfPrivateClass.Source::class to CompanionOfPrivateClass,
            CompanionOfPrivateInterface.Source::class to CompanionOfPrivateInterface,
            CompanionWithInstanceMember.Source::class to CompanionWithInstanceMember,
            DollarNamedPrivateCompanion.Source::class to DollarNamedPrivateCompanion(),
            CompanionWithConstOfItsName.Source::class to CompanionWithConstOfItsName(),
            CompanionWithJvmFieldOfItsName.Source::class to CompanionWithJvmFieldOfItsName(),
            CompanionWithLateinitOfItsName.Source::class to CompanionWithLateinitOfItsName(),
            CompanionAmongFieldsOfItsType.Source::class to CompanionAmongFieldsOfItsType()
        ).forEach { (annotation, holder) ->
            assertThat(build(providerOf(annotation)), annotation.qualifiedName).isSameInstanceAs(holder.companion)
        }
    }

    @Test
    fun testAProviderThatCanNotBeBuiltIsNamed() {
        assertFailure { build(RequiredArgumentProvider::class) }
            .isInstanceOf(IllegalArgumentException::class)
            .messageContains("needs a no-argument constructor or must be an object")
        assertFailure { build(ThrowingProvider::class) }
            .isInstanceOf(IllegalStateException::class)
            .messageContains("failed to initialize: IllegalStateException: no database")
        assertFailure { build(AbstractIntProvider::class) }
            .isInstanceOf(IllegalArgumentException::class)
            .messageContains("must be a concrete class or an object")
        assertFailure { build(InterfaceProvider::class) }
            .isInstanceOf(IllegalArgumentException::class)
            .messageContains("must be a concrete class or an object")
        assertFailure { build(TwoDefaultsProvider::class) }
            .isInstanceOf(IllegalArgumentException::class)
            .messageContains("more than one constructor whose parameters all have defaults")
    }

    /** In a module loaded for this test, so the companion's initializer runs again however often the JVM has run it. */
    @Test
    fun testAPrivateCompanionThatFailsToInitializeIsNamedWithItsCause() {
        val load = moduleLoader(ModuleDescriptor.newOpenModule("open.providers"))
        assertFailure { build(load(providerOf(ThrowingPrivateCompanion.Source::class))) }
            .isInstanceOf(IllegalStateException::class)
            .messageContains("for @Source failed to initialize: IllegalStateException: no companion")
    }

    @Test
    fun testAProviderInAModuleThatDoesNotOpenItsPackageIsNamed() {
        val load = moduleLoader(ModuleDescriptor.newModule("closed.providers").exports(providerPackage))
        listOf(
            providerOf(NamedPrivateCompanion.Source::class),
            providerOf(PrivateObjectSource::class),
            OtherPackagePrivateConstructorProvider::class
        ).forEach { provider ->
            val failure = assertFailure { build(load(provider)) }
            failure.isInstanceOf(IllegalStateException::class)
                .messageContains("Provider [${provider.qualifiedName}] for @Source can't be accessed: Unable to make ")
            failure.prop(Throwable::cause).isNotNull().isInstanceOf(InaccessibleObjectException::class)
        }
        assertThat(build(load(providerOf(PublicCompanion.Source::class))).javaClass.module.name)
            .isEqualTo("closed.providers")
    }

    /** Loads the classes of [providerPackage] again, in a named module. */
    @Suppress("UNCHECKED_CAST")
    private fun moduleLoader(
        module: ModuleDescriptor.Builder
    ): (KClass<out ParameterDataProvider<*>>) -> KClass<out ParameterDataProvider<*>> {
        val testClasses = javaClass.classLoader
        val descriptor = module.packages(setOf(providerPackage)).build()
        val reference = object : ModuleReference(descriptor, null) {
            override fun open() = object : ModuleReader {
                override fun find(name: String) = Optional.ofNullable(testClasses.getResource(name)?.toURI())
                override fun list() = Stream.empty<String>()
                override fun close() = Unit
            }
        }
        val finder = object : ModuleFinder {
            override fun find(name: String) = Optional.of<ModuleReference>(reference).filter { name == descriptor.name() }
            override fun findAll() = setOf<ModuleReference>(reference)
        }
        val boot = ModuleLayer.boot()
        val configuration = boot.configuration().resolve(finder, ModuleFinder.of(), setOf(descriptor.name()))
        val controller = ModuleLayer.defineModulesWithOneLoader(configuration, listOf(boot), testClasses)
        val loaded = controller.layer().findModule(descriptor.name()).get()
        controller.addReads(loaded, testClasses.unnamedModule)
        return { Class.forName(loaded, it.java.name).kotlin as KClass<out ParameterDataProvider<*>> }
    }

    @Suppress("UNCHECKED_CAST")
    private fun providerOf(annotation: KClass<out Annotation>) =
        annotation.findAnnotation<SourceProvider>()!!.value as KClass<out ParameterDataProvider<*>>

    private fun build(providerClass: KClass<out ParameterDataProvider<*>>) =
        DataProviderRegistry.createInstance("fresh.${UUID.randomUUID()}.Source", providerClass)

    /**
     * The registry is shared by every test method in the JVM, and parallel engine threads reach it
     * at the same time. Each key must still resolve to one instance and no lookup may fail.
     */
    @Test
    fun testConcurrentRegistrationIsConsistent() {
        val keys = (0 until 64).map { "concurrent.key.$it" }
        val threads = 16
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val tasks = (0 until threads).map {
                Callable {
                    keys.map { key ->
                        key to DataProviderRegistry.createInstance(key, LongRangeDataProvider::class)
                    }
                }
            }
            val results = pool.invokeAll(tasks).map { it.get(30, TimeUnit.SECONDS) }
            assertThat(results).hasSize(threads)
            val expected = results.first().toMap()
            val divergent = results.flatten().filter { (key, provider) -> expected[key] !== provider }
            assertThat(divergent).isEmpty()
        } finally {
            pool.shutdownNow()
        }
    }
}
