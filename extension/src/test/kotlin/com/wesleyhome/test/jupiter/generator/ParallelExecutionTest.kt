package com.wesleyhome.test.jupiter.generator

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import com.wesleyhome.test.jupiter.GeneratedParametersClock
import com.wesleyhome.test.jupiter.GeneratedParametersReport
import com.wesleyhome.test.jupiter.MAX_PERMUTATIONS_PROPERTY
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.GenerationStrategy.PAIRWISE
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.datetime.RandomInstantSource
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import custom.EvenSource
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.InvocationInterceptor
import org.junit.jupiter.api.extension.ReflectiveInvocationContext
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectClass
import org.junit.platform.engine.reporting.ReportEntry
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.testkit.engine.EngineTestKit
import java.lang.reflect.Method
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.TimeUnit.SECONDS

/**
 * Runs the same tests sequentially and in parallel, and compares everything a user sees of them. The
 * parallel run also fails unless two invocations of each test are running at the same moment.
 */
class ParallelExecutionTest {

    /** JUnit 6.0 has only the fork-join pool, and ignores the setting that chooses. */
    @GeneratedParametersTest
    fun testParallelInvocationsMatchASequentialRun(
        @StringSource(["fork_join_pool", "worker_thread_pool"]) executorService: String
    ) {
        val sequential = runFixture(PARALLEL_ENABLED to "false")
        val parallel = runFixture(
            PARALLEL_ENABLED to "true",
            "junit.jupiter.execution.parallel.mode.default" to "concurrent",
            "junit.jupiter.execution.parallel.config.executor-service" to executorService,
            "junit.jupiter.execution.parallel.config.strategy" to "fixed",
            "junit.jupiter.execution.parallel.config.fixed.parallelism" to PARALLELISM
        )

        assertThat(sequential.filter { it.isInvocation }.groupingBy { it.method }.eachCount()).isEqualTo(
            mapOf(
                "cartesian" to 6,
                "pairwise" to 6,
                "filtered" to 6,
                "valuesFrom" to 3,
                "valueClass" to 3,
                "customProvider" to 4,
                "withNull" to 3,
                "fixedClock" to 5
            )
        )
        assertThat(sequential.filterNot { it.result == TestExecutionResult.successful().toString() }.map { it.name })
            .containsExactlyInAnyOrder("[3] a=2, b=true", "[1] amount=Money(-1) rejected", "aboveTheCeiling(int)")
        assertThat(parallel).containsExactlyInAnyOrder(*sequential.toTypedArray())
    }

    private data class Finished(
        val uniqueId: String,
        val method: String,
        val isInvocation: Boolean,
        val name: String,
        val result: String,
        val reportEntries: List<Map<String, String>>
    )

    private fun runFixture(vararg parallelSettings: Pair<String, String>): List<Finished> {
        val events = EngineTestKit.engine("junit-jupiter")
            .selectors(selectClass(Fixture::class.java))
            .configurationParameters(librarySettings + parallelSettings)
            .execute().allEvents()
        val reportEntries = events.reportingEntryPublished().list().groupBy(
            { it.testDescriptor },
            { it.getRequiredPayload(ReportEntry::class.java).keyValuePairs }
        )
        return events.finished().list().mapNotNull { event ->
            val descriptor = event.testDescriptor
            (descriptor.source.orElse(null) as? MethodSource)?.let { method ->
                Finished(
                    descriptor.uniqueId.toString(),
                    method.javaMethod.kotlinName(),
                    descriptor.isTest,
                    descriptor.displayName,
                    event.getRequiredPayload(TestExecutionResult::class.java).toString(),
                    reportEntries[descriptor].orEmpty()
                )
            }
        }
    }

    @ExtendWith(MeetsAnotherInvocation::class)
    class Fixture {

        @GeneratedParametersTest
        fun cartesian(@IntRangeSource(min = 1, max = 3) a: Int, b: Boolean) {
            check(a != 2 || !b) { "a=$a, b=$b" }
        }

        @GeneratedParametersTest(strategy = PAIRWISE)
        fun pairwise(@IntRangeSource(min = 1, max = 3) a: Int, b: Boolean, c: Boolean) {
        }

        @GeneratedParametersTest
        fun filtered(@IntRangeSource(min = 1, max = 3) start: Int, @IntRangeSource(min = 1, max = 3) end: Int) {
        }

        @GeneratedParametersTest
        fun valuesFrom(@ValuesFrom("ranges") range: IntRange) {
        }

        @GeneratedParametersTest
        fun valueClass(@LongSource([-1, 0, 1]) amount: Money) {
        }

        @GeneratedParametersTest
        fun customProvider(@EvenSource(max = 6) value: Int) {
        }

        @GeneratedParametersTest
        fun withNull(@StringSource(["ada", "grace"]) @WithNull name: String?) {
        }

        @GeneratedParametersTest
        fun fixedClock(@RandomInstantSource(min = "-P1D", max = "P1D", size = 5, useOffset = true) at: Instant) {
        }

        @GeneratedParametersTest
        fun aboveTheCeiling(@IntRangeSource(min = 1, max = 13) value: Int) {
        }

        companion object {
            @JvmStatic
            fun filtered_filter(start: Int, end: Int): Boolean = start <= end

            @JvmStatic
            fun ranges(): List<IntRange> = listOf(1..2, 3..4, 5..6)
        }
    }

    /**
     * In a parallel run, holds each test's first invocation until a second one is running too. Also
     * reports the arguments each invocation is called with, which its display name can't prove.
     */
    class MeetsAnotherInvocation : InvocationInterceptor {

        override fun interceptTestTemplateMethod(
            invocation: InvocationInterceptor.Invocation<Void?>,
            invocationContext: ReflectiveInvocationContext<Method>,
            extensionContext: ExtensionContext
        ) {
            extensionContext.publishReportEntry("called with", invocationContext.arguments.toString())
            if (extensionContext.getConfigurationParameter(PARALLEL_ENABLED).get().toBoolean()) {
                extensionContext.parent.get().getStore(ExtensionContext.Namespace.create(javaClass))
                    .computeIfAbsent(TwoRunning::class.java).arrive()
            }
            invocation.proceed()
        }
    }

    /**
     * A [ForkJoinPool.ManagedBlocker] because a fork-join pool can leave a task queued behind a waiting
     * one while its other threads are idle. Waiting through one makes the pool wake or add a thread.
     */
    private class TwoRunning : ForkJoinPool.ManagedBlocker {
        private val running = CountDownLatch(2)

        fun arrive() {
            running.countDown()
            ForkJoinPool.managedBlock(this)
        }

        override fun isReleasable(): Boolean = running.count == 0L

        override fun block(): Boolean {
            check(running.await(60, SECONDS)) { "No other invocation of this test was running" }
            return true
        }
    }

    private companion object {
        const val PARALLEL_ENABLED = "junit.jupiter.execution.parallel.enabled"

        /** More than the fixture has tests: each can have one invocation waiting, which holds a thread. */
        const val PARALLELISM = "16"

        val librarySettings = mapOf(
            MAX_PERMUTATIONS_PROPERTY to "12",
            GeneratedParametersReport.VALUES_PROPERTY to "true",
            GeneratedParametersClock.FIXED_AT_PROPERTY to "2024-01-01T00:00:00Z"
        )
    }
}
