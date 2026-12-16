package com.wesleyhome.test.jupiter.generator

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import assertk.assertions.messageContains
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.generator.otherpackage.OtherPackagePrivateConstructorProvider
import com.wesleyhome.test.jupiter.generator.otherpackage.PrivateObjectSource
import com.wesleyhome.test.jupiter.provider.ParameterDataProvider
import com.wesleyhome.test.jupiter.provider.number.IntRangeDataProvider
import com.wesleyhome.test.jupiter.provider.number.LongRangeDataProvider
import org.junit.jupiter.api.Test
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation

class DataProviderRegistryTest {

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
        assertThat(build(OtherPackagePrivateConstructorProvider::class))
            .isInstanceOf(OtherPackagePrivateConstructorProvider::class)
        val privateObject = PrivateObjectSource::class.findAnnotation<SourceProvider>()!!.value
        @Suppress("UNCHECKED_CAST")
        assertThat(build(privateObject as KClass<out ParameterDataProvider<*>>)).isInstanceOf(privateObject)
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
