package com.wesleyhome.test.jupiter.annotations.processor

import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod
import org.junit.platform.testkit.engine.EngineTestKit

/** Runs a generated test and returns its display names, as `ran with 1, 2`, or the message it failed with. */
internal fun runTest(testClass: Class<*>, methodName: String): String {
    val method = testClass.methods.single { it.name == methodName }
    val events = EngineTestKit.engine("junit-jupiter").selectors(selectMethod(testClass, method)).execute().allEvents()
    val failure = events.failed().list().firstOrNull()
        ?.getRequiredPayload(TestExecutionResult::class.java)?.throwable?.orElse(null)
    val invocations = events.succeeded().list().map { it.testDescriptor }.filter { it.isTest }
    return failure?.message ?: ("ran with " + invocations.joinToString { it.displayName })
}
