import info.solidsoft.gradle.pitest.PitestTask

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
}.filter(Set<String>::isNotEmpty)

// PIT stops a JVM once either half of its code cache is 90% full, and counts the mutant as detected.
// annotation-processor's tests run the Kotlin compiler, which takes about 150 MB of one half. By
// default a half is 116 MB.
val codeCache = "-XX:ReservedCodeCacheSize=512m"

pitest {
    pitestVersion = libs.findVersion("pitest").get().requiredVersion
    // The modules declare the launcher themselves. Left on, the plugin resolves the test dependencies
    // again in every build, including those that never run PIT.
    addJUnitPlatformLauncher = false
    targetClasses = globs("pitTargets").orElse(provider {
        throw GradleException("Name the classes to mutate, such as -PpitTargets=com.wesleyhome.test.jupiter.generator.ArgumentParameters")
    })
    targetTests = globs("pitTests").orElse(setOf("*Test"))
    // validation has no tests of its own, so its classes are mutated where the tests that use it run.
    additionalMutableCodePaths = configurations.testRuntimeClasspath.map { classpath ->
        classpath.incoming.artifactView {
            componentFilter { it is ProjectComponentIdentifier && it.projectPath == ":validation" }
        }.files.files
    }
    // No avoidCallsTo for kotlin.jvm.internal: it would drop the mutants that remove Kotlin's null
    // checks, but also every other mutant on their lines. pitest-summary.sh sets those apart instead.
    outputFormats = setOf("HTML", "XML", "CSV")
    // The plugin's default, set here because pitest-summary.sh reads the report from reportDir itself.
    timestampedReports = false
    // A module with no class among the targets is skipped rather than failed, so one run can name the
    // classes of every module.
    failWhenNoMutations = false
    // Not PIT's auto_threads, which starts a minion for most processors: one takes 2 to 3 GB in
    // annotation-processor, so that many can need more memory than the machine has.
    threads = providers.gradleProperty("pitThreads").map(String::toInt).orElse(4)
    // Through provider, not tasks.test.map, which would make the pitest task run the tests first.
    jvmArgs = provider { tasks.test.get().systemProperties.map { (key, value) -> "-D$key=$value" } + codeCache }
}

// Every module's report goes before any pitest task runs, since pitest-summary.sh reads them all: an
// earlier run's report would otherwise stay in a module this run skips, leaves out, or doesn't reach
// because another module failed.
val reportDirectory = pitest.reportDir
gradle.taskGraph.whenReady {
    if (allTasks.any { it is PitestTask }) reportDirectory.get().asFile.deleteRecursively()
}
