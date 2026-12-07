plugins {
    java
    id("info.solidsoft.pitest")
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "pitest"(libs.findLibrary("pitest-junit5-plugin").get())
}

fun globs(property: String): Provider<Set<String>> = providers.gradleProperty(property).map { value ->
    value.split(',').map(String::trim).filter(String::isNotEmpty).toSet()
}

pitest {
    pitestVersion = libs.findVersion("pitest").get().requiredVersion
    // The modules declare the launcher themselves. Left on, the plugin resolves the test dependencies
    // again in every build, including those that never run PIT.
    addJUnitPlatformLauncher = false
    targetClasses = globs("pitTargets").orElse(provider {
        throw GradleException("Name the classes to mutate, such as -PpitTargets=com.wesleyhome.test.jupiter.generator.ArgumentParameters")
    })
    targetTests = globs("pitTests").orElse(setOf("com.wesleyhome.*Test"))
    // validation has no tests of its own, so its classes are mutated where the tests that use it run.
    additionalMutableCodePaths = configurations.testRuntimeClasspath.map { classpath ->
        classpath.incoming.artifactView {
            componentFilter { it is ProjectComponentIdentifier && it.projectPath == ":validation" }
        }.files.files
    }
    // No avoidCallsTo for kotlin.jvm.internal: it would drop the mutants that remove Kotlin's null
    // checks, but also every other mutant on their lines. pitest-summary.sh sets those apart instead.
    outputFormats = setOf("HTML", "XML", "CSV")
    timestampedReports = false
    // A module with no class among the targets is skipped rather than failed, so one run can name the
    // classes of every module.
    failWhenNoMutations = false
    features = listOf("+auto_threads")
    // Through provider, not tasks.test.map, which would make the pitest task run the tests first.
    jvmArgs = provider { tasks.test.get().systemProperties.map { (key, value) -> "-D$key=$value" } }
}

tasks.pitest {
    // PIT writes nothing for a module it skips, so a report from an earlier run would otherwise remain.
    doFirst { reportDir.get().asFile.deleteRecursively() }
}
