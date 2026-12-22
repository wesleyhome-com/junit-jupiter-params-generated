package com.wesleyhome.test.jupiter

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test
import org.junit.platform.commons.JUnitException

/** The tests run on the version catalog's JUnit, or on the one `-PjunitVersion` names. */
class JUnitVersionTest {

    private val pinned = requireNotNull(System.getProperty("junitVersion")) {
        "Run the tests through Gradle, which sets the JUnit version they expect"
    }

    @Test
    fun testJupiterIsThePinnedVersion() {
        assertThat(Test::class.java.`package`.implementationVersion).isEqualTo(pinned)
    }

    @Test
    fun testPlatformIsThePinnedVersion() {
        assertThat(JUnitException::class.java.`package`.implementationVersion).isEqualTo(pinned)
    }
}
