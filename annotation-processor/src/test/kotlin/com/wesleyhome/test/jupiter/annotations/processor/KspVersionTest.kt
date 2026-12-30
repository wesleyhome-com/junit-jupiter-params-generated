package com.wesleyhome.test.jupiter.annotations.processor

import assertk.assertThat
import assertk.assertions.endsWith
import org.junit.jupiter.api.Test

/** The tests run on the version catalog's KSP, or on the one `-PkspVersion` names. */
class KspVersionTest {

    private val pinned = requireNotNull(System.getProperty("kspVersion")) {
        "Run the tests through Gradle, which sets the KSP version they expect"
    }

    @Test
    fun testKspIsThePinnedVersion() {
        listOf(
            "com.google.devtools.ksp.processing.Resolver",
            "com.google.devtools.ksp.impl.KotlinSymbolProcessing"
        ).forEach { type ->
            val jar = Class.forName(type).protectionDomain.codeSource.location.path
            assertThat(jar).endsWith("-$pinned.jar")
        }
    }
}
