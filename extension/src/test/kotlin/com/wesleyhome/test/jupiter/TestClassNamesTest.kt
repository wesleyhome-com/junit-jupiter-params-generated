package com.wesleyhome.test.jupiter

import assertk.assertThat
import assertk.assertions.isEmpty
import com.wesleyhome.test.jupiter.generator.JavaAbstractProvider
import org.junit.jupiter.api.Test
import org.junit.platform.engine.discovery.DiscoverySelectors.selectClasspathRoots
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.testkit.engine.EngineTestKit
import java.nio.file.Path

/** The `test` task leaves out every class not named `*Test`, so a test class with another name would never run. */
class TestClassNamesTest {

    @Test
    fun testEveryClassWithTestsIsNamedTestOrFixture() {
        val kotlinAndJavaClasses = setOf(javaClass, JavaAbstractProvider::class.java)
            .map { Path.of(it.protectionDomain.codeSource.location.toURI()) }.toSet()
        val misnamed = EngineTestKit.engine("junit-jupiter")
            .selectors(selectClasspathRoots(kotlinAndJavaClasses))
            .discover().engineDescriptor.children
            .map { (it.source.get() as ClassSource).className.substringBefore('$') }
            .distinct().filterNot { it.endsWith("Test") || it.endsWith("Fixture") }

        assertThat(misnamed, "classes with tests, not named *Test or *Fixture").isEmpty()
    }
}
