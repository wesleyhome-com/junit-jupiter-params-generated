# Developer Guide

## Purpose

This repository provides TestGamut, a JUnit Jupiter extension for generated parameterized test data with optional compile-time validation.

TestGamut's artifact is `com.wesleyhome.test:junit-jupiter-params-generated`. The repository, its Gradle
projects and its packages keep their earlier names too.

## Prerequisites

- JDK 17
- Gradle Wrapper (included)
- GitHub Actions permissions for release/docs publishing (maintainers)

## Repository Layout

- `extension`: Core runtime extension, annotations, parameter generation, providers.
- `validation`: Shared validation logic used by runtime and processor.
- `annotation-processor`: KSP-based compile-time checks.
- `examples`: The examples the generated docs show, as tests (see [Examples](#examples)).
- `buildSrc`: Shared Gradle convention plugins.
- `consumer-tests`: Separate Gradle builds that use the published library as a project would (see
  [Kotlin Versions](#kotlin-versions)). They aren't part of the main build.

## Common Commands

Run from repository root.

- Full build:
  - `./gradlew build`
- Run all tests:
  - `./gradlew test`
- Run tests for extension module only:
  - `./gradlew :junit-jupiter-params-generated:test`
- Run one test class:
  - `./gradlew :junit-jupiter-params-generated:test --tests com.wesleyhome.test.jupiter.provider.datetime.RandomInstanceSourceDataProviderTest`
- Run the tests on another JUnit version, such as 6.0.3, the oldest supported. Only the tests'
  runtime classpath changes; everything is still compiled against the version catalog's JUnit:
  - `./gradlew test -PjunitVersion=6.0.3`
- Run the tests on another Kotlin runtime, such as 2.2.21, Spring Boot 4.0's and the oldest
  supported. Only the tests' `kotlin-stdlib` and `kotlin-reflect` change; tests that need a newer
  kotlin-reflect are skipped (see [Kotlin Versions](#kotlin-versions)). It combines with
  `-PjunitVersion`:
  - `./gradlew test -PkotlinRuntime=2.2.21 -PjunitVersion=6.0.3`
- Run the annotation processor's tests on another KSP, such as 2.2.21-2.0.4, the oldest supported. That
  one doesn't find the functions of Kotlin 2.4's `kotlin-stdlib`, so give it 2.2.21's:
  - `./gradlew :annotation-processor:test -PkspVersion=2.2.21-2.0.4 -PkotlinRuntime=2.2.21`
- Build and test a Kotlin 2.2 project against this build's output (see [Kotlin Versions](#kotlin-versions)):
  - `bash .github/scripts/consumer-smoke-test.sh`
- Check test coverage against the gate (see [Coverage Gate](#coverage-gate)):
  - `./gradlew jacocoTestCoverageVerification`
- Mutation-test some classes, then summarize the result (see [Mutation Testing](#mutation-testing)):
  - `./gradlew pitest -PpitTargets=com.wesleyhome.test.jupiter.generator.ArgumentParameters && bash .github/scripts/pitest-summary.sh`
- Generate docs:
  - `./gradlew dokkaGenerate`

## Development Workflow

1. Make code changes in the relevant module(s).
2. Add/adjust tests in `extension/src/test` (and `annotation-processor` tests when applicable).
3. Run targeted tests first, then full module tests.
4. Update README/KDoc when behavior or API changes.
5. Keep commits focused (feature, test, docs).

## Testing Guidance

- Prefer behavior-focused tests around tuple generation and invocation output.
- Cover both Kotlin and Java interop paths for API-facing features.
- For deterministic behavior claims, add explicit repeatability assertions.
- In `extension`, end a test class's name in `Test`: the `test` task runs no other class. Nest a
  fixture, which only a test runs, in that test, or name it `*Fixture`. `TestClassNamesTest` fails on
  any other class with tests.

### Examples

The classes in `examples/src/test/kotlin` are both the samples in the generated docs and tests. The
annotation processor checks them, and `./gradlew check`, and so `build`, runs them.

- **Add one** as a `@GeneratedParametersTest` function of a top-level class, with a comment that
  says how many tests it generates, as in `This will generate 10 tests with ...`. It can also be in an
  interface that a class in the same file implements; the number is then what each such class runs.
- **`checkExamples`,** part of `check`, compares that number with the tests that passed, for every
  function of those classes. An example that never ran, because its annotation is missing or the
  `test` task leaves its class out, passed none and fails the build. So does a top-level function,
  which JUnit never runs. Put a function that isn't an example in a companion object, a nested class
  or an `object`.
- **Show one** in an annotation's KDoc with `@sample examples.<class>`. Dokka shows only a
  function's body, which for a test would leave out its annotated parameters, so `dokkaSamples`
  gives Dokka a copy in which each `class Name {` is `fun Name() {`, and the docs show everything in
  the class. A class declared any other way, such as `internal class Name {`, isn't converted.
- **`./gradlew dokkaGenerate`,** which CI runs after `build`, fails on any Dokka warning in the
  `extension` module's HTML docs (`failOnWarning`), such as `Unable to resolve a @sample link` for a
  class that's misspelled or wasn't converted. A package list Dokka can't download isn't a warning
  and doesn't fail it. A download cut off midway does, with or without `failOnWarning`.

## Coverage Gate

`./gradlew check`, and so `build` and the required `build` pull request check, runs
`jacocoTestCoverageVerification` in `extension`, `validation` and `annotation-processor`. Each of
those modules sets a minimum line and branch coverage for the module as a whole, in its
`build.gradle.kts`. A change that takes a module below either minimum fails the build:

```
Rule violated for bundle annotation-processor: branches covered ratio is 0.66, but expected minimum is 0.67
```

The minimums are the coverage when they were last raised, rounded down to the percent (a percent
lower in the two small modules), so coverage can stay where it is or rise:

| Module                 | Lines | Branches | Headroom                                      |
|------------------------|-------|----------|-----------------------------------------------|
| `extension`            | 0.99  | 0.96     | only the rounding                             |
| `validation`           | 0.97  | 0.97     | a percent lower: about 3 lines and 2 branches |
| `annotation-processor` | 0.98  | 0.89     | a percent lower: about 4 lines and 5 branches |

`validation` and `annotation-processor` are small enough that a single uncovered line or branch
moves their coverage by half a percent or more, so they keep a percent of headroom.

The JaCoCo version is pinned as `jacoco` in `gradle/libs.versions.toml`, because a different
JaCoCo can measure unchanged code differently. Renovate proposes its bumps in a pull request of
their own, and the gate judges that pull request like any other.

- **Run it:** `./gradlew jacocoTestCoverageVerification`, or one module with, for example,
  `./gradlew :annotation-processor:jacocoTestCoverageVerification`. It runs the tests it needs.
- **See what isn't covered:** each test run writes `<module>/build/reports/jacoco/test/html/index.html`,
  which marks missed lines and branches in the source.
- **When it fails,** add tests for the code the change added or left uncovered. Lowering a minimum
  is a decision for the pull request to explain, not a fix.
- **Raise a minimum** when coverage rises, keeping the same headroom: read the module's Total row
  in the HTML report, round down to the percent (and take a percent off for `validation` and
  `annotation-processor`), and change the `minimum` values in that module's `build.gradle.kts` in
  the same pull request, so the gain is kept.

`validation` has no tests of its own. Its report and gate read the JaCoCo data from the
`extension` and `annotation-processor` tests, so checking it runs those tests. `examples` has no
gate: it holds only tests, and [their own check](#examples).

The JaCoCo agent only instruments `com.wesleyhome.*` classes. Instrumenting everything also
instruments the Kotlin compiler that the annotation processor's tests run, which slowed them by
about 40%.

## Mutation Testing

[PIT](https://pitest.org) changes a class one small step at a time, such as negating a condition,
moving a boundary, replacing a return value or removing a call, and runs the tests that cover the
changed line against each of these mutants. A mutant that no test fails on survived. Reviewers run
it on the classes a pull request changes, so the routine mutants come from a repeatable run rather
than from whichever ones a reviewer thinks of. A run over every class, to find gaps in the tests
that are already there, is planned separately.

`pitest` isn't part of `build` or `check`, no CI job runs it, and it adds nothing to the published
artifacts or POMs.

### Running It for a Pull Request

From the repository root, name the classes to mutate as comma-separated globs, then print the
summary if `pitest` succeeded:

```bash
./gradlew pitest -PpitTargets='com.wesleyhome.test.jupiter.generator.ArgumentParameters,com.wesleyhome.test.jupiter.generator.ArgumentParameters$*' \
  && bash .github/scripts/pitest-summary.sh
```

This lists the classes declared in the Kotlin files a pull request changes, each with its nested
classes and lambdas (`Name$*`), and each file's class for its top-level functions (`<File>Kt`):

```bash
targets=$(git diff --name-only --diff-filter=d origin/main...HEAD -- '*/src/main/kotlin/*.kt' | xargs awk '/^package /{p=$2; f=FILENAME; sub(/.*\//,"",f); sub(/\.kt$/,"",f); print p"."f"Kt"; print p"."f"Kt$*"} /^([a-z]+ )*(class|object|interface) /{for(i=1;i<=NF;i++) if($i~/^(class|object|interface)$/){n=p"."$(i+1); sub(/[^A-Za-z0-9_.].*/,"",n); print n; print n"$*"; break}}' | sort -u | paste -sd, -)
./gradlew pitest -PpitTargets="$targets" && bash .github/scripts/pitest-summary.sh
```

It finds the classes a file declares at the top level, on a line that starts with `class`, `object`
or `interface`, or with modifiers such as `internal data class`. Add a class whose line starts with
an annotation by hand. When `targets` is empty, the pull request changes no Kotlin file under
`src/main`, so there's nothing to mutate: `pitest` stops and asks for the classes. Avoid a bare
`Name*`: `com.wesleyhome.test.jupiter.generator.GeneratedParameter*` also matches
`GeneratedParameterLayout` and the four `GeneratedParameters…` classes in that package, which
every test goes through, and turned a one-minute run into twenty.

- **Modules.** `pitest` runs in `extension` (`:junit-jupiter-params-generated`) and
  `annotation-processor`, each against its own tests, and skips a module that has none of the
  classes. `validation` has no tests of its own, so its classes are mutated in both, and the summary
  counts a mutant as killed if either module's tests kill it.
- **Tests.** PIT first runs every `*Test` class of the module once, in whatever package, to find the
  tests that cover each line, then runs only those tests against each mutant. `-PpitTests` limits
  that first run to some test classes, such as
  `-PpitTests=com.wesleyhome.test.jupiter.generator.ArgumentParametersTest`.
  That's quicker for a first look while writing a test, but a mutant that only another test class
  kills then shows as surviving or not covered: with `ArgumentParametersTest` alone, 10 of
  `ArgumentParameters`' 26 mutants did. Leave it out of a review's run.
- **Threads.** PIT tests the mutants in JVMs of its own, its minions, up to four at once. In
  `annotation-processor`, whose tests run the Kotlin compiler, a minion takes 2 to 3 GB, so one for
  most of the processors can need more memory than the machine has. `-PpitThreads=8` raises the
  limit where there's room for it, and `-PpitThreads=2` leaves more of the machine free. PIT gives
  each class's mutants to one minion, so the limit makes no difference to a run on a single class
  without nested classes.
- **Reports.** Each module's reports go to `<module>/build/reports/pitest`: `index.html`, which
  marks each mutant in the source, and `mutations.xml` and `mutations.csv` for scripts. Before it
  starts, a run deletes every module's previous report, so a module it skips or doesn't reach has
  none. The summary names each report it reads, with the time PIT wrote it.
- **JUnit.** PIT runs the tests through the JUnit Platform with `pitest-junit5-plugin`, on the JUnit
  of the tests' runtime classpath, so `-PjunitVersion`, `-PkotlinRuntime` and `-PkspVersion`
  apply to it as they do to `test`. The tests that run fixtures through `EngineTestKit` work under it,
  and the minions get the `test` task's system properties.

**Run time.** Measured on a 20-thread machine, with the classes already compiled and up to 13
minions at once, before the default was four. In each module that has some of the classes, PIT first
spends 15 to 18 seconds running the tests to find what covers each line, then tests the mutants.

| Classes                                                         | Mutants |       Time |
|-----------------------------------------------------------------|--------:|-----------:|
| `NumberRangeValidator` (`validation`, so in both modules)       |       6 | 1 min 23 s |
| `ParametersGenerator.kt` (three classes)                        |      44 |  1 min 3 s |
| `ArgumentParameters`                                            |      26 | 1 min 24 s |
| `ArgumentParameters`, with `-PpitTests=…ArgumentParametersTest` |      26 |       21 s |
| `GeneratedParametersTestExtension`                              |      74 | 3 min 42 s |
| `ValuesFromValidator` (`annotation-processor`), before #227     |     105 | 3 min 46 s |

The last row was measured before the minions got a [larger code cache](#memory-errors). The class
has 125 mutants now, and they took 5 min 25 s with it, on a busy machine with up to four minions at
once.

A class that every test goes through, such as the extension's entry point, takes longest: each of
its mutants that survives runs every test that covers it, 31,644 test runs in all for that one. A
mutant that times out or runs out of memory costs more than one a test kills.

### Reading the Summary

`pitest-summary.sh` reads every module's `mutations.xml` (or the reports or directories it's given)
and prints the counts, then a line for each mutant that survived, each that ended in a memory error
and each that no test covers, by class and line. For `ParametersGenerator.kt`:

```
PIT: 44 mutants, 42 killed, 0 survived, 1 no coverage, 0 timed out, 1 uncaught removal of Kotlin compiler checks not listed
NO_COVERAGE com.wesleyhome.test.jupiter.generator.ParametersGenerator.parameters_delegate$lambda$0(ParametersGenerator.kt:184) VoidMethodCallMutator: removed call to kotlin/collections/CollectionsKt::throwIndexOverflow [inlined]
```

- **killed:** a test failed with the mutant in place.
- **timed out:** the tests ran far longer than without it, usually because it made a loop endless.
  PIT counts it as detected, as it does a `run error`.
- **memory error:** the JVM that ran the tests came close to a memory limit and stopped. PIT counts
  it as detected too, but no test failed (see [Memory Errors](#memory-errors)).
- **survived:** every test that covers the line passed.
- **no coverage:** no test runs the line.
- Memory errors, and other statuses such as `run error`, are counted at the end of the first line
  when there are any, followed by the surviving [Kotlin compiler checks](#kotlin) it doesn't list.

Paste the summary into the review with a verdict for each line: a missing test, or an equivalent
mutant and why. Deal with memory errors first, since they can hide survivors.
`bash .github/scripts/test/pitest-summary-test.sh` tests the script; pull request and `main` builds
run it with the release scripts' tests.

### Memory Errors

A minion, the JVM that PIT tests mutants in, stops when one of its memory pools, such as the heap or
a part of the code cache, is 90% full, and the mutant it was on becomes a memory error. That says
nothing about the tests, although PIT's own totals count it as killed. Either:

- **the mutant did it,** by making something grow without end, such as a loop that keeps adding to a
  list. That's as good as a timeout; say so in the review.
- **the tests did it,** and would have with any mutant. Assume this when the change couldn't use up
  memory, such as a different return value, or when many mutants have one. The result can't be used:
  raise the limit in `buildlogic.mutation-conventions` and run it again.

PIT logs only `Minion exited abnormally due to MEMORY_ERROR`. To see which pool fills up, find a
`MutationTestMinion` with `jcmd -l` during the run, then use `jcmd <pid> Compiler.codecache` and
`jcmd <pid> GC.heap_info`.

The minions get a 512 MB code cache because `annotation-processor`'s tests run the Kotlin compiler,
and `pitest-junit5-plugin` runs a mutant's test classes once in each new minion before it tests
anything. With the JVM's default of 240 MB, that alone was enough: every mutant of
`ValuesFromValidator` that a test covers ended in a memory error, and PIT reported them all as
killed.

### A Real Survivor or an Equivalent Mutant

A survivor is equivalent when no test could tell it from the original: every input gives the same
result, exception and side effects. Otherwise it's a gap in the tests, and the pull request should
add the test that fails on it. To decide, make the change the description gives by hand and try to
write that test. Common equivalent mutants:

- **A boundary both sides of which give the same answer,** such as `size > 1` becoming `size >= 1`
  when a single element takes the same path either way.
- **A call whose effect something else already provides,** such as a cache fill, or a check the
  line before already made.
- **A changed constant that no observable result depends on,** such as an initial capacity.
- **Bytecode the Kotlin compiler wrote rather than the source** (see [Kotlin](#kotlin)).

A mutant with no coverage is a missing test, unless the line can't run, which is worth a comment
in the review.

### Kotlin

PIT mutates bytecode, and the Kotlin compiler writes some bytecode that has no source of its own.

- **Left out by PIT.** Kotlin gives most of it no line number, such as a data class's `equals`,
  `hashCode`, `toString`, `componentN` and `copy`, and the null checks on a function's parameters,
  and PIT's Kotlin filter drops every mutant without one. None of the runs measured had a mutant in
  the methods that fill in default arguments either.
- **Counted, not listed.** Kotlin checks for null where a `!!` is, and where a Java method's result
  is used as a non-null type (`Intrinsics::checkNotNull…`). Removing such a check changes nothing
  unless a null arrives, so the mutant survives whenever no test passes one. It's a real survivor
  only if the value can be null, and then the missing test is the one that passes the null. A
  `sequence { }` lambda calls `ResultKt::throwOnFailure` each time it resumes, and a sequence never
  resumes it with an exception. The summary counts the surviving removals of these calls at the end
  of its first line instead of listing them. It lists one that no test covers, since then no test
  runs its line at all. They aren't filtered with PIT's `avoidCallsTo`, because that drops every
  other mutant on the same line too.
- **Marked `[inlined]`.** A line number past the end of its file, or a class named `$$inlined$`, is
  code the compiler copied in from an inline function, usually the standard library's, such as the
  `throwIndexOverflow` check of `mapIndexedNotNull` in the example above. The mutant changes that
  function's code at this call, so it's equivalent unless the change reaches a case the call can
  meet.
- **Listed as is.** In a `sequence { }` lambda, `invokeSuspend` is the state machine the compiler
  writes for it. Replacing its return value with null, at the lambda's closing brace, is equivalent:
  the sequence ignores the value the lambda ends with. Mutants on the lambda's other lines aren't
  generated code.

Of the 255 mutants in the five runs [measured above](#running-it-for-a-pull-request) without
`-PpitTests`, the summary counted 18 surviving removals of these checks instead of listing them,
listed 1 that no test covers, and marked 5 mutants `[inlined]`. One `invokeSuspend` return value
was left to tell apart by hand. `avoidCallsTo` would also have dropped 11 other mutants on the null
checks' lines, one of them a mutant no test covers.

### What PIT Doesn't Do

A review's mutation testing is PIT alone: reviewers don't make mutants of their own by hand. PIT's
mutants are local, one instruction at a time, so a run without survivors doesn't show that:

- the design is right: the order a lookup tries places in, the scope it searches, the order checks
  run in, or the choice of algorithm;
- a message says what it should;
- nothing is missing, such as a case the code never handles, since there's no line to mutate;
- the change breaks nothing for users: a test changed along with the code passes either way.

A review covers those by reading the code and by comparing its behavior with `main`'s, such as the
invocations, display names and messages the same test gives on both.

## Kotlin Versions

The build compiles with the version catalog's Kotlin, but builds the published code for Kotlin 2.2,
Spring Boot 4.0's, so that Kotlin 2.2 projects can use it. `buildlogic.kotlin-common-conventions`
sets `apiVersion` and `languageVersion` 2.2 on each module's main `compileKotlin`. A compiler reads
class metadata at most one minor version newer than its own, so classes compiled for 2.4 fail to
compile in a 2.2 project. The published library changes only in what the compiler records for
Kotlin itself: the classes' Kotlin metadata, and the debug metadata of one coroutine.

- The POM and Gradle module metadata still ask for the catalog Kotlin's `kotlin-stdlib` and
  `kotlin-reflect`, as they did before, so upgrading changes no project's Kotlin libraries. Asking
  for 2.2.21 instead would hand `kotlin-reflect` 2.2.21 to Kotlin 2.4 projects that don't declare
  their own, and it can't read their context parameters. Spring Boot's dependency management
  replaces them with Boot's. A Gradle project on Kotlin 2.2 or 2.3 gets the newer ones only at run
  time and for KSP, never on its compile classpath. Maven puts them on the test compile classpath,
  and runs the newer `kotlin-reflect` on the project's own `kotlin-stdlib`, so a Maven project on
  Kotlin 2.2 or 2.3 declares its own `kotlin-reflect`, as the README says.
- Test sources keep the compiler's language and API versions, and the tests run on the compiler's
  `kotlin-stdlib` and `kotlin-reflect`, unless `-PkotlinRuntime` says otherwise. `KotlinRuntimeTest`
  fails if they run on any other version.

On the 2.2 runtime, kotlin-reflect can't read context parameters, a Kotlin 2.4 feature, and fails
when looking up a class's functions reaches one. The fixtures that use them have classes of their
own, so they don't take other tests with them, and their tests are skipped on a runtime older than
2.4.

`consumer-tests/kotlin-2.2` is a separate Gradle build: a project's test setup, compiled by Kotlin
2.2.21. It runs a generated test with a filter, `@ValuesFrom` and a value class, a test inherited from
a generic interface, and the annotation processor under KSP 2.2.21-2.0.4, the oldest KSP it supports.
The processor's own tests, and `examples`, run the KSP it's compiled against, from the version catalog,
and the processor's tests also run on that oldest one, in the `floor-versions` job below.
`.github/scripts/consumer-smoke-test.sh` publishes the three modules with `publishToMavenLocal` into
`build/consumer-repository` (through `-Dmaven.repo.local`, so `~/.m2` is untouched), then builds and
tests that project against them twice, with this repository's Gradle wrapper:

- with Spring Boot 4.0.9's dependency management, so it runs on JUnit 6.0.3 and `kotlin-stdlib`
  and `kotlin-reflect` 2.2.21;
- without it, so its tests and KSP run on the `kotlin-stdlib` and `kotlin-reflect` the published
  POM asks for, while the Kotlin 2.2 compiler sees only the project's own.

The test checks it ran on the versions expected. The project resolves `com.wesleyhome.test` from
that repository only, so it can't pick up a published release. When Maven is installed, the script
then runs the same tests in `consumer-tests/kotlin-2.2-maven`, a Kotlin 2.2.21 Maven project that
declares its own `kotlin-reflect`, without the annotation processor, because KSP has no Maven plugin
of its own. CI's runners have Maven, and in CI the script fails without it. The script also fails:

- unless the published POMs and module metadata ask for the catalog Kotlin's `kotlin-stdlib` and
  `kotlin-reflect` and nothing else;
- unless every published class carries Kotlin 2.2 metadata. A 2.2 compiler also reads 2.3's, so the
  projects would still pass with classes built for 2.3, which could then call APIs that Spring Boot
  4.0's runtime lacks;
- unless the annotation processor's warning about the project's deliberately unused filter
  appears, which shows that KSP ran it;
- if the compiler or KSP reports anything else, such as a class file from too new a Kotlin.

Pull request and `main` builds run it after `build`, in the same job, so the required `build`
check covers it. Publishing to a local repository rather than including this build in the
project's makes the project read the POMs and module metadata that are published, rather than the
project's own variants, and keeps Kotlin 2.4's Gradle plugin out of a build that uses 2.2's.

The `floor-versions` job of the same workflows runs `./gradlew check -PkotlinRuntime=2.2.21
-PjunitVersion=6.0.3 -PkspVersion=2.2.21-2.0.4`, every test on the oldest Kotlin runtime and JUnit
supported, and the annotation processor's on the oldest KSP. It runs beside `build` rather than in it,
so `build` is no slower. `KspVersionTest` fails if the processor's tests run on any other KSP than the
one asked for. KSP's answers can change between versions, so a test that expects something else from an
older one, such as those of another module's `@JvmMultifileClass` in `ValuesFromResolutionTest`, reads
the version from the `kspVersion` system property.

Renovate leaves `consumer-tests` alone: its versions are the oldest TestGamut supports, and
raising them would stop testing those. Raise them only when a major release raises the minimums.

## JUnit Versions

TestGamut supports JUnit 6 from 6.0.3 on. The tests run on:

- **the version catalog's JUnit,** in every build;
- **6.0.3, the oldest supported,** in the `floor-versions` job of pull request and `main` builds;
- **the newest JUnit 6 release,** milestones and release candidates included, in
  `upcoming-junit.yml`, every Monday. It isn't a pull request check, so a change in JUnit can't
  block one.

`JUnitVersionTest` fails if they run on any other version than the one asked for.

`upcoming-junit.yml` runs `.github/scripts/upcoming-junit.sh pick`, which takes the newest version
Maven Central lists for `org.junit:junit-bom` in the version catalog's major version. When that's
the catalog's own version, the run passes without running the tests, and its summary says so. A
listing that can't be fetched, or that lacks the catalog's version, fails the run.

- **Start it by hand** with **Test the upcoming JUnit release** in the Actions tab, or on a branch
  with `gh workflow run upcoming-junit.yml --ref <branch>`.
- **When it fails,** GitHub notifies whoever last changed the workflow's schedule. The run's summary
  lists the failed tests and tasks and the command that runs them locally, and its `test-reports`
  artifact has the full reports. If `main`'s own build passes, open an issue for what has to change
  here or in JUnit. The run doesn't open one itself: its token can only read the repository.
- **If it stops running,** enable it again in the Actions tab. GitHub disables scheduled workflows
  after 60 days without activity in the repository.

`bash .github/scripts/test/upcoming-junit-test.sh` tests the script against a stub of `curl`, with
no network; pull request and `main` builds run it with the other scripts' tests.

Published code uses only JUnit's public API, never a class marked `@API(status = INTERNAL)`, such as
those in `org.junit.platform.commons.util`: JUnit can change or remove one in any release.

## Measuring Generation Performance

There is no benchmark module and no timing assertion in CI - timing assertions on shared runners are
a reliable source of flaky builds. Instead, this is the procedure that produced the numbers in the
performance investigation, so they can be reproduced or challenged.

### Harness

Add a temporary probe under `extension/src/test/kotlin/perfprobe/`, with empty test bodies so the
measurement is of generation rather than of the test:

```kotlin
class OneParamTest {
    @GeneratedParametersTest(name = "{index}")
    fun oneParam(@IntRangeSource(min = 1, max = 100000) value: Int) {}
}

class BaselineTest {                       // Jupiter's own path, for comparison
    @ParameterizedTest(name = "{index}")
    @MethodSource("values")
    fun baseline(value: Int) {}
    companion object {
        @JvmStatic fun values(): Stream<Int> = IntStream.rangeClosed(1, 100000).boxed()
    }
}

class OverheadTest {                       // fixed Gradle and JVM cost, to subtract
    @Test fun single() {}
}
```

and a temporary block in `extension/build.gradle.kts`:

```kotlin
tasks.test {
    maxHeapSize = "2g"
    reports.junitXml.required.set(false)
    reports.html.required.set(false)
    extensions.configure<org.gradle.testing.jacoco.plugins.JacocoTaskExtension> { isEnabled = false }
    jvmArgs("-Xlog:gc:file=<absolute path>/gc.log")
}
```

Four details matter, each of which distorted a measurement before it was pinned down:

- **Disable the reports.** Writing 100,000 result entries swamps what is being measured.
- **Disable the JaCoCo agent.** It instruments this project's classes but not JUnit's, so it does
  not affect the two paths equally. It changes the absolute numbers substantially.
- **Subtract the overhead.** A trivial single-test run costs 2.5 s or so of Gradle and JVM startup,
  which is most of a short measurement.
- **Take the best of three.** Run-to-run noise is around 10 microseconds per invocation, which is
  large enough to invert an ordering. A single run cannot distinguish a 10% effect.

Give each variant its own `--tests` filter so Gradle actually re-runs the task, and use an absolute
Windows-style path for `-Xlog` - a POSIX path from Git Bash will stop the JVM from starting.

### Reading the results

Per-invocation cost is `(total - overhead) / invocations`. GC collection count from the log
(`grep -c "Pause Young\|Pause Full"`) is a good proxy for allocation rate.

For memory, the number that matters is the **live heap after each collection**, not the peak:

```bash
grep -oE "[0-9]+M->[0-9]+M\([0-9]+M\)" gc.log | sed -E 's/.*->([0-9]+)M\(.*/\1/'
```

A monotonic climb is retention. Run the baseline the same way before concluding the retention is
TestGamut's - it mostly is not. `org.junit.platform.launcher.TestPlan` holds a `TestIdentifier`
per invocation for the life of the run, roughly 900 bytes each, and every engine pays it.

### For a throughput question, profile rather than guess

Allocation and execution profiles come from `-XX:StartFlightRecording=filename=...,settings=profile`,
read back with `jfr print --events jdk.ObjectAllocationSample` and `jdk.ExecutionSample`. Note that a
recording started at JVM launch may collect very few execution samples during the window that
matters; async-profiler is the better tool if the question is where CPU time goes.

## Release and Publishing Overview

Main release/publish behavior is driven by GitHub workflows under `.github/workflows`.

- `build-pr.yml`:
  - builds and tests every pull request to `main`, including the [coverage gate](#coverage-gate),
    the [Kotlin 2.2 projects](#kotlin-versions), the tests of the release scripts for
    [versions](#running-a-release) and [milestones](#release-milestones), and the tests of the
    [mutation testing summary](#reading-the-summary),
    [upcoming JUnit version](#junit-versions) and
    [site](#documentation-publishing-and-versioning) scripts, and the [website](#the-website), so an
    entry in `CHANGELOG.md` that the site can't show fails here; its `build` check is required to merge,
  - reruns the tests on the oldest Kotlin runtime, JUnit and KSP supported, as the `floor-versions`
    check.
- `build-main.yml`:
  - builds/tests, including the Kotlin 2.2 projects, and reruns the tests on the oldest Kotlin
    runtime, JUnit and KSP supported,
  - publishes SNAPSHOT artifacts when `version` ends with `-SNAPSHOT`,
  - generates docs and publishes them as the snapshot docs (see below).
- `upcoming-junit.yml`:
  - runs the tests on the newest JUnit release every week, or when started by hand (see
    [JUnit Versions](#junit-versions)).
- `release.yml`:
  - manual release workflow (`workflow_dispatch`),
  - works out the release and next versions, from `gradle.properties` unless they're typed, and
    stops if they don't make sense (see [Running a Release](#running-a-release)),
  - then checks, in a job of its own, that the version's milestone is finished (see
    [Release Milestones](#release-milestones)),
  - runs `net.researchgate.release` on JDK 17, the same as the pull request and `main` builds,
  - checks that the release will be able to push (see below),
  - renames `CHANGELOG.md`'s `[Unreleased]` section to the release version before building, and
    stops the release there if that section is empty (see below),
  - runs the same `build dokkaGenerate` as CI, in every project, then publishes non-SNAPSHOT release
    artifacts to Maven Central,
  - pushes the release commits and tag with the `RELEASE_DEPLOY_KEY` deploy key, the only actor
    allowed to push to `main` directly,
  - creates the GitHub release: that version's changelog section, then the pull requests since the
    previous GA tag (or the tag just before a pre-release) grouped by label. An `X.Y.Z` version is
    marked Latest, anything else a pre-release. If that step fails, the artifacts are already
    published; create the release and close the milestone by hand,
  - closes the version's milestone, in a job of its own.

### Running a Release

Run **Release To Maven Central** from `main` in the Actions tab. Both inputs are optional:

- **`release_version`:** left blank, it's the version in `gradle.properties` without `-SNAPSHOT`, so
  `version=4.1.2-SNAPSHOT` releases 4.1.2. Type one to release something else, such as `4.2.0` or
  the pre-release `4.2.0-RC1`.
- **`next_version`:** the version `main` is left at. Left blank, it's the next patch version,
  `4.1.3-SNAPSHOT` after 4.1.2, or after a pre-release the version it leads up to, `4.2.0-SNAPSHOT`
  after 4.2.0-RC1. Type one to move elsewhere, such as `4.2.0-SNAPSHOT` after 4.1.2.

So a patch release needs no inputs, and a minor or major release only `release_version`.

The first job, `versions`, runs `.github/scripts/resolve-release-versions.sh`, which works the
versions out from the inputs and the `gradle.properties` being released, and lists them in the run's
summary. Every later job uses what it resolved: `needs.versions.outputs.release_version`,
`next_version` and `tag`. It stops the release before anything is checked, built or published if:

- `gradle.properties`' version isn't a version ending in `-SNAPSHOT`;
- either version isn't one such as `4.1.2`, `4.2.0-RC1` or `4.1.3-SNAPSHOT`, written without a `v`
  or leading zeros;
- `release_version` is a SNAPSHOT in any case, such as `4.2.0-snapshot`. Maven treats that as a
  snapshot, but only `-SNAPSHOT` keeps the upload to Maven Central from running;
- `release_version` comes before the version `main` is working towards. Only `X.Y.Z` is compared:
  with `version=4.1.2-SNAPSHOT`, 4.1.1 and 4.1.1-RC1 are refused, while 4.1.2-RC1, 4.1.2 and
  4.2.0 are released;
- `next_version` doesn't end in `-SNAPSHOT`, or says SNAPSHOT twice, as `4.3.0-SNAPSHOT-SNAPSHOT`
  does;
- `next_version` isn't newer than `release_version`. A SNAPSHOT counts as the version it leads up
  to, so `4.1.2-SNAPSHOT` can't follow 4.1.2, but `4.2.0-SNAPSHOT` can follow 4.2.0-RC1. Versions
  compare as numbers, 4.10.0 after 4.9.0, and may skip ahead.

To see what a release with blank inputs would use, run
`bash .github/scripts/resolve-release-versions.sh "" ""` from the repository root.
`bash .github/scripts/test/resolve-release-versions-test.sh` tests the script, one case per line;
pull request and `main` builds run it before the Gradle build, in the `build` and
`build-snapshot-gradle-project` jobs.

### Publishing Before Pushing

The release publishes to Maven Central before the release plugin pushes its commits and tag, and
Central never replaces or removes a published version. So `.github/scripts/check-release-push.sh`
runs twice before anything is published: right after checkout, and as `checkReleasePush`, the last
task before the upload. It stops the release if `main` on GitHub is no longer the commit being
released, the tag already exists, or a dry-run push with the deploy key fails, and also if git
can't make one of those checks.

A dry-run push sends no ref update, so it never reaches `main`'s ruleset. It proves the deploy key
authenticates, not that the ruleset still lets it push. If the push fails after publishing (the
deployment shows as published on the [Central Portal](https://central.sonatype.com/publishing/deployments)),
don't run the release again for that version. Fix what stopped the push, then do by hand what the
run didn't push. The log shows which release plugin task failed:

- **`preTagCommit`: nothing was pushed.** Recreate the release commits from the commit the run built
  (`gh run view <run id> --json headSha`):
  ```bash
  git switch -c release-<version> <headSha>
  # set version=<version> in gradle.properties
  ./gradlew releaseChangelog
  # releaseChangelog dates the section today: change it in CHANGELOG.md to the day it was published
  git commit -am "[Gradle Release Plugin] - pre tag commit: 'v<version>'."
  git tag -a v<version> -m "[Gradle Release Plugin] - creating tag: 'v<version>'."
  # set version=<next version> in gradle.properties
  git commit -am "[Gradle Release Plugin] - new version commit: 'v<next version>'."
  git push origin v<version> release-<version>
  ```
  Open a pull request from `release-<version>`, label it `skip-changelog`, and merge it with a merge
  commit, so the tagged commit stays in `main`'s history. If `main` has moved since `<headSha>`,
  which is the likely reason the push failed, the pull request can conflict on `CHANGELOG.md`: merge
  `main` into the branch rather than rebasing it, which would leave the tag off `main`, and keep the
  newer entries under `[Unreleased]`, above the `[<version>]` section.
- **`createReleaseTag`: `main` has the pre-tag commit but there's no tag.** Tag that commit with
  `git tag -a v<version>`, push the tag, then set the next version in a pull request.
- **`commitNewVersion`: the tag is pushed.** Set the next version in a pull request.

Then create the GitHub release and close the milestone by hand, since the run skips both. Pushing
the tag publishes the versioned docs.

### Release Milestones

Each release is planned in a milestone titled with its version, such as `4.1.2`. `release.yml` runs
four jobs, one after another, each with only the token permissions it needs:

| Job               | Token permissions                                   | Runs                  |
|-------------------|-----------------------------------------------------|-----------------------|
| `versions`        | `contents: read`                                    | the version script    |
| `milestone-check` | `contents: read, issues: read, pull-requests: read` | the milestone check   |
| `release`         | `contents: write`                                   | the release           |
| `close-milestone` | `contents: read, issues: write`                     | closing the milestone |

The jobs other than `release` check out only `.github/scripts` and the files at the root, such as
`gradle.properties`, which is what their `contents: read` is for. The issues listing leaves out pull
requests for a token without `pull-requests: read`, so `milestone-check` has it, and the script
lists open pull requests from the pulls endpoint as well.

`milestone-check` takes seconds and stops the release before the `release` job starts when:

- **The milestone, open or closed, has open issues or pull requests.** The error lists each one and
  links the milestone. Finish them or move them to another milestone, then run the release again.
  The check also goes by the milestone's own count of open issues, which may leave out pull
  requests, as it does in this repository. If the count is higher than what could be listed, the
  error says `GitHub counts <n> open issues in the milestone, but only <m> could be listed`: open
  the milestone to see the rest.
- **No milestone has exactly the version as its title.** That's most likely a mistyped
  `release_version`, or a milestone that was never created: run the release again with the right
  version, or create the milestone.
- **GitHub couldn't be asked, or its answer couldn't be read.** An error never counts as "no open
  issues". Run the release again.

A pre-release (any version other than `X.Y.Z`) has no milestone and skips the check.

`close-milestone` runs once `release` has succeeded, and closes the milestone, or leaves it alone if
it's already closed. The artifacts are published by then, so if closing fails it prints a warning
that links the milestone and the run stays green: close it by hand. The job is
`continue-on-error`, so even a failure the script doesn't expect, such as a failed checkout, fails
only that job, not the run. If the `release` job fails, `close-milestone` doesn't run.

`bash .github/scripts/test/release-milestone-test.sh` tests the script against a stub of `gh`, with
no network; pull request and `main` builds run it in the same step as the version script's test.

## Changelog and Labels

Every pull request does two things for the release notes:

- **Adds an entry to `CHANGELOG.md` under `[Unreleased]`,** in the section it belongs to: Upgrade
  notes, Added, Changed, Fixed, or Build and docs. Write it for someone upgrading, not as a commit
  message. Anything that can break or change an existing build goes under **Upgrade notes** with what
  to do about it.
- **Gets a label:** `enhancement`, `bug`, `build`, `documentation` or `dependencies`, plus `breaking`
  for anything with an upgrade note. `.github/release.yml` groups the release's pull request list by
  these labels. Renovate labels its own pull requests `dependencies`, and those don't need a
  changelog entry. `skip-changelog` leaves a pull request out of the list.

The `changelog` check (`.github/workflows/pr-changelog.yml`) enforces both, and `main` requires it.
It fails a pull request that:

- has none of those labels, or `skip-changelog`;
- leaves `[Unreleased]` unchanged, unless it's labeled `skip-changelog` or `dependencies`;
- is labeled `breaking` but adds nothing under `[Unreleased]`'s **Upgrade notes**.

Adding or removing a label re-runs the check.

Before a release, you can add a **Highlights** section as the first one under `[Unreleased]`: one to
four bullets, each a bold title and, if it needs one, a sentence. It leads the GitHub release notes,
and the landing page of the docs site shows it under "New in <version>". Without it, the landing page
shows the bold titles of the version's first four entries, so it's never needed to release:

```markdown
### Highlights

- **Gradle: use `kspTest(...)`, not `ksp(...)`.** From KSP 2.3.10 on, `ksp` leaves out tests.
```

At release time the `releaseChangelog` task (in `build.gradle.kts`, run before the release build)
renames `[Unreleased]` to `[<version>] - <date>`, starts a new empty `[Unreleased]` and updates the
compare links. The release plugin's pre-tag commit includes the change, so the tag carries it. An
empty `[Unreleased]` stops the release before anything is built or published; add the missing
entries in a pull request and run it again.

## Documentation Publishing and Versioning

The site at https://junit-params.wesleyhome.com/ is laid out as:

- `/` and `/releases/`: the landing page and the release notes, built from `website/` and
  `CHANGELOG.md` (see [The Website](#the-website)).
- `/v/<version>/`: API docs for each release, published when its tag is pushed.
- `/snapshot/`: API docs for `main`, published on every push to `main`.
- `/latest/`: a copy of the newest GA release's API docs (a plain `X.Y.Z` version).
- `/package-list`: a copy of `/latest/`'s, for other projects' Dokka builds that link to these docs by
  the root.
- `/404.html`: what GitHub Pages serves for an unknown address. The API docs used to be under `/` too,
  so it opens the same address under `/latest/` if there's a page there.
- `/versions.json`: what the version selector lists, newest release first and the snapshot last.

GitHub Pages deploys a workflow artifact, which replaces the whole site, so the site is also stored
on the `gh-pages` branch. Each publish starts from that branch, adds or replaces its own folder,
recomputes everything else, writes the result back to `gh-pages`, and deploys it.
Both workflows share the `pages-site` concurrency group so they never write the branch at once.
GitHub keeps only one pending run per group, so if a snapshot publish replaces a queued release
publish, re-run the release one as described below.

Supporting files:

- `.github/workflows/build-main.yml`
- `.github/workflows/docs-version-release.yml`
- `.github/scripts/build-pages-site.sh`
- `.github/scripts/store-pages-site.sh`
- `dokka-assets/version-selector.js`

`bash .github/scripts/test/build-pages-site-test.sh` tests `build-pages-site.sh` with a stub in place of
the website; pull request and `main` builds run it.

### The Website

`website/` is a [VitePress](https://vitepress.dev) project with a theme of its own. It isn't part of the
Gradle build, and only building the site needs Node.js, in the version `website/.node-version` gives:

```shell
cd website
npm ci
npm run dev      # http://localhost:5173, reloading as you edit
npm test         # the changelog parser and the demo
npm run build    # what CI runs
```

Links to the API docs, such as `/latest/`, open only on the published site.

- **Nothing is written by hand for a release.** `lib/changelog.mjs` reads `CHANGELOG.md` for the
  version, "New in <version>" and `/releases/`. It leaves out `[Unreleased]` but checks it, and fails
  the build for a section or version heading it doesn't know.
- **Both workflows build it from `main`,** never from the commit or tag whose API docs they publish.
  Publishing an old version again, or a `main` build that finishes late, can't bring back an older
  landing page. A correction to an old entry is published with the next push to `main`.
- **It names only a release whose API docs are on the site.** During a release, `main`'s build can
  publish before the tag's. The landing page then stays on the previous version until the tag's docs
  are published, whichever of the two runs last.
- **The demo runs TestGamut's own rules in JavaScript.** `lib/demo.mjs` repeats the generation order
  and the pairwise selection. If either changes in the library, change it there too;
  `test/demo.test.mjs` lists the invocations that 4.1.4 ran.
- **`package.json` overrides Vite** with a newer version than VitePress 1 asks for, because Vite 5 has
  known vulnerabilities in its development server. Renovate proposes only its minor and patch updates,
  because VitePress 1.6.4 doesn't build with Vite 8. Remove that rule from `renovate.json` once the
  website uses a VitePress version that supports a newer Vite.

## Backfilling Older Docs Versions

To publish or republish a release's docs (example: `4.0.0`), run `Publish Versioned Docs`
(`workflow_dispatch`) from `main` with `version=4.0.0`. It checks out that version's tag (`v4.0.0`,
or `junit-jupiter-params-generated-<version>` for releases before 4.0.0), generates its docs, and
publishes them under `/v/4.0.0/` without touching the other versions or the landing page.

## Notes and Known Gotchas

- Keep line endings consistent via `.gitattributes`.
- If docs output looks stale, ensure the generated site has been deployed (README changes alone do not update Pages until workflow runs).
