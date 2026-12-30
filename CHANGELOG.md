# Changelog

Notable changes to TestGamut. Each pull request adds its entry under
`[Unreleased]`; the release workflow renames that section to the released version and uses it as the
GitHub release notes. Pull requests are also listed by label in each GitHub release.

Sections, when they have entries: **Upgrade notes** (anything that can break or change an existing
build, with what to do about it), **Added**, **Changed**, **Fixed**, **Build and docs**. A version can
start with **Highlights**, one to four short bullets that each begin with a bold title. The docs
site's landing page shows them, or the bold titles of the version's first four entries without them.

## [Unreleased]

### Build and docs

- **Gradle 9.9.4 and PIT 1.31.0** (#217). Only this project's own build uses them, so nothing changes for
  projects that use the library.
- **markdown-it 15.3.0** (#259). The docs site renders this changelog with it. The site's pages stay the
  same, and nothing published to Maven Central uses it.

## [4.1.5] - 2026-12-29

### Highlights

- **Tests inherited from a generic Kotlin interface now run.** Two kinds can still fail: one
  that's also overridden or overloaded, where the message now says what to do, and a `suspend` test,
  for which the README has a workaround.
- **The annotation processor works with KSP 2.3.16.** With that KSP version, release 4.1.4
  refused some `@ValuesFrom` class names that the test run accepts.
- **`@ValuesFrom` takes more arrays and explains mistakes better.** `Array<Int>` values now fit an
  `Array<out Number>` parameter, and a function that returns no values is named in the error.
- **The library is now called TestGamut.** The artifact's coordinates, the packages and the
  annotations stay the same, so no build needs a change.

### Changed

- **The library is now called TestGamut** (#265). Only the name is new, so no build needs a change: the
  artifact is still `com.wesleyhome.test:junit-jupiter-params-generated`, and the packages,
  annotations and configuration parameters stay as they are. The docs site, the README, the API docs'
  title and the published POMs' names and descriptions use the new name.

### Fixed

- **A test inherited from a generic Kotlin interface runs, instead of failing with a message about
  `@JvmOverloads`** (#210). For `class NameTest : Contract<String>`, where `interface Contract<T>`
  declares the test `fun f(@StringSource(["a", "b"]) value: T)`, Kotlin adds a method `f(String)` to the
  class that calls the interface's. JUnit takes it for a test, and it always failed with `Kotlin
  reflection doesn't describe it ... Remove @JvmOverloads from the test`. What it does now depends on
  what else there is:
  - **JUnit finds only the added method,** as for `String`, `Int?`, an enum or a list, and for every type
    if the interface is compiled with `-jvm-default=disable`, the default before Kotlin 2.2. The test
    never ran. It now runs, with the names and values the interface gives it and the class's filters. A
    test that runs for the first time can fail for reasons of its own.
  - **JUnit finds the interface's method too,** as for `Int` and other primitives, and value classes. The
    test ran, and runs as before. The added method, such as `f(int)`, failed beside it, and is now
    skipped. Gradle's reports and IntelliJ list it as skipped, with the method that runs the test as the
    reason. Gradle's console and Maven don't mention it.
  - **The test is declared more than once** in the class, its superclasses and its interfaces, such as by
    an override or an overload with as many parameters. The added method still fails, since it isn't clear
    which one it stands for, but the message now names the declarations and what to do: give them
    different names, or compile with `-jvm-default=no-compatibility`, which adds no such methods.

  Nothing changes for tests that passed, or for the overloads that `@JvmOverloads` adds. JUnit still
  can't discover a class that inherits a `suspend` test directly from a generic interface, if one of the
  test's parameters is typed by the interface's type parameter; the README's section on suspending tests
  has a workaround.
- **With KSP 2.3.16, the annotation processor accepts every `@ValuesFrom` class name it accepted
  before** (#250). Two kinds of reference to a file of another module failed the build with `no class
  named […]`, although the test runs:
  - the hidden class of one file of a `@file:JvmMultifileClass`, such as
    `com.example.Fixtures__PricesKt#prices`. `com.example.Fixtures#prices`, the usual way to write it,
    was accepted;
  - a class whose `@file:JvmName` has a `$`, such as `com.example.My$Fixtures#prices`.

  From 2.3.16 on, KSP no longer says which file of another module's `@file:JvmMultifileClass` a function
  is in. If a reference names the wrong file, or one that doesn't exist, the test run reports it instead
  of the build. A function that none of the files has still fails the build, and so does one that takes
  arguments or returns the wrong type. With older KSP versions, nothing changes.
- **`PAIRWISE` accepts a parameter with exactly 65,536 values** (#253). That's the limit its error gives,
  but the test failed with `PAIRWISE supports at most 65536 values per parameter, but one generates
  65536`. More values than that are still refused.
- **A `@ValuesFrom` function that returns no values is named in the error** (#254). The test failed with
  `All 0 generated combinations were rejected by […]` if it has a filter or uses `PAIRWISE`, and
  otherwise with JUnit's advice to override `mayReturnZeroTestTemplateInvocationContexts()`. It still
  fails, but now with `@ValuesFrom("ranges") on [a]: [ranges] returned no values. Return at least one.`
  An empty list is still fine for a parameter that gets a value from another source or can be null, such
  as one with `@WithNull`.
- **`@ValuesFrom` accepts an array whose elements fit the parameter's** (#244). `Array<Int>` values
  failed the test for an `Array<out Number>` parameter, and for `Array<T>` or `Array<out T>` in a generic
  test, although the annotation processor accepted them. An array now fits when Kotlin accepts it for the
  parameter, as the class running the test binds its type parameters. That includes `Array<Any>` for
  `Array<in Int>`, nested arrays, and `Integer[]` for a Java test's `Number[]`. Values that can't fit are
  still refused, such as `Array<Int>` for `Array<Number>`. An array of another collection class, such as
  `Array<ArrayList<Int>>`, is still refused for `Array<out MutableList<T>>` and for a Java test's
  `List<Number>[]`, even where the elements match. The message in the build and in the test run names the
  element types, as in `returns Array<String> values, but [value] is Array<out Number>`, where it said
  `Array` twice.
- **A wrong `@ValuesFrom` value of an anonymous class gets the usual message** (#255). A value such as
  `object : Runnable { … }` for a `String` parameter failed the test with a bare `NullPointerException`.
  The message now names what the class extends or implements, as in `[raw] returned anonymous Runnable at
  position 0, but [value] is String`. The annotation processor, which left the name out, does the same.
- **A private or internal companion object with a member of its own name can be a provider** (#220). With
  `const val P`, `@JvmField val P` or `lateinit var P` in a `private companion object P`, the test failed
  with a bare `ClassCastException` or `NullPointerException`. The companion is now used, also where the
  member is itself a provider, which was used in its place.
- **A custom provider for an array of a generic type works** (#242). An
  `AbstractParameterDataProvider<Array<List<String>>>` failed the test with `Unable to resolve
  [java.util.List<? extends java.lang.String>[]] to a class`. Nested arrays work too, and so does an array
  of a type parameter that a subclass of your provider binds. If a provider's type really can't be
  resolved, the message now names the provider and its annotation.

### Build and docs

- **The docs site has a landing page and release notes** (#257). https://junit-params.wesleyhome.com/
  opened the API docs. It now says what the library does, with a demo and the setup for Gradle and
  Maven, and `/releases/` lists this changelog's versions. The API docs stay at `/latest/`,
  `/v/<version>/` and `/snapshot/`. The latest ones were also directly under `/`; links to those pages
  lead to `/latest/`.
- **Renovate no longer proposes major Vite updates for the website** (#261). VitePress 1.6.4 doesn't
  build with Vite 8. Minor and patch updates still arrive with the other routine ones.
- **The README names both errors that Maven projects on Kotlin 2.2 or 2.3 can get without their own
  `kotlin-reflect`** (#262). It explained only the compile error on Kotlin 2.2. On 2.3.0 and 2.3.10
  the tests compile, and then every generated test fails with
  `NoClassDefFoundError: kotlin/jvm/internal/KotlinGenericDeclaration`. The fix is the same for both,
  and still the one the README gave: declare `kotlin-reflect` at your own Kotlin version.
- **The README says which bound counts when a type parameter has several** (#211). One that isn't
  bound to a type, such as a generic function's, takes the first bound declared: `Comparable` for
  `where T : Comparable<T>, T : Number`. This is how it already worked.
- **KSP 2.3.16** (#250). The annotation processor's POM asks for `symbol-processing-api` 2.3.16. The
  `floor-versions` check now also runs the annotation processor's tests on KSP 2.2.21-2.0.4, the oldest
  it supports, and `-PkspVersion=2.2.21-2.0.4 -PkotlinRuntime=2.2.21` does so locally.
- **Each published module has its own name and description on Maven Central** (#269). All three had the
  library's. `annotation-processor` is now described as the optional compile-time check, and
  `validation` as support code that the other two bring in themselves. The coordinates are the same.
- **The `examples` module shows a test in a generic interface, and arrays from `@ValuesFrom`** (#288).
  `LinkedListTest` implements the interface that declares its test, and `ValuesFrom` has a test that takes
  `Array<Int>` values for an `Array<out Number>` parameter. Both failed on 4.1.4.

## [4.1.4] - 2026-12-23

### Highlights

- **Gradle: use `kspTest(...)`, not `ksp(...)`, for the annotation processor.** From KSP 2.3.10 on,
  `ksp` silently leaves out tests, so yours may not be checked. After the change, your build may report
  mistakes that were already there.
- **The annotation processor and the test run agree on `@ValuesFrom`.** Each accepted references that
  the other refused.
- **Fewer wrong warnings about filters.** The annotation processor reported some filters that apply,
  and some helper functions, as unused.
- **Clearer errors for date and time patterns.** They name the annotation, the parameter and the
  argument.

### Changed

- **The library no longer uses a JUnit internal class** (#154). It called JUnit's `Preconditions`,
  which JUnit may change or remove in any release. A JUnit without it would have failed every
  `@GeneratedParametersTest`. The errors it reported keep their exception type,
  `PreconditionViolationException`, and their messages.

### Fixed

- **A private companion object works as a data provider** (#214). A provider that is a `private` or
  `protected` companion object of a class, or any companion object of a private class or interface,
  failed with `java.lang.NoSuchFieldException: INSTANCE`, which named neither the provider nor its
  annotation. It's now used as it is, named or not, as a private `object` is. Companion objects that
  already worked are used as before. A private provider in a named module that doesn't open its
  package still can't be used, but the failure now names it and its annotation, as in `Provider
  [com.example.Holder.Numbers] for @NumberedSource can't be accessed: …`, instead of being only
  Java's `InaccessibleObjectException`.
- **An invalid date or time pattern is reported with the source, the parameter and the argument**
  (#205). A pattern java.time can't read, such as `dateFormat = "bad"`, failed a `@LocalDateSource`,
  `@LocalDateTimeSource` or `@LocalTimeSource` test with java.time's message alone, `Unknown pattern
  letter: b`, which named neither the annotation, the parameter nor the argument. It now fails with
  `@LocalDateSource on [date]: invalid dateFormat [bad]: Unknown pattern letter: b`, with java.time's
  exception as its cause. `@LocalDateRangeSource`, `@LocalDateTimeRangeSource` and
  `@LocalTimeRangeSource` give the same message, where they said `Invalid date format: [bad]` whatever
  the argument was called, without the reason or a cause. The exception is an
  `IllegalArgumentException` for every invalid pattern; a few, such as `timeFormat = "ppHmm"`, failed
  a value source with a `ClassCastException`. Only tests that already failed change. The annotation
  processor reports the same messages as before.
- **A suspending test with context parameters fails with the reason and what to do about it** (#213).
  JUnit can't call a `suspend` test function that has context parameters, whatever its test
  annotation, so each invocation of such a `@GeneratedParametersTest` failed with only `Unsupported
  parameter kind: CONTEXT`. It still fails, but now with `@GeneratedParametersTest can't run [...]:
  JUnit can't call a suspend function that has context parameters. Remove suspend from the test and
  wrap its body in runBlocking<Unit>.`, with JUnit's exception as its cause. A test that an
  `InvocationInterceptor` of your own calls in JUnit's place runs as before, and one on a JUnit that
  learns to call it will run too. The README describes the limitation.
- **The annotation processor and the test run now agree on what a `@ValuesFrom` reference names**
  (#126). Each accepted references the other refused, so a build could pass and its test fail, or
  the reverse. A function in a nested object couldn't be used with the processor at all:
  `com.example.Fixtures.Dates#ranges` failed the test with `no class named
  [com.example.Fixtures.Dates]`, and `com.example.Fixtures$Dates#ranges` failed the build. Both now
  follow the same rule:
  - **Nested classes** can be written with either `.` or `$`.
  - **Spaces** around the class and the function are ignored, so `com.example.Fixtures #ranges` works.
  - **A top-level function** is named by the class its file compiles into: `FixturesKt` for
    `Fixtures.kt`, or the file's `@file:JvmName`. The processor accepted any class name in the
    function's package, and the test then failed. It now reports such a reference at compile time,
    as `no class named [com.example.WrongNameKt]`, or as `no function named [ranges] on OtherKt` if
    that file exists without the function.
  - **Functions on an interface of the test class, or on a class enclosing a `@Nested` one,** are now
    found by the processor too, so you no longer have to name their class. Naming it still works.
  - **Functions in a private object,** or in a companion object named as a class, such as
    `com.example.Fixtures.Companion#ranges`, now run. The processor accepted them, but the test
    failed. If the object's superclass has a companion object with a function of the same name, the
    test has always used that one. It still does, and the processor now checks that one too.
  - **A class name in the wrong letter case** is reported as `no class named […]`. On Windows and
    macOS, whose file systems ignore case, the test failed with a `NoClassDefFoundError` instead.

  References that already worked still use the same functions and generate the same values.
- **The error for a `@ValuesFrom` function with an unsupported return type names everything that's
  accepted** (#126). A `Set`, or any other `Iterable`, has always worked, but the message said `must
  return a List, Sequence or array`. It now says `must return an Iterable, Sequence or array`.
- **The annotation processor accepts `@ValuesFrom` on a parameter typed by a type parameter** (#212).
  Such a test runs, for a `T` since 4.1.3, but with the processor it didn't compile. In a generic base
  class or interface, `@ValuesFrom("ints") value: T` was reported as `[ints] returns Int values, but
  [value] is T`, and a `List<T>` as `[lists] returns List values, but [value] is List`. Both now compile,
  as do `T?`, `T & Any`, a generic function's own `T`, a `T` with bounds, and other types that `T` is
  part of, such as `Map<T, String>`.

  The processor still reports values that no type argument would fit, such as strings for `T : Number`
  or for a `List<T>`. When it depends on what a subclass binds, as with `Int` values for the `T` of a
  `Contract<String>`, the build passes and the test reports the mismatch when it runs, as it does
  without the processor.
- **The annotation processor no longer warns about filters that apply, or about helpers** (#125). It
  compared any function with `_filter` in its name with the tests of the class it's in. It now looks
  for a test's filters where the test run does. It gives no warnings where it gave none before, and
  how tests run doesn't change.
  - **No longer warned about:** a filter listed in `filters = [...]`; one for a test that's inherited,
    in a `@Nested` class or in a subclass; a test with a name like `discount_filter_applies`; helpers,
    such as `is_filter_enabled()`, or an `apply_filter` that's called in the same file; and any
    function whose parameters aren't all parameters of one test.
  - **Still warned about:** a filter left behind when its test was renamed. The warning now says what
    to rename it to. The old one suggested `filters = [...]` even where that couldn't work, or was
    already there.
  - **Abstract and sealed classes, and interfaces:** a filter left behind in one no longer gets the
    warning, because a subclass could have its test.
  - **A subclass in another module** can't be seen. A filter for its test, in any other class with
    generated tests, still gets a warning. Declaring the class `abstract` avoids it. The README lists
    what the processor looks for.
- **`@WithNull` on a `T & Any` parameter is refused with a message naming the parameter** (#215). A
  definitely non-null type parameter, such as `value: T & Any` in a generic base class or interface,
  was taken to hold null whenever `T` can, so the null invocation failed inside the test method with
  `NullPointerException: Parameter specified as non-null is null: method …, parameter value`. The test
  now fails before anything runs, as it already did on a `String`, with
  `@WithNull cannot be applied to [value]: T & Any cannot hold null`. A parameter of type `V`, declared
  as `V : T & Any`, is refused the same way. When a filter applies, the test runs as before, and a null
  the filter lets through fails its own invocation with the same message.

  `T?`, `List<T & Any>?` and a `T` whose bound is nullable still take their null. So does a type
  parameter that Kotlin doesn't check for null: any in a `suspend` test, or a `T & Any` whose `T` has a
  nullable value class as its bound. A project compiled with `-Xno-param-assertions` has no null check
  on entry, so a `@WithNull` test on a `T & Any` without a filter could pass there; it's now refused
  too.
- **`@WithNull` on an interface's `T` isn't refused when a class binds `T` to a non-null type** (#215).
  A test an interface declares with `value: T` was refused in a class such as
  `abstract class Base<V : Any> : Contract<V>`, with `@WithNull cannot be applied to [value]: V cannot
  hold null`, although the interface's method takes the null. It now runs with its null, as it already
  did when `Contract` is an abstract class.
- **`@WithNull` on a type that isn't nullable runs its null in a `suspend` test again** (#224). 4.1.3
  broke this: a `suspend` test with `@WithNull` on a `String`, an enum or a `List<String>` passed on
  4.1.2, and 4.1.3 refused the whole test with `@WithNull cannot be applied to [value]: kotlin.String
  cannot hold null`. Kotlin doesn't check a suspending function's parameters for null, so the null
  reaches the test, and it now does so again. A type parameter such as `T : Any`, which 4.1.2 couldn't
  run at all, takes its null there too. A type that compiles to a primitive, such as `Int` or a value
  class over `Long`, can't be given a null and is refused as before. Tests that aren't `suspend` don't
  change.
- **The annotation processor no longer crashes on a `@ValuesFrom` argument that isn't a constant**
  (#127). In Kotlin, a nested class written the Java way, as in
  `@ValuesFrom("com.example.Outer$Nested#ints")`, is a string template. It stopped the build with
  `NullPointerException: null cannot be cast to non-null type kotlin.String`. The build now fails
  with the compiler's own error, `Annotation argument must be a compile-time constant`; write
  `Outer.Nested` or `Outer\$Nested` instead. A missing argument, one that isn't a `String`, and one
  that isn't a constant in Java source crashed the processor too, and now get the compiler's error.
  - **Range sources** didn't crash on an argument that isn't a constant, but reported
    `Unable to read [max]` or, for a date or time format, that `min` didn't match the default one.
    With some KSP versions, and in Java source, the compiler's error never appeared. Now it's the
    one reported.
  - **Constants KSP can't evaluate,** such as `" ints ".trim()`, which Kotlin 2.5 accepts, failed the
    build in the same ways, and now compile. The processor can't check a source that uses one, so a
    mistake in it is reported when the test runs.

### Build and docs

- **The examples in the API docs work when copied** (#142). 17 of the 46 failed when run, and one
  wasn't a test at all. The examples for `@LongRangeSource`, `@DoubleRangeSource`,
  `@FloatRangeSource`, `@LongSource`, `@DoubleSource`, `@FloatSource` and `@StringSource` declared
  an `Int` parameter, which the library refuses. The `@LocalDateTimeSource` example with a format
  read a 24-hour time with `hh` instead of `HH`, the `@LocalDateTimeRangeSource` examples failed in
  their assertions, and the `@InstantSource` example had no `@GeneratedParametersTest`.
  `@LocalDateTimeRangeSource` showed `@LocalTimeRangeSource`'s example, and now shows its own.
  Several comments gave the wrong number of tests or called a range's values random. If you copied
  one of these, compare it with the current docs. Every example now runs as a test in each build,
  which also checks the number of tests its comment gives.
- **The build uses one KSP version and no local Maven repository** (#147). Nothing published changes.
  The examples ran the annotation processor on KSP 2.3.4, whatever version it was compiled against;
  both versions now come from the version catalog. The build no longer reads `~/.m2`, so it can't pick
  up an artifact that only one machine has. A test class of the `extension` module whose name doesn't
  end in `Test`, which was silently never run, now fails the build unless it's a `*Fixture`.
- **Mutation testing no longer counts mutants as detected because PIT ran out of code cache** (#227).
  In `annotation-processor`, whose tests run the Kotlin compiler, PIT stopped with a memory error
  before a test could fail, and counted that as a kill: on `ValuesFromValidator`, for all 122 mutants
  that a test covers. `./gradlew pitest` now gives the JVMs that run the tests a 512 MB code cache,
  and `pitest-summary.sh` lists each memory error, as it does a survivor. `pitest` also runs at most
  four of those JVMs at once, since each can take 3 GB, instead of one for most of the processors;
  `-PpitThreads=8` raises that. By default it now runs the test classes outside `com.wesleyhome`
  too; `custom.CustomProviderTest` was left out. DEVELOPERS.md says what to do about a memory error,
  and what a review has to check besides PIT.
- **The README covers parallel execution** (#155). Generated tests run under JUnit's parallel
  execution, but nothing said so. A new "Parallel Execution" section covers how to turn it on, what
  has to be thread-safe, and how to run more tests at once than there are processors. One thing to
  check if you already use it: a mutable value from a `@ValuesFrom` function is shared by every
  invocation that uses it. Each build now also runs generated tests in parallel, and fails unless
  they match a sequential run.
- **Tests for behavior that nothing checked** (#144). Nothing published changes. Mutation testing and
  coverage reports found code that could break without a test failing. Tests now cover filters over
  every primitive type, a `@RandomInstantSource` whose `min` is after its `max`, a clock set with
  `GeneratedParametersClock.set`, the configured clock zone, a custom provider whose type argument
  can't be read, and, in the annotation processor, every range annotation and the warning about a null
  case inferred from a nullable type. The build's coverage minimums went up to match.
- **The tests run every week on the newest JUnit 6 release** (#154), milestones and release candidates
  included, so a change in JUnit that breaks this library shows up before the release is final. Pull
  requests still test JUnit 6.0.3, the oldest supported, and the version this library is built with.
  The README's compatibility matrix lists what's tested, and the README now recommends importing the
  JUnit BOM, which keeps all your JUnit artifacts on one version.
- **The README's setup for the annotation processor runs it** (#148), and the README says how to check
  that it does. If you copied either one, check yours, since a processor that doesn't run gives no
  warning:
  - **Maven:** the README added the processor as a `provided` dependency, which never ran it. It now
    uses the third-party `ksp-maven-plugin`, and says which directories that plugin checks.
  - **Gradle:** the README used `ksp(...)`, which leaves out test sources from KSP 2.3.10 on. It's now
    `kspTest(...)`, which works on older versions too.

  The README also said that the processor checks Kotlin sources only; it checks Java sources too, in
  any module it's set up in. The README no longer says that the default display names match
  `@ParameterizedTest`'s, which JUnit 6 changed, and now explains why JUnit can't discover some classes
  that inherit a `suspend` test from a generic interface. The API docs for `@IntSource`,
  `@StringSource` and the other seven sources that take a list of values called the values random.
  Every value runs, in order.

## [4.1.3] - 2026-12-16

### Fixed

- **Display names show a primitive array's contents, and a value whose `toString()` throws no longer
  aborts the run** (#113). A primitive array value, such as an `IntArray` from `@ValuesFrom`, was
  named by its identity hash, as in `[1] value=[I@642614b7`, which changed on every run, so test
  history tools saw a new test each time. It's now named by its contents, `[1] value=[1, 2, 3]`, as
  `@ParameterizedTest` names it. Arrays of objects were already named by their contents, and still
  are. A value whose `toString()` threw failed the whole test method with that exception, such as
  `IllegalStateException: toString exploded`: the invocations before it passed, and it and every
  one after it never ran. Such a value is now named by its class and identity hash, such as
  `com.example.Widget@1b6d3586`, as `@ParameterizedTest` names it, and every invocation runs. Only
  an `OutOfMemoryError` still stops the run, as it does in `@ParameterizedTest`.
- **`com.wesleyhome.test.jupiter.report.values=true` no longer fails invocations, and reports arrays
  by their contents** (#112). JUnit refuses a blank report entry, so an invocation whose value was
  blank, such as `""`, `" "` or `"\t"` from `@StringSource`, or whose `toString()` returned null,
  failed with `PreconditionViolationException: value must not be null or blank` before the test
  body ran, and one whose `toString()` threw failed with that exception. Turning on the flag made
  passing tests fail. A blank value is now reported quoted, with anything but spaces escaped, such
  as `generated.value=""` or `generated.value="\t"`, a `toString()` that returns null as `null`,
  and one that throws as the class and identity hash, as the display name now shows it. Arrays were
  reported by identity hash, as in `generated.value=[I@25fcdcc6` or
  `[Ljava.lang.String;@2a9e7b4d`, which changed on every run; they're now reported by contents,
  `[1, 2, 3]` and `[a, b]`, as the display name shows them. Other values are reported as before.
- **A display name that comes out blank no longer drops the rest of the test's invocations**
  (#111). JUnit refuses a blank display name, so an invocation whose name formatted blank failed
  the whole test method with `PreconditionViolationException: displayName must not be null or
  blank`. The invocations before it passed, and every one after it never ran, with nothing in the
  report to say so. With `name = "{0}"` and `@StringSource(["x", "", "y"])`, `x` ran, the method
  failed at `""`, and `y` was never run. A value of `" "` or `"\t"` did the same, since trailing
  whitespace is trimmed from the name. Such an invocation is now named after its index, such as
  `[2]`, and runs, as do the ones after it. `{arguments}` on a test with no generated parameters,
  which failed the same way, now names its one invocation `[1]`. A `name` that is blank as written,
  such as `name = ""` or `name = "   "`, fails the test before any invocation with
  `Configuration error: @GeneratedParametersTest on method [...] must be declared with a non-empty
  name.`, as `@ParameterizedTest` does, and the annotation processor reports it at compile time.
- **`@RandomInstantSource` refuses a month or year offset with a message naming it** (#191). With
  `useOffset = true`, an offset with months or years, such as `max = "P1M"` or `min = "-P1Y"`, failed
  when the values were created with java.time's `Unsupported unit: Months`, which named neither the
  annotation, the parameter nor the offset. It's now refused before any value is created, with
  `@RandomInstantSource on [value]: [max] offset [P1M] can't be added to an Instant: use days, hours,
  minutes or seconds, such as P1D or PT1H`, alongside the source's other errors. Offsets in days,
  weeks, hours, minutes or seconds generate the same values as before.
- **Date and time values that don't parse are reported with the source, the parameter and the
  value** (#151). A value in `@LocalDateSource`, `@LocalDateTimeSource`, `@LocalTimeSource` or
  `@InstantSource` that didn't parse failed the test with java.time's `DateTimeParseException` alone,
  such as `Text ' 2024-01-01' could not be parsed at index 0`, which named neither the annotation,
  the parameter nor the pattern. It now fails with an `IllegalArgumentException` that names them,
  with the `DateTimeParseException` as its cause, such as `@LocalDateSource on [date]: cannot parse
  "2024/01/01" with "yyyy-MM-dd": Text '2024/01/01' could not be parsed at index 4`. An
  `@InstantSource` value is said to need an ISO-8601 instant instead of a pattern.

  A refused `@LocalDateRangeSource`, `@LocalDateTimeRangeSource`, `@LocalTimeRangeSource` or
  `@InstantRangeSource` now starts its message with the source and the parameter too, such as
  `@LocalDateRangeSource on [date]: Unable to parse min string [2024/01/01] using format
  [yyyy-MM-dd]`. The rest of each message is unchanged, and the annotation processor reports the
  same messages as before.
- **A date range whose step's months pass the last date goes on to the values the step ends on**
  (#193). A `@LocalDateRangeSource` or `@LocalDateTimeRangeSource` whose increment moves months and
  days in opposite directions stopped as soon as a step's months alone passed `MAX`, or `MIN`, even
  though the whole step ended within the range. `@LocalDateRangeSource(min = "+999999999-12-01", max
  = "MAX", increment = "P1M-20D")` ran once, with `min`, and passed; it now runs three times, with
  `+999999999-12-01`, `+999999999-12-12` and `+999999999-12-23`. A step now moves each value by the
  days the whole period adds, as the validator already measured it, and the ceiling counts the same
  values. This changes the invocation count of such a test, which ran fewer values only because of
  the bug. Wherever adding the period doesn't pass `MIN` or `MAX` part way, the values are the same
  date as before, so no range away from the first and last dates changes its values or count. An
  increment refused for stepping back past `MIN` by a single day now says `back 1 day` rather than
  `back 1 days`.
- **A random source with a huge `size` is refused at the invocation ceiling instead of exhausting the
  heap** (#186). `@RandomInstantSource` created all of its `size` values before the ceiling was
  checked, so a size such as `Int.MAX_VALUE` could fail the test with
  `java.lang.OutOfMemoryError: Java heap space`, or crash the test JVM, as an oversized range did
  before #129. It's now counted from its `size` without creating any value, so it's refused with the
  ceiling's message naming the parameter, such as `@GeneratedParametersTest would generate 2147483647
  invocations, above the maximum of 1000000: instant=2147483647`. Its errors, such as `[size] must be
  greater than 0`, are still reported before the ceiling. A size within the ceiling generates the same
  values as before, in the same order for the same seed.
- **`@WithNull` on a Kotlin type that isn't nullable is refused with a message naming the
  parameter** (#117). On a non-null `String`, or a non-null value class over one, the null invocation
  failed inside the test method with `NullPointerException: Parameter specified as non-null is null:
  method …, parameter value`, while `@WithNull` on an `Int` was already refused by name. The test now
  fails before anything runs, with `@WithNull cannot be applied to [value]: kotlin.String cannot hold
  null`. When a filter applies, the test runs as before, since a filter may drop the null case; a null
  the filter lets through fails its own invocation with the same message instead of the
  `NullPointerException`. A type parameter `T` with a non-null bound, such as `T : Any`, is refused
  the same way. A `T` with no bound or a nullable one takes its null whatever the test class binds it
  to, as Kotlin doesn't check it, and still does; so do a value class over a nullable type or such a
  `T`, and Java parameters. A project compiled with `-Xno-param-assertions` has no null check on
  entry, so a `@WithNull` test on a `String` without a filter could pass there; it's now refused too.
- **A test parameter typed by a type parameter works, so generic contract tests can generate
  values** (#135). Any `@GeneratedParametersTest` method with a parameter of type `T`, generated or
  not, failed before generating anything with `ClassCastException: class
  kotlin.reflect.jvm.internal.KTypeParameterImpl cannot be cast to class kotlin.reflect.KClass`. This
  included an inherited test in `abstract class Contract<T>`, a generic function, and a Java generic
  base class. `T` now takes the type the test class binds it to, through any number of classes in
  between, or its upper bound when nothing binds it, such as `Any` on a generic function. Without a
  source annotation, a `T` parameter is left to other parameter resolvers, even when it's bound to
  `Boolean` or an enum, and a `@RepeatedTest` method isn't refused for one (#140).
- **A test function with an extension receiver or context parameters gets its generated values in
  the right places, and a `@JvmOverloads` test fails with a reason** (#136). The generated values
  were matched to the JVM parameters by Kotlin value-parameter position, but a receiver or a context
  parameter comes first on the JVM. In `fun Int.t(@IntSource([1, 2]) v: Int)`, the value went to the
  receiver, and each invocation failed with `No ParameterResolver registered for parameter [int v]`,
  or with `Discovered multiple competing ParameterResolvers for parameter [int $this$t]` when another
  resolver supplied the receiver. `@WithNull` on an `Int?` after a receiver of type `Int` failed with
  `@WithNull cannot be applied to [v]: int cannot hold null`. Both now work, and the receiver or
  context parameter is left to other parameter resolvers, as it always was when nothing was
  generated. The overloads `@JvmOverloads` adds also carry `@GeneratedParametersTest`, and each one
  failed with a bare `NullPointerException`; it now fails with `@GeneratedParametersTest can't run
  [...]: Kotlin reflection doesn't describe it, as happens for the overloads @JvmOverloads adds.
  Remove @JvmOverloads from the test.` The full overload runs as before.
- **`@RepeatedTest` on a `@GeneratedParametersTest` method that generates parameters is refused up
  front** (#140). Both annotations added invocations to the same method, and the repetitions had no
  values for the generated parameters, so each failed with `No ParameterResolver registered for
  parameter [int v]` while the generated invocations ran. The test now fails before anything runs,
  as it does with `@ParameterizedTest`, with `Test annotated with @GeneratedParametersTest cannot be
  annotated with @RepeatedTest: its repetitions can't resolve the generated parameters [v]`. A
  method that generates no parameters runs its repetitions and its one generated invocation as
  before.
- **A custom provider is built from an `object` or any no-argument constructor, and one that can't be
  used is named** (#137). The provider was built through whichever constructor Kotlin reflection
  listed first, called with no arguments. A provider that is an `object` failed with
  `java.util.NoSuchElementException: List is empty.`, one whose only constructor has default
  arguments, or whose no-argument constructor is a secondary one, with `IllegalArgumentException:
  Callable expects 1 arguments, but 0 were provided.`, and one with a private constructor with
  `IllegalCallableAccessException`. These are now built: an `object` as it is, a private one
  included, otherwise through a constructor that takes no arguments, or one whose parameters all
  have defaults. A provider that can't be built fails with a message that names it and its
  annotation, instead of a bare reflection exception:
  - an abstract class or an interface, which failed with `InstantiationException` and no message:
    `Provider [com.example.EvenProvider] for @EvenSource must be a concrete class or an object`;
  - a class with no such constructor, such as an inner class: `... needs a no-argument constructor
    or must be an object`;
  - a class with two constructors whose parameters all have defaults and none that takes no
    arguments: `... has more than one constructor whose parameters all have defaults, and none that
    takes no arguments`;
  - a class or an `object` whose initializer throws, which failed with an
    `InvocationTargetException` or `ExceptionInInitializerError` with no message: `... failed to
    initialize: IllegalStateException: …`, with the exception as its cause. For an `object`, a
    later test that uses it gets the same start, ending in the `NoClassDefFoundError` the JVM gives
    then.

  A provider built today is built through the same constructor as before.

  When no source annotation on a parameter has a provider that takes it, the message now says why,
  after the same start as before, such as `Unable to find a suitable data provider for parameter [v]
  with type 'kotlin.Int': @EvenSource provides kotlin.Number`. A provider for the parameter's own
  type that refuses it, or one that doesn't say what it provides, is named instead: `@EvenSource's
  provider [com.example.EvenProvider] doesn't take it`. Which providers take which parameters is
  unchanged.

### Build and docs

- KSP 2.3.15, Dokka 2.3.1 and Gradle 9.9.3. The annotation processor's POM asks for
  `symbol-processing-api` 2.3.15.

## [4.1.2] - 2026-12-08

### Fixed

- **A `com.wesleyhome.test.jupiter.max.permutations` below 1 is reported as a bad setting** (#133).
  A negative value, such as `-5`, failed every generated test with `… above the maximum of -5`. A
  test with a `@ValuesFrom` parameter could instead fail with an error that didn't name the setting,
  such as `Requested element count -4 is less than zero.` `0` failed every test as generating too
  many invocations. Both now fail with a message naming the setting and its value, such as
  `com.wesleyhome.test.jupiter.max.permutations must be at least 1, but was [-5]`.
- **A range too large to hold is refused by the invocation ceiling instead of exhausting the
  heap** (#129). The ceiling was checked only after every parameter's values had been created, so a
  range such as `@IntRangeSource(min = 0, max = Int.MAX_VALUE)`,
  `@LocalDateRangeSource(min = "MIN", max = "MAX")` or
  `@DoubleRangeSource(min = 0.0, max = 1.0, increment = 1e-9)` ran the test JVM out of memory.
  Gradle reported `Java heap space`, the test was recorded as skipped with no message, and the test
  classes after it in that JVM never ran. The range sources now count their values before creating
  any, so such a test fails with the ceiling's usual message, naming each parameter and its count,
  such as `value=2147483648`. Ranges within the ceiling generate the same values as before.

  A numeric range of 2^63 steps or more used to wrap its step count around, so it ran only a few
  values or none: `@LongRangeSource(min = Long.MIN_VALUE, max = Long.MAX_VALUE)` on a `Long?` ran
  only `null`, and `@DoubleRangeSource(min = 0.0, max = Double.MAX_VALUE, increment = 1.0)` ran
  only `0.0`, and both passed. Such a range is now refused with the ceiling's message, naming its
  real count.
- **A NaN or infinite numeric range argument is reported by name** (#132). Most NaN or infinite
  `min`, `max` and `increment` values in `@DoubleRangeSource` or `@FloatRangeSource`, such as
  `max = Double.POSITIVE_INFINITY` or `increment = Double.NaN`, passed the annotation processor, then
  failed at run time with an error that named neither the annotation nor the argument:
  `Character I is neither a decimal digit number, decimal point, nor "e" notation exponential mark.`
  for an infinity, and the same with `Character N` for NaN. The rest were refused as an
  out-of-order range or a non-positive increment: a `min` of `Double.POSITIVE_INFINITY` above a
  finite `max`, or a `max` of `Double.NEGATIVE_INFINITY` below a finite `min`, as
  `Min value […] cannot be greater than max value […]`; a NaN `min`, misleadingly, as
  `Min value [NaN] cannot be greater than max value [1.0]`; and an `increment` of
  `Double.NEGATIVE_INFINITY` as `Increment must be greater than zero`. Each now fails, at compile
  time with the annotation processor and at run time, with a message naming the argument and its
  value, such as `Max value [Infinity] must be a finite number`.
- **A `@LongRangeSource` whose `min` is above its `max` is refused, however close the two are**
  (#132). The bounds were compared as `Double`s, which can't tell apart longs that close beyond
  ±2^53, so a range whose `min` was above its `max` by less than a `Double` can tell apart, such as
  `@LongRangeSource(min = Long.MAX_VALUE, max = Long.MAX_VALUE - 1)`, slipped through and generated
  no values. Alone, it failed with JUnit's `did not provide any invocation contexts`. On a `Long?`
  parameter, or beside another source annotation such as `@LongSource` on the same parameter, the
  test ran with only the `null` or only the other source's values. It's now refused with the usual
  `Min value [9223372036854775807] cannot be greater than max value [9223372036854775806]`, at run
  time and, with the annotation processor, at compile time. Comparing the bounds exactly also accepts
  `@DoubleRangeSource(min = 0.0, max = -0.0)` and its `@FloatRangeSource` twin, which were refused
  with `Min value [0.0] cannot be greater than max value [-0.0]` although the two are equal; each
  now runs once, with `0.0`.
- **Date and time ranges refuse an increment that doesn't move forward, or that their type can't
  take** (#130). In `@LocalDateRangeSource`, `@LocalDateTimeRangeSource`, `@LocalTimeRangeSource`
  and `@InstantRangeSource`, only that the increment parsed was checked:
  - A zero increment, such as `P0D` or `PT0S`, repeated the first value until the test JVM ran out
    of memory. It now fails with `Increment must be greater than zero`, as numeric ranges do.
  - A negative increment, such as `-P1D` or `PT-1H`, ran only the range's start value, ascending or
    descending, and the test passed. It's now refused with the same message. Give a positive
    increment, with `ascending = false` for the values in descending order.
  - A period whose months and days pull apart can stop moving forward. From `2024-01-01`, `P1M-30D`
    reached `2024-01-30` a day at a time, then stayed there until the JVM ran out of memory. It now
    fails with `Increment [P1M-30D] must move each value forward, but takes [2024-01-30] to
    [2024-01-30]`. From `2024-01-31`, where it moves the date back, it ran only `2024-01-31`, as a
    negative increment did, and is now refused the same way.
  - An increment the type can't take failed at run time with java.time's own message, which named
    neither the increment nor the type, such as `Unsupported unit: Seconds` for `PT24H` on a
    `LocalDate`. It's now refused with one that names both: `Increment [PT24H] can't be added to a
    LocalDate: use days, weeks, months or years, such as P1D`. A `LocalDate` takes days, weeks,
    months and years, a `LocalTime` hours, minutes and seconds, an `Instant` days, hours, minutes and
    seconds, and a `LocalDateTime` any of them.

  The annotation processor reports each of these at compile time too, except a period that moves
  `min` forward and stalls later, which only creating the values finds.

### Build and docs

- The release workflow's `release_version` and `next_version` inputs are optional (#177). Left
  blank, it releases the version in `gradle.properties` without `-SNAPSHOT` and moves `main` to the
  next patch version. Before anything is built it checks both versions, refusing a release version
  that's a SNAPSHOT in any case or older than the one `main` is working towards, and lists them in
  the run's summary. Pull request and `main` builds test the script that does this.
- The release workflow won't release a version whose milestone, open or closed, still has open
  issues or pull requests, and names each one (#176). It also stops when no milestone has the
  version as its title, which catches a mistyped version. Pre-releases have no milestone and skip
  the check. Once the GitHub release is created, the workflow closes the milestone. The check and
  the closing run in jobs of their own, so the release job's token still has no access to issues.
  Pull request and `main` builds test the script that does both.
- Renovate puts Kotlin updates in a pull request of their own instead of the group of routine
  updates (#181). A Kotlin update can change which Kotlin versions the published classes can
  target, so it's planned per release. The move to Kotlin 2.5 is planned for 4.2.0 (#182).
- Reviewers can run [PIT](https://pitest.org) mutation testing on the classes a pull request
  changes (#163): `./gradlew pitest -PpitTargets=<classes>`, then
  `bash .github/scripts/pitest-summary.sh` for a summary to paste into the review. It covers
  `extension`, `validation` and `annotation-processor`. It isn't part of `build` or `check`, no CI
  job runs it, and the published artifacts and POMs don't change. DEVELOPERS.md describes how to
  run it for a pull request and how to tell a real survivor from an equivalent mutant.
- The README describes date and time range increments: which units each type takes, that an
  increment has to move each value forward, and `ascending = false` for descending values (#194). It
  also says that range sources are counted against the invocation ceiling before any values are
  created. The KDoc of `@DoubleRangeSource` and `@FloatRangeSource` says their arguments have to be
  finite.

## [4.1.1] - 2026-11-24

### Upgrade notes

- **A lambda or local function inside a suffixed `<test>_filter_<name>` filter is no longer
  applied as a filter of its own.** The compiler names them after the filter
  (`prices_filter_small$lambda$0`, `prices_filter_small$isSmall`). If their own parameters happened
  to match generated parameters, they were silently applied as extra filters, so the test ran fewer
  combinations than its filter accepts. It now runs all of them, which can mean more invocations
  than before. If the test relied on that extra filtering, write the rule as a filter of its own.
  Filters named plain `<test>_filter` were never affected.
- **Conventional filters that were silently ignored now apply** (#121), so those tests run fewer
  combinations, and fail if the filter is wrong or can't be called. A `<test>_filter` is now found:
  - in a named companion object (`companion object Rules`) without `@JvmStatic`;
  - when it's `internal` and named plain `<test>_filter` (suffixed ones already applied);
  - in a subclass, for a test inherited from a base class;
  - in an interface that the test class or one of its superclasses implements, for any test of that
    name in the class, not only the interface's own default tests;
  - in an enclosing class, for a test in a `@Nested` class, unless the enclosing class or a class
    between them has a test of that name of its own. The filter then stays that test's, as before.
    An instance `<test>_filter` in an enclosing class can't be called, so it now fails the test,
    as one in the test class always has.
- **A function the lookup used to skip can now take precedence** (#121). A filter or `@ValuesFrom`
  function in a named companion object, or an `internal` one, was invisible, so a function of the
  same name in a superclass was used instead. The nearer class's own function is used now. If the
  superclass's was the one you meant, rename one of them. Within one class, the function chosen
  before is still chosen: an `internal` overload doesn't displace it.
- **A subclass's `internal` conventional filter now replaces a base class's filter of the same
  name** (#121). With a public `prices_filter_small` in the base class and an `internal` one in the
  subclass, both used to apply, because the subclass's was only known by its compiled name. Now they
  share one name and only the subclass's applies, so the base class's rule silently stops filtering.
  Give them different names to keep both.
- **`internal` filters are reported by their declared name** (#121). The `generated.filters` report
  entry and the "rejected by" failure message used to show the compiled name, such as
  `prices_filter_small$my_module`, and now show `prices_filter_small`. Update anything that matches
  on the old name. Naming an `internal` function by its compiled name in `filters = [...]` or
  `@ValuesFrom` still works, and a filter reached by both names is listed once.
- **A filter with several overloads that could each filter the test now fails it** (#122). With
  `startRule(start: Int)` and `startRule(start: Int, end: Int)` in one companion object, or a single
  `@JvmOverloads` filter, a test generating both `start` and `end` used whichever overload reflection
  listed first. The JVM doesn't specify that order, and it changes between builds and even between
  runs of the same build, so the same test could run a different set of combinations each time it
  ran. The test now fails with
  `Filter [startRule] is overloaded, and 2 overloads can filter this test: startRule(int),
  startRule(int, int)`. Give the overloads different names, or drop `@JvmOverloads`. Where the
  choice never depended on that order, the same overload is still used: a public one before an
  `internal` one, then a static or `@JvmStatic` one before one declared only in a companion object.
- **A filter that names a different parameter than its position gave it now gets the one it
  names** (#120). For a Java test compiled without `-parameters`, a filter with no `-parameters`
  names either was bound by position: each of its parameters took the test parameter in the same
  place, whatever either was called. That covers a Java filter compiled the same way, and a Kotlin
  filter compiled without `javaParameters`. Position still decides, unless one of the filter's
  names belongs to a generated parameter in another place. `endNotOne_filter(int end)` on
  `test(int start, int end)` filtered on `start`, and passed; it now filters on `end`. The test runs
  the combinations it was written for, which can mean different invocations, and failures the old
  binding hid. Once one name decides, they all must be the test's. So `(int end, int other)` now
  fails with `declares [other], which is not a generated parameter of the test`, and
  `(int a, int start)`, which ran by position, fails with `declares [a]`: rename the parameter. A
  filter whose names agree with their positions binds as before. So does one with names the test
  doesn't have, such as `(int a, int b)` or `(int a, int end)`, which also logs a warning naming
  them. For Kotlin tests and tests compiled with `-parameters`, only filters that used to fail are
  affected. With overloads, this can now fail a test in two ways. An overload that now binds by
  name can leave two that filter it: for `mixed(int start, String label)`, `rule(String label)`
  used to take `start` and couldn't, so `rule(int start)` was used. Now both can, and the test
  fails with `Filter [rule] is overloaded, and 2 overloads can filter this test`; give them
  different names. And an overload that bound by position, but whose names now don't all match,
  fails the test as it would alone, rather than giving way to another overload.
- **A Kotlin filter parameter that isn't nullable can't take a generated null** (#123). Kotlin
  checks the parameters of every function but a `private` one for null, so such a filter failed
  already, with a `NullPointerException` partway through the run. Compiled with
  `-Xno-param-assertions`, it has no such check and took the null in a parameter declared not to
  hold one. It now fails before anything runs. Declare its parameter nullable (`label: String?`).
  This doesn't affect a `private` filter, which has no check, or a filter whose parameter another
  of the test's filters takes and can hold the null: those run as before.
- **A filter over a value class whose box fits its compiled type now gets the value inside**
  (#115). `AnyBox(val value: Any)`, `Box<T>(val value: T)` and the standard library's
  `Result<T>`, a value class over `Any?`, compile to `Object`, and
  `Label(val text: CharSequence) : CharSequence by text` to `CharSequence`. So the filter used to
  be given the box where its code expected the value: `box.value` was the box itself, and
  `result.isSuccess` was true for a failure too. A rule like that, or one that only compared the
  value, such as `box.value != "y"`, quietly let through or turned away the wrong combinations,
  and the test passed running them. With `box: AnyBox?`, `box == null || box.value == "x"` ran the
  null alone. The filter now gets the value its Kotlin declaration says, so such a test runs the
  combinations its filter was written for. That can mean different invocations, or a failure the
  old value hid. Display names and generated values don't change.
- **On JUnit 6.0, a test method taking a value class whose box fits its compiled type now gets
  the value inside** (#168), as it already did on JUnit 6.1. These are the value classes in the
  note above, `AnyBox`, `Box<T>`, `Result<T>` and `Label`, and a value class over one of them.
  JUnit 6.0 calls the test with `Method.invoke`, so the test was given the box where its code
  expected the value: `box.value` was the box itself, `box.value` of a `Box<Int>` threw a
  `ClassCastException`, and `result.isSuccess` was true for a failure. A test body that passed with
  the box can now fail, such as one that calls `result.getOrThrow()` and ignores the result, or
  compares `box.value` with a box, as `assertEquals(AnyBox("x"), box.value)` does. The same goes
  for such a box from another extension's parameter resolver. On any JUnit version, an
  `InvocationInterceptor` of your own that reads the test's arguments now sees a generated value
  of these classes unboxed, as the test gets it. Display names, report entries, filters and
  invocation counts don't change.

### Added

- **Kotlin 2.2 projects, such as Spring Boot 4.0's, can use the library** (#170). It's still
  compiled by Kotlin 2.4, but its classes are built for Kotlin 2.2, so a 2.2 compiler reads them.
  With 4.1.0 it failed: `The actual metadata version is 2.4.0, but the compiler version 2.2.0 can
  read versions up to 2.3.0`. Kotlin 2.3 projects, such as Spring Boot 4.1's, already compiled
  against 4.1.0, since a 2.3 compiler reads 2.4 metadata. They're now inside the supported range.
  The POMs still ask for `kotlin-stdlib` and `kotlin-reflect` 2.4.21 at run time, as before. A
  Maven project on Kotlin 2.2 without Spring Boot's dependency management declares its own
  `kotlin-reflect`, as the README describes. The annotation processor needs KSP2, from
  2.2.21-2.0.4. In the class files, only what the compiler records for Kotlin changes: the Kotlin
  metadata, which is 2.2's and so no longer repeats the classes' annotations as 2.4's does, and one
  coroutine's debug metadata.

### Fixed

- **Conventional filters no longer pick up methods that aren't filters** (#124). A test of its own
  named `<test>_filter_<something>` (`@Test`, `@ParameterizedTest`, `@GeneratedParametersTest` or any
  other JUnit test annotation), or a method the compiler generates for a `<test>_filter_<name>`
  filter - for a lambda or local function inside it, or for a default argument - used to be taken as
  a filter of `<test>`.
  That failed the test with errors such as `Filter [price_filter_applies] must be static…` or
  `Filter [prices_filter_small$lambda$0] declares [$start]…`.
- **More places for filters and `@ValuesFrom` functions** (#121): a named companion object, an
  `internal` function, an interface the test class implements directly or through a superclass,
  and for a `@Nested` class the classes enclosing it. Naming one in `filters = [...]` or
  `@ValuesFrom` used to fail with `No filter named […]` or `no function named […]`. Conventional
  filters are now looked for on the class running the test rather than the one declaring it, so
  they also apply to inherited tests and to an interface's default tests.
- **Overloaded filters and `@ValuesFrom` functions are chosen the same way every time** (#122).
  Which overload was used depended on the order reflection listed methods in, so a test could pass
  in one run and fail in the next with `Filter [...] declares [label], which is not a generated
  parameter of the test` or `[pts] must take no arguments, but takes 1`. A filter now uses the
  overload whose parameters all match generated parameters, even beside a `@JvmStatic` or public
  overload that doesn't match, which used to be chosen every time and fail the test. `@ValuesFrom`
  uses the overload that takes no arguments, and the annotation processor checks that overload too,
  so declaring `pts(n: Int)` before `pts()` no longer fails the build. An override that narrows the
  return type, such as `override fun pts(): List<Int>` for an interface's `fun pts(): T`, is used
  rather than the bridge the compiler adds for it, which sometimes failed with `[pts] must return a
  List, Sequence or array, but returns Any`. If no overload of a filter can filter the test, the
  failure lists what's wrong with each one.
- **Filters work without `javaParameters` or `-parameters`** (#120). Kotlin filters failed with
  `Filter [...] declares [arg0], which is not a generated parameter of the test` unless compiled
  with `javaParameters`, which isn't Kotlin's default. They now bind by the names in Kotlin's
  metadata, `@JvmSynthetic` ones included. Java filters read their names from the debug
  information, so they also bind for a test whose first parameter is resolved by another
  extension, such as `TestInfo`. Messages about a filter's parameters, and `@ValuesFrom` messages
  for Java tests, name parameters as declared rather than `arg0`. A filter that still binds to a
  Java test by position, whether it's in Java or in Kotlin compiled without `javaParameters`, logs
  a warning, once for each test that uses it, when the class files record no names or the
  filter's names aren't the test's. Display names and report entries are unchanged: for Java they
  still need `-parameters` to show declared names.
- **A filter that throws is named, with the combination it threw on** (#123). The test used to
  fail with a bare `InvocationTargetException: null`. It now fails with an `InvalidFilterException`
  such as `Filter [ordered_filter] on [start=2, end=1] threw IllegalStateException: boom`, with the
  filter's exception as its cause, as a throwing `@ValuesFrom` function already did. An
  `OutOfMemoryError` is now thrown as it is, so JUnit stops the run, as for any `OutOfMemoryError`.
- **A Kotlin filter parameter that isn't nullable is rejected for a parameter that generates
  null** (#123), from `@WithNull` or a nullable type, with the message a primitive one gets:
  `Filter [label_filter] declares [label] as String, which cannot hold the null this parameter
  generates`. It's rejected before anything runs where Kotlin's own null check would fail the test
  once the null reached the filter, with a `NullPointerException` from inside it: in a filter that
  isn't `private`, unless another filter of the test takes the same parameter and can hold the
  null. A value class is judged by its Kotlin type, so `name: Name` is rejected and `name: Name?`
  accepted. One over a nullable type, such as `Nickname(val value: String?)`, still takes the null
  as `Nickname(null)`. A `private` filter and a Java filter take the null as before. Any filter
  that then throws on the null is reported as a throwing filter.
- **A filter over a value class wrapping `Any` or a type parameter, or implementing the interface
  it wraps, gets the value its Kotlin declaration says** (#115). That's the value the test method
  gets too, on every JUnit version (#168). Given the box, a filter declaring `box: Box<Int>`
  failed the test with `InvocationTargetException: null`, caused by a `ClassCastException`, and
  one declaring `box: AnyBox` rejected everything:
  `All 2 generated combinations were rejected by [anyBox_filter]`. Values are now unboxed as far
  as the filter's Kotlin parameter types say. A filter with a context parameter is still given the
  box, as a Java filter is: its Kotlin parameters don't line up with its compiled ones. A filter
  declaring `amount: Money` still takes a generated `Long`, both being a `long` in the signature.
- **A source for the innermost type generates a value class over another value class** (#115).
  `@LongSource` on `wallet: Wallet`, for `Wallet(val money: Money)`, failed with `Unable to find a
  suitable data provider for parameter [wallet]`, though `@ValuesFrom` worked. A value that an
  inner value class's `init` rejects fails only its own invocation, naming that class.
- **A filter with a context parameter and a value-class parameter fails with a message** (#115),
  rather than `IndexOutOfBoundsException: Index 1 out of bounds for length 1`. Its Kotlin
  parameters don't line up with its compiled ones, so it's judged by its compiled signature alone:
  `Filter [rule] declares [amount] as long, but the generated parameter is Money`.
- **A test method taking some combinations of value classes no longer fails on JUnit 6.1**
  (#168). JUnit 6.1 has kotlin-reflect call the test when an argument is a value class's box, and
  kotlin-reflect takes every value-class argument to be boxed. So a test taking `Money`, passed
  unboxed as a `long`, beside a box such as an `AnyBox`, a `Money?` or a `Box<Money>`, failed with
  `object is not an instance of declaring class`. One taking `Wallet?`, for
  `Wallet(val money: Money)`, failed with `argument type mismatch` for every value but null. When
  an argument is a box, the test is now called with `Method.invoke`, as JUnit 6.0 calls it, given
  each value as its compiled signature takes it. Otherwise JUnit calls it, as before, and so it
  does a `suspend` test. On JUnit 6.1, a test that threw with a box among its arguments was
  reported as an `InvocationTargetException`, with its exception as the cause. So
  `assumeTrue(false)` failed the test rather than aborting it, and a
  `TestExecutionExceptionHandler` was given the `InvocationTargetException` rather than the test's
  exception. The test is now reported as what it threw: aborted for a failed assumption, and
  handed to the handler as it is.
- **A value class over a nullable type reaches the test method holding null** (#168), when it comes
  boxed from `@ValuesFrom` or a custom provider. `Nickname(null)`, for
  `Nickname(val value: String?)`, failed on every JUnit version with `ParameterResolver [...]
  resolved a value of type [...Nickname] for parameter [java.lang.String nickname] in method [...],
  but a value assignment compatible with [java.lang.String] is required`. So did
  `OuterMoney(null)`, for `OuterMoney(val inner: Money?)`. The null `@WithNull` adds already
  reached a `Nickname` test as `Nickname(null)`. On JUnit 6.1, a value class over a nullable value
  class failed holding a value too, such as `OuterMoney(Money(1))`, with `object is not an instance
  of declaring class`. These now run.

### Build and docs

- Builds enforce minimum line and branch test coverage for `extension`, `validation` and
  `annotation-processor` (#145). `./gradlew check` now runs `jacocoTestCoverageVerification`, which
  failed before checking anything. Each module's minimums sit just below the coverage when the
  gate was added, so a pull request that lowers coverage past them fails its `build` check.
- The release workflow creates the GitHub release. Its notes are this changelog's section for the
  version, followed by the release's pull requests grouped by label.
- `CHANGELOG.md` records each release's changes, starting from 4.0.0.
- Pull requests must pass a `changelog` check: an entry under `[Unreleased]`, a release-note label,
  and an Upgrade note for anything labeled `breaking`.
- `CLAUDE.md` gives Claude Code sessions the project's contribution rules.
- Releases build on JDK 17, as pull requests and `main` do, and run every project's build and tests
  before publishing. Before building, and again before publishing, they check that `main` hasn't
  moved, that the release tag doesn't exist yet, and that the deploy key can still reach the
  repository for pushing. The release plugin's tasks are listed by `./gradlew tasks`.
- JaCoCo 0.8.16 measures the coverage gate.
- `./gradlew test -PjunitVersion=6.0.3` runs every project's tests on another JUnit version, such
  as 6.0.3, the oldest this library supports (#168). Only the tests' runtime classpath changes.
- `./gradlew test -PkotlinRuntime=2.2.21` runs every project's tests on another `kotlin-stdlib` and
  `kotlin-reflect`, such as 2.2.21, the oldest this library supports (#170). Tests of context
  parameters, which kotlin-reflect reads from 2.4 on, are skipped on an older one.
- Pull request and `main` builds also build and test Kotlin 2.2.21 projects against the library
  (#170): in Gradle, with and without Spring Boot 4.0.9's dependency management and with the
  annotation processor under KSP 2.2.21-2.0.4, and in Maven. They also check that every published
  class carries Kotlin 2.2 metadata. `bash .github/scripts/consumer-smoke-test.sh` runs them
  locally.
- A `floor-versions` check runs every test on `kotlin-stdlib` and `kotlin-reflect` 2.2.21 and JUnit
  6.0.3, beside the `build` check (#170).

## [4.1.0] - 2026-11-14

### Upgrade notes

- **The JUnit engine is no longer a transitive dependency.** The published POM brings
  `junit-jupiter-api` at compile scope and `junit-jupiter-params` at runtime only. If your build
  relied on this library for the engine, add it yourself; this is JUnit's standard setup:
  `testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")`.
- **One test method can generate at most 1,000,000 invocations by default.** Above that, the test
  fails before running, with a message naming each parameter and how many values it contributes.
  Raise the limit with the `com.wesleyhome.test.jupiter.max.permutations` configuration parameter.
- **Invocation display names follow `@ParameterizedTest`.** They used to read `[1][0.1]` and now
  read `[1] value=0.1`. That matters if anything matches on display names, for example report
  parsing or CI filters. Use the new `name` attribute to choose the format.
- **The `validation` artifact:** `DateTimeRangeValidator.validate` takes a parse function of type
  `(String) -> T`, and a `null` format means "no format". This only matters if you call that
  artifact directly.

### Added

- **Pairwise generation** (#67): `@GeneratedParametersTest(strategy = GenerationStrategy.PAIRWISE)`
  covers every pair of values instead of every combination.
- **Kotlin value classes as parameters** (#64), from the built-in sources or custom providers. If a
  value class's `init` rejects a generated value, only that invocation fails.
- **`@ValuesFrom`** (#65): take a parameter's values from a function that returns a `List`,
  `Sequence` or array.
- **`MIN` and `MAX` keywords** for `LocalDate`, `LocalDateTime`, `LocalTime` and `Instant` value and
  range sources (#66). The default date formats also accept extended and negative years.
- **Filters:** a `<test>_filter` function, or functions listed in `filters = [...]`, skip invalid
  combinations before they run.
- **`@WithNull`:** adds a `null` case explicitly, from Kotlin or Java.
- **Display name patterns** with the `name` attribute: `{index}`, `{arguments}`,
  `{argumentsWithNames}`, `{displayName}`, `{0}`, `{1}`, ….
- **Report entries:** a per-test summary of what was generated, and each invocation's values with
  `com.wesleyhome.test.jupiter.report.values=true`.
- **A fixed clock** for offset-based random date and time sources:
  `com.wesleyhome.test.jupiter.clock.fixed.at`.
- **Public provider base classes:** `AbstractParameterDataProvider` and
  `AbstractAnnotatedParameterDataProvider`.
- **Compile-time checks of date and time ranges** in the annotation processor.

### Fixed

- `@InstantRangeSource` failed on every use (#72).
- `@LocalTimeSource` and `@LocalTimeRangeSource` failed on every use (#74), and a `LocalTime` range
  that stepped past midnight never ended (#73).
- Numeric ranges are computed by index: `0.0..1.0` by `0.1` gives exactly `0.1` … `1.0`, and
  `@LongRangeSource` is no longer truncated above 2^53.
- A range whose `min` equals its `max` is accepted.
- Parameters from other resolvers (`TestInfo`, `@TempDir`, Mockito, Spring) work alongside generated
  ones, and constructor and lifecycle parameters are left to their own resolvers.
- A test with no generated parameters runs once instead of failing the container.
- The provider registry is safe under parallel execution.
- Date ranges ending at `LocalDate.MAX`, `LocalDateTime.MAX` or `Instant.MAX` stop there instead of
  overflowing.

### Build and docs

- Kotlin 2.4.21, JUnit 6.1.3, KSP 2.3.14, Dokka 2.3.0 and Gradle 9.9.1.
- The docs site keeps every release, defaults to the latest one, and has a version selector.
- Pull requests are built and tested before merging; releases are pushed by a deploy key.

## [4.0.0] - 2026-05-30

### Upgrade notes

- **Requires JUnit 6** (6.1.0); 3.x was built against JUnit 5.11.
- **`@RandomInstantSource` is seeded by default**, so it generates the same values on every run.

### Build and docs

- Kotlin 2.3.21.
- Published through the Maven Central Portal.
- Versioned documentation at https://junit-params.wesleyhome.com/.

## Earlier versions

See the [3.0.0 release](https://github.com/wesleyhome-com/junit-jupiter-params-generated/releases/tag/junit-jupiter-params-generated-3.0.0)
and the repository's tags.

[Unreleased]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.1.5...HEAD
[4.1.5]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.1.4...v4.1.5
[4.1.4]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.1.3...v4.1.4
[4.1.3]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.1.2...v4.1.3
[4.1.2]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.1.1...v4.1.2
[4.1.1]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.1.0...v4.1.1
[4.1.0]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/v4.0.0...v4.1.0
[4.0.0]: https://github.com/wesleyhome-com/junit-jupiter-params-generated/compare/junit-jupiter-params-generated-3.0.0...v4.0.0
