# TestGamut

TestGamut extends JUnit Jupiter parameterized tests with generated parameter values for numbers, date/time types, strings, booleans, and enums.

It is designed to reduce `@MethodSource` boilerplate while preserving type safety and adding compile-time validation for supported annotations.

TestGamut's artifact is `com.wesleyhome.test:junit-jupiter-params-generated`.

## Installation

### Runtime Extension

Gradle:

```kotlin
dependencies {
    testImplementation("com.wesleyhome.test:junit-jupiter-params-generated:<latestVersion>")
}
```

Maven:

```xml
<dependency>
    <groupId>com.wesleyhome.test</groupId>
    <artifactId>junit-jupiter-params-generated</artifactId>
    <version>${latestVersion}</version>
    <scope>test</scope>
</dependency>
```

Import the JUnit BOM as well, `org.junit:junit-bom`, so all your JUnit artifacts stay on one version:
with `testImplementation(platform("org.junit:junit-bom:<junitVersion>"))` in Gradle, or under
`<dependencyManagement>` in Maven. Spring Boot's dependency management already does this.

On Kotlin 2.2 or 2.3 with Maven, and without Spring Boot's dependency management, also declare
`kotlin-reflect` at your Kotlin version, as described under
[Compatibility Matrix](#compatibility-matrix).

### Annotation Processor (Optional, recommended)

Gradle (KSP):

```kotlin
plugins {
    id("com.google.devtools.ksp") version "<kspVersion>"
}

dependencies {
    kspTest("com.wesleyhome.test:annotation-processor:<latestVersion>")
}
```

Use `kspTest`, not `ksp`. From KSP 2.3.10 on, `ksp` leaves out test sources, so your tests aren't
checked, and nothing says so. KSP also needs the Kotlin plugin, `kotlin("jvm")`, even if all your
tests are Java.

Maven, with the third-party [ksp-maven-plugin](https://github.com/kpavlov/ksp-maven-plugin), because
KSP has no Maven plugin of its own:

```xml
<plugin>
    <groupId>me.kpavlov.ksp.maven</groupId>
    <artifactId>ksp-maven-plugin</artifactId>
    <version>${kspMavenPluginVersion}</version>
    <executions>
        <execution>
            <goals>
                <goal>process-test</goal>
            </goals>
            <configuration>
                <sourceDirectory>src/test/kotlin</sourceDirectory>
                <sourceDirs>
                    <sourceDir>src/test/java</sourceDir>
                </sourceDirs>
            </configuration>
        </execution>
    </executions>
    <dependencies>
        <dependency>
            <groupId>com.wesleyhome.test</groupId>
            <artifactId>annotation-processor</artifactId>
            <version>${latestVersion}</version>
        </dependency>
    </dependencies>
</plugin>
```

The processor has to be a dependency of the plugin: as a dependency of the project, it never runs.

The directory in `<sourceDirectory>` has to exist. If it doesn't, the plugin skips `<sourceDirs>`
too, and logs only `Source directory does not exist, skipping KSP processing`. If other directories
have tests, list them in `<sourceDirs>`, where a missing one does no harm. If all your tests are Java,
leave out `<configuration>`: the plugin then checks the project's `<testSourceDirectory>`,
`src/test/java` by default.

With either build tool, to see that the processor runs, give a range a `min` above its `max`. The
build should fail before any test runs, with an error marked `[ksp]` in Gradle or `[ksp:test]` in
Maven. Without that mark, the processor didn't run: the test itself fails with the same message.

## Compatibility Matrix

| Component | Supported | Verified against |
| --- | --- | --- |
| Java | 17+ | 17 (class file major version 61) |
| Kotlin/JVM | 2.2+ | 2.4.21, with the full suite re-run on `kotlin-stdlib` and `kotlin-reflect` 2.2.21, and Kotlin 2.2.21 projects built against it: Gradle with and without Spring Boot 4.0.9's dependency management, and Maven |
| KSP, for the annotation processor | KSP2, 2.2.21-2.0.4+ | 2.2.21-2.0.4 in that Kotlin 2.2.21 Gradle project, and 2.2.21-2.0.4 and 2.3.16 in the processor's tests |
| JUnit Jupiter | 6.0.3+ | 6.1.3, with the full suite re-run against 6.0.3, and weekly against the newest JUnit 6 release, milestones and release candidates included |
| Gradle | any version supporting the above | 9.9.3 |
| Maven | `test` scope for the extension | 3.9.11, and the CI runner's |
| ksp-maven-plugin, for the annotation processor in Maven | 0.5.0 | 0.5.0, run by hand on Maven 3.9.11 and 3.10.3, with Kotlin 2.2.21, 2.3.21, 2.4.21 and 2.5.0 |

TestGamut is compiled by Kotlin 2.4 for Kotlin 2.2, Spring Boot 4.0's: its classes carry Kotlin
2.2 metadata, which compilers from 2.2 on read. The extension asks for the `kotlin-stdlib` and
`kotlin-reflect` of the Kotlin it's compiled with, 2.4.21, at run time:

- In a Spring Boot 4.0 or 4.1 project, Boot's dependency management sets them to its own Kotlin
  version, 2.2.21 or 2.3.21, and TestGamut runs on it.
- In a Gradle project on Kotlin 2.2 or 2.3 without it, they stay off the compile classpath: your
  code compiles against your own `kotlin-stdlib`, and your tests run on 2.4.21's. A newer standard
  library runs code compiled for an older one.
- In a Maven project on Kotlin 2.2 or 2.3 without it, declare `kotlin-stdlib` and `kotlin-reflect`
  at your own Kotlin version, `kotlin-reflect` with `test` scope. Your declarations are nearer than
  TestGamut's, so they win.

Without that `kotlin-reflect`, Maven puts 2.4.21's on the test classpath, for both compiling and
running, next to your older `kotlin-stdlib`. That can fail in two ways:

- On Kotlin 2.2, the tests don't compile, because the compiler can't read `kotlin-reflect` 2.4.21:
  `The binary version of its metadata is 2.4.0, expected version is 2.2.0`.
- On Kotlin 2.3.0 and 2.3.10, the tests compile, but every generated test fails with
  `NoClassDefFoundError: kotlin/jvm/internal/KotlinGenericDeclaration`. `kotlin-reflect` 2.4.21
  needs that class, and `kotlin-stdlib` has it only from 2.3.20 on.

The optional annotation processor runs under KSP, which reads a module's Kotlin and Java sources, so
it validates tests in both. Without the processor, misconfigured annotations surface when the test
runs rather than when it compiles.

## Getting Started

```kotlin
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import org.junit.jupiter.api.Assertions.assertTrue

class GettingStartedTest {

    @GeneratedParametersTest
    fun testWithGeneratedParameters(@IntRangeSource(min = 1, max = 10) value: Int) {
        assertTrue(value in 1..10)
    }
}
```

## Core Sources

- Numeric ranges: `@IntRangeSource`, `@LongRangeSource`, `@DoubleRangeSource`, `@FloatRangeSource`
- Numeric explicit values: `@IntSource`, `@LongSource`, `@DoubleSource`, `@FloatSource`
- Date/time ranges: `@InstantRangeSource`, `@LocalDateRangeSource`, `@LocalDateTimeRangeSource`, `@LocalTimeRangeSource`
- Date/time explicit values: `@InstantSource`, `@LocalDateSource`, `@LocalDateTimeSource`, `@LocalTimeSource`
- Random date/time: `@RandomInstantSource`
- Other types: `@StringSource`, enums, booleans
- Values from a function, for data classes and nested objects: `@ValuesFrom` (see [Values From a Function](#values-from-a-function))

### Date and Time Formats

Dates are read as `yyyy-MM-dd`, date-times as `yyyy-MM-dd HH:mm` and times as `HH:mm`, unless `dateFormat`,
`dateTimeFormat` or `timeFormat` says otherwise. Instants are always ISO-8601.

Write `MIN` or `MAX` in place of a value for the type's own `MIN` or `MAX`. This works in every date and time value
and range source, whatever the format:

```kotlin
@GeneratedParametersTest
fun acceptsEveryDate(@LocalDateSource(["MIN", "2024-02-29", "MAX"]) date: LocalDate) {
    // LocalDate.MIN, an ordinary date, LocalDate.MAX
}

@GeneratedParametersTest
fun lastWeekOfTime(@LocalDateRangeSource(min = "+999999999-12-25", max = "MAX") date: LocalDate) {
    // the last seven days LocalDate can hold
}
```

- `MAX` is the type's exact maximum, such as `LocalDateTime.MAX` at `23:59:59.999999999`, which `HH:mm` can't write.
- Only the uppercase words are keywords; `min` and `Max` are parsed like any other value.
- A range can run all the way to `MAX` and stops at the last value instead of overflowing. Mind the step, though:
  `min = "MIN", max = "MAX"` a day at a time is about 730 billion dates, which the
  [invocation ceiling](#parameter-combinations) refuses before creating any.
- Dates near the edges can be written out too. The default formats accept the year 0 and negative years, as in
  `-0500-03-15`. A year always has at least four digits, and one with more than four needs its sign, as in
  `+10000-01-01`.
- A custom format is used exactly as given. In a pattern, `yyyy` is the year of the era and can't be negative, so
  write `uuuu` to reach negative years with your own format.
- The annotation processor accepts the same values at compile time.
- `@RandomInstantSource` doesn't take the keywords, because it picks values by epoch millisecond, which can't
  reach `Instant.MIN` or `Instant.MAX`.

### Date and Time Increments

A date or time range's `increment` is either an ISO-8601 period, such as `P1D` or `P1M`, or a duration, such as
`PT30M`, not both at once. It defaults to a day for `@LocalDateRangeSource` and an hour for the others. Each type
takes only the units it can add:

| Source                      | Units                         | Example       |
|-----------------------------|-------------------------------|---------------|
| `@LocalDateRangeSource`     | days, weeks, months, years    | `P1W`, `P1M`  |
| `@LocalTimeRangeSource`     | hours, minutes, seconds       | `PT15M`       |
| `@InstantRangeSource`       | days, hours, minutes, seconds | `P1D`, `PT1H` |
| `@LocalDateTimeRangeSource` | any of them                   | `P1M`, `PT1H` |

The increment has to move each value forward. Zero and negative increments are refused, and so is a period whose parts
pull against each other until a step stops moving forward, such as `P1M-30D`. For values in descending order, give a
positive increment with `ascending = false`:

```kotlin
@GeneratedParametersTest
fun countdown(@LocalTimeRangeSource(min = "09:00", max = "10:00", increment = "PT15M", ascending = false) time: LocalTime) {
    // 10:00, 09:45, 09:30, 09:15, 09:00
}
```

The annotation processor reports a bad increment at compile time, except a period that only stops moving forward
partway through the range, which is found when the values are created.

## Parameter Combinations

When multiple parameters are generated, TestGamut uses a **Cartesian product**.

Invocation count:

```text
totalInvocations = product(parameterOptionCounts)
```

Example:

```kotlin
@GeneratedParametersTest
fun combinations(
    @IntRangeSource(min = 1, max = 3) first: Int,      // 3 values
    @IntRangeSource(min = 10, max = 12) second: Int    // 3 values
) {
    // Runs 9 times (3 * 3)
}
```

CI warning: two larger ranges can multiply quickly (for example, `100 x 100 = 10,000` invocations).

A product above one million invocations is refused before any test runs, with a message naming each
parameter and its option count. Raise or lower that with a configuration parameter, a whole number
of at least 1:

```properties
# junit-platform.properties
com.wesleyhome.test.jupiter.max.permutations=5000000
```

## Pairwise Combinations

`strategy = PAIRWISE` runs enough combinations that **every pair of parameters appears with every
pair of their values**, and no more:

```kotlin
@GeneratedParametersTest(strategy = PAIRWISE)
fun settings(
    @StringSource(["chrome", "firefox", "safari"]) browser: String,
    @StringSource(["windows", "mac", "linux"]) os: String,
    @StringSource(["en", "fr"]) locale: String
) {
    // 9 invocations instead of 18
}
```

Most defects are triggered by one value, or by two interacting. Pairwise keeps that reach for a
fraction of the invocations, and unlike sampling it is a stated guarantee rather than a hope. What
it gives up is combinations needing **three or more** specific values at once: in the example above
`chrome + windows + fr` never runs.

Whether that trade is acceptable depends on what a test asserts, so it is opt in per method and
never a default.

### The saving comes from parameter count, not value count

| Parameters | Cartesian | Pairwise |
| --- | --- | --- |
| 2 params, 3 values each | 9 | **9, no saving at all** |
| 3 params (3, 3, 2) | 18 | 9 |
| 6 params (3, 3, 2, 3, 3, 4) | 648 | ~12-16 |
| 10 params, 3 values each | 59,049 | ~15-20 |

With two parameters the single pair *is* the whole product, so there is nothing to collapse.
Pairwise is a tool for wide test methods; it does nothing for `@IntRangeSource(1..100)` twice, which
still yields 10,000 rows.

### With filters

Say Safari only exists on mac:

```kotlin
@GeneratedParametersTest(strategy = PAIRWISE)
fun rendersOnSupportedPlatforms(
    @StringSource(["chrome", "firefox", "safari"]) browser: String,
    @StringSource(["windows", "mac", "linux"]) os: String,
    @StringSource(["en", "fr"]) locale: String
) { ... }

companion object {
    @JvmStatic
    fun rendersOnSupportedPlatforms_filter(browser: String, os: String): Boolean =
        browser != "safari" || os == "mac"
}
```

The pairs to cover are taken from the combinations the filter accepts, not from the value lists:

- `safari + windows` is not a pair any accepted combination contains, so it is never demanded and
  never reported as missing.
- `safari + mac` **is** reachable, so it is still guaranteed to appear.

Building a covering array first and filtering afterwards would instead drop whichever row happened
to carry `safari + mac`, and the guarantee would quietly stop holding while still being advertised.
That is the reason the two features are wired together rather than layered.

A compiled version of this, checked by the annotation processor, is `examples.Pairwise` in the
`examples` module.

### Notes

- Selection is deterministic. The same test picks the same combinations on every run and every
  machine, and they are emitted in generation order.
- Selection is greedy, so the row count is small but not provably minimal.
- Pairwise reduces what *runs*, not what is generated, so the invocation ceiling still applies to
  the full product and `generated.invocations` still reports it. The report summary names the
  strategy when it is not `CARTESIAN`.

## Filtering Combinations

A Cartesian product generates combinations that are invalid, not merely uninteresting - a `start`
after its `end`, a currency that does not exist in the selected country. Skipping those in the test
body with `Assumptions.assumeTrue` still generates, schedules and runs them, and reports them as
skipped. A filter removes them before an invocation exists.

Name a method after the test and it applies automatically:

```kotlin
@GeneratedParametersTest
fun ordered(
    @IntRangeSource(min = 1, max = 3) start: Int,
    @IntRangeSource(min = 1, max = 3) end: Int
) {
    // runs 6 times, not 9
}

companion object {
    @JvmStatic
    fun ordered_filter(start: Int, end: Int): Boolean = start <= end
}
```

A filter declares only the parameters it is about, matched **by name**, so several small rules
compose instead of one predicate that has to know about everything. A combination runs only if every
filter accepts it. The names come from Kotlin's metadata, or for Java from `-parameters` or the
debug information Gradle and Maven compile with by default, so no compiler flag is needed. See
[Parameter Names](#parameter-names) for the Java filters that still bind by position, as they did
before names were read. Use a suffix when a test has more than one:

```kotlin
@JvmStatic fun prices_filter_ordered(start: Int, end: Int): Boolean = start <= end
@JvmStatic fun prices_filter_currency(currency: Currency, country: Country): Boolean =
    currency in country.currencies
```

Name filters explicitly to share a rule between tests. Explicit and conventional filters both apply:

```kotlin
@GeneratedParametersTest(filters = ["startBeforeEnd"])
fun prices(...)
```

### Rules

- A filter must be **static**, or declared in a **companion object**, named or not. Filtering
  happens before the test instance exists, which is the same constraint `@MethodSource` has.
- Filters are looked for on the class running the test, then its superclasses, then the interfaces
  it and its superclasses implement. Kotlin doesn't allow a companion object in a `@Nested` class,
  so the classes enclosing it come after that, each with its own superclasses and interfaces. The
  first class with a function of that name wins, so a subclass's `<test>_filter` applies to a test
  it inherits. If that class has several functions of that name, the overload rule below picks one.
- An enclosing class's `<test>_filter` applies to a test of that name in its `@Nested` classes,
  unless the enclosing class, or a class between them, has a test of that name of its own, declared
  or inherited. The filter is then taken to be that test's. `filters = [...]` always looks in
  enclosing classes.
- An `internal` filter is found by the name it's declared with, although its compiled name has the
  module name appended. The compiled name works too. Where one class has several functions of that
  name, an `internal` one doesn't displace the function 4.1.0 chose.
- Parameter types must match the generated parameter. A supertype is fine - `Number` accepts a
  generated `Int` - but a filter declaring `Long` against a generated `Int` is rejected rather than
  silently widened by reflection.
- A filter parameter must hold the null its parameter generates, from `@WithNull` or a nullable
  type. A primitive is rejected before anything runs. So is a Kotlin type that isn't nullable, such
  as `String` or a value class like `Name`, where Kotlin's own null check would fail the test once
  the null reached it: in a filter that isn't `private`, unless another filter of the test takes the
  same parameter and can hold the null. That one may turn the null away first. Conventional filters
  run before the ones in `filters = [...]`, which run in the order listed, but conventional filters
  run among themselves in no fixed order. A `private` Kotlin filter has no null check, so it takes
  the null, as a Java filter's object types do. So does a value class over a nullable type:
  `Nickname(val value: String?)` takes it as `Nickname(null)`. A filter that throws on the null is
  reported as a filter that throws, below.
- A filter must return `Boolean` and must not return null.
- A filter that throws fails the test. The message names the filter and the combination it threw
  on, as `{argumentsWithNames}` shows it, and the exception is the cause:

  ```text
  Filter [ordered_filter] on [start=2, end=1] threw IllegalStateException: boom
  ```

  With `CARTESIAN`, the invocations before that combination have run. `PAIRWISE` checks every
  combination before choosing, so nothing has. An `OutOfMemoryError` is thrown as it is.
- A filter's name can be **overloaded**. The overload used is the one that can filter the test:
  every parameter binds to a generated parameter (see [Parameter Names](#parameter-names)), with
  a type that can hold it, and it returns `Boolean`. Where several in the nearest class can, a
  public one comes before an `internal` one, then a static or `@JvmStatic` one before one declared
  only in a companion object. If that still leaves more than one, the test fails and lists them.
  Which one applied used to depend on the order reflection listed them in, and that can change
  between builds. `@JvmOverloads` makes overloads too:
  `@JvmOverloads fun upTo(start: Int, end: Int = 2)` filters a test that generates only `start`,
  but is ambiguous for one that generates both. An overload that bound by position before, and
  whose names now say otherwise but don't all match, fails the test rather than giving way to
  another overload.
- If every combination is rejected, the test fails and the message names the filters responsible.
- Filtering reduces what *runs*, not what is *generated*, so the invocation ceiling still applies to
  the full product and `generated.invocations` still reports it.

A filter that no test uses is ignored without a word when the tests run, so the annotation processor
warns about one it finds in a class that declares generated tests, and says what to change:

```text
[old_filter] looks like a filter, but there's no @GeneratedParametersTest named [old] that would use it, so it filters nothing. Rename it after the test it filters, such as [renamed_filter], or add filters = ["old_filter"] to that test.
```

So renaming a test doesn't silently leave its filters unused. The processor only warns when the
function looks like one of the class's own filters:

- It's named `<something>_filter` or `<something>_filter_<rule>`, and returns `Boolean`.
- All its parameters are parameters of one test, by name and type.
- No test that the processor can see uses it, by its name or in `filters = [...]`. That includes
  inherited tests, and the tests of `@Nested` classes and subclasses.
- Its name appears nowhere else in its file. A function that's called there is a helper.

What the processor can't see is a test in another module, or a call from another file. If a base class
has a filter for a subclass in another module, declare the base class `abstract`: the processor doesn't
warn about the filters of abstract and sealed classes and interfaces. In an incremental build it can
also miss a subclass in another package. And KSP leaves out a constant it can't evaluate, such as
`" a_filter ".trim()`, from a `filters` list, so if the list has other names too, write that name out.

The processor doesn't warn about a filter in a class without generated tests of its own, such as one
that only inherits its tests or only has them in `@Nested` classes, nor about a top-level function.

## Invocation Display Names

Each invocation is named by its number and its generated values:

```text
[1] value=1
[2] value=2
```

JUnit 6 writes a `@ParameterizedTest`'s names differently, as in `[1] value = 1`. It also quotes text and
shortens long values, which these names don't, so an empty string shows as `value=`.

Override the pattern with `name`:

```kotlin
@GeneratedParametersTest(name = "{index}: {0} times {1}")
fun multiplies(
    @IntRangeSource(min = 1, max = 3) left: Int,
    @IntRangeSource(min = 1, max = 9) right: Int
) {
}
```

| Placeholder | Renders |
| --- | --- |
| `{index}` | the 1-based invocation number |
| `{arguments}` | the generated values, comma separated |
| `{argumentsWithNames}` | the generated values as `name=value`, comma separated |
| `{displayName}` | the test method's own display name |
| `{0}`, `{1}`, ... | a single generated value, by position |

Only generated parameters are listed. A parameter resolved by another extension - `TestInfo`,
`@TempDir`, an injected mock - is not named and does not shift the `{0}`, `{1}` positions.

`name` can't be blank: a blank one fails the test, and the annotation processor reports it at
compile time. An invocation whose name comes out blank, such as `{0}` for an empty string, is named
`[index]` instead, such as `[2]`.

### Parameter Names

Filters and `{argumentsWithNames}` both use the names parameters were declared with, which have to
be recorded in the compiled class files.

- **Kotlin** records them in its own metadata, so Kotlin sources need nothing.
- **Java filters** find them either way Java records them: with `-parameters`, or in the debug
  information that `-g` adds. Gradle and Maven compile with `-g` by default, so a default build
  needs nothing. `@ValuesFrom` messages use these names too.
- **Java display names** use `-parameters` names only. Without them, `{argumentsWithNames}` and the
  `generated.parameters` report entry show `arg0`, `arg1`.

#### When a filter binds by position

A Java test compiled without `-parameters` has names only in its debug information, if at all, and
4.1.0 bound filters to it by position: a filter's first parameter took the test's first, whatever
either was called. That applies when the filter has no `-parameters` names either, which is the
case for a Java filter compiled the same way and for a Kotlin filter compiled without
`javaParameters`. Position still decides those, so a filter that repeats the test's parameters in
order keeps working, whatever it calls them. That includes a filter shared by tests whose names
differ.

Names decide instead when one of the filter's names belongs to a generated parameter at another
position: `endNotOne_filter(int end)` on `test(int start, int end)` filters on `end`, not `start`. The
filter's names then all have to be the test's, as everywhere else.

When position decides and names could have told it otherwise, the filter logs a warning, once for
each test that uses it:

- One side doesn't record names, as with `-g:none`:

  ```text
  Filter [ordered_filter] binds to the parameters of [ordered] by position, because the class files don't record their names. Compile with -parameters to bind by name.
  ```

- The filter's names aren't all the test's:

  ```text
  Filter [loBeforeHi] binds to the parameters of [ordered] by position, because the test has no parameter named [lo, hi]. Name the filter's parameters as the test does to bind by name.
  ```

A filter whose names aren't recorded anywhere, such as one from a jar compiled with `-g:none`,
binds by its `arg0`, `arg1`. So with a test whose names are recorded (Kotlin, or Java with
`-parameters`), it fails with `declares [arg0], which is not a generated parameter of the test`, as
it did in 4.1.0. With a Java test compiled without `-parameters`, it binds by position and logs the
first warning.

To record the names everywhere, compile Java with `-parameters`:

```kotlin
// Gradle
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}
```

```xml
<!-- Maven -->
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <parameters>true</parameters>
    </configuration>
</plugin>
```

## Report Entries

Each test method publishes a summary of what it generated, which is what answers "why does this
test have four thousand cases?" from the report rather than by reading the annotations:

```text
generated.invocations = 4320
generated.parameters  = min=8 x max=6 x increment=5 x dateFormat=6 x ascending=3
```

The generated values themselves are in the display name. They can also be published as structured
entries, one per invocation, for when the display name is truncated by a report viewer or when
something downstream needs to read the values back:

```properties
# junit-platform.properties
com.wesleyhome.test.jupiter.report.values=true
```

```text
generated.left  = 501
generated.right = 1
```

Values are written as the display name writes them, arrays by their contents. A blank value is
quoted, with anything but spaces escaped, such as `""` or `"\t"`, since a report entry can't be
blank.

That is off by default because a ten thousand invocation product means ten thousand entries. The
summary is on by default and costs one entry per test method; turn it off with
`com.wesleyhome.test.jupiter.report.summary=false`.

## Null Values

Add `@WithNull` to generate a `null` case alongside a parameter's other values:

```kotlin
@GeneratedParametersTest
fun handlesMissingName(@StringSource(["ada", "grace"]) @WithNull name: String?) {
    // runs with "ada", "grace", null
}
```

```java
@GeneratedParametersTest
void handlesMissingName(@StringSource(values = {"ada", "grace"}) @WithNull String name) {
}
```

The null is generated last, after the parameter's other values.

A Kotlin parameter declared nullable also gets a null case today, inferred from its type. That
inference is Kotlin-only - a Java `Integer` is nullable and never receives one - and it says nothing
at the use site about what the test will run. It still works, but the annotation processor warns
where it is relied on, and it will be removed in a future release. Prefer `@WithNull`.

`@WithNull` on a type that cannot hold null, such as a Kotlin `Int` or `String` or a Java `int`, is an
error. On a Kotlin type such as `String`, a filter that drops every null case keeps the test running,
and a null the filter lets through fails its own invocation with the same message.

In a `suspend` test, only a type that compiles to a primitive, such as `Int`, is an error. Kotlin
doesn't check a suspending function's parameters, so on any other type the test receives the null.

## Value Classes

A parameter typed as a Kotlin `@JvmInline value class` takes its values from any source for the
type it wraps. Each value is built through the class's constructor, so its `init` checks run:

```kotlin
@JvmInline
value class Money(val cents: Long) {
    init {
        require(cents >= 0) { "cents must be >= 0" }
    }
}

@GeneratedParametersTest
fun formatsAmounts(@LongSource([0, 1, 250]) amount: Money, @IntSource([1, 2]) quantity: Int) {
    // runs with Money(cents=0), Money(cents=1) and Money(cents=250), each with quantity 1 and 2
}
```

This works for value classes over primitives, `String` and object types, and over other value
classes: `@LongSource` generates a `Wallet(val money: Money)` too. A custom provider can also
produce the value class directly, for a type no built-in source covers:

```kotlin
@JvmInline
value class HouseholdId(val value: UUID)

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(HouseholdIdSourceDataProvider::class)
annotation class HouseholdIdSource

class HouseholdIdSourceDataProvider : AbstractAnnotatedParameterDataProvider<HouseholdId, HouseholdIdSource>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<HouseholdId> =
        listOf(HouseholdId(UUID.fromString("00000000-0000-0000-0000-000000000001")))
}

@GeneratedParametersTest
fun loadsHousehold(@HouseholdIdSource id: HouseholdId) {
}
```

If `init` rejects a generated value, the invocation that would have received it fails, and the
others still run. The failure names the parameter, the value and the reason:

```text
Generated value [-1] for parameter [amount] was rejected by Money: IllegalArgumentException: cents must be >= 0
```

A filter can't skip a rejected value either; the invocation runs and fails.

Display names and report entries show the value class's `toString`, such as `Money(cents=250)`.
`@WithNull` works on a nullable value class (`amount: Money?`). On a non-null value class over a
primitive it is an error, because the compiled method takes a `long` there.

Filters can declare the value-class parameter as itself (`fun formatsAmounts_filter(amount: Money)`).
Declaring the underlying type (`amount: Long`) is an error: both compile to `long`, so the Kotlin
declaration is the only thing that tells them apart. For a parameter that generates null, declare
it nullable in the filter too (`amount: Money?`), unless the value class wraps a nullable type.
A filter gets the value its Kotlin declaration says, whatever the value class wraps: `Any`, a type
parameter as in `Box<T>`, an interface it implements, or another value class. That's the value the
test method gets too, on every supported JUnit version. A filter with a context parameter is given
the box, as a Java filter is: its Kotlin parameters don't line up with its compiled ones. A
generated null is read by each declared type its own way for a value class over a nullable type,
such as `Nickname(val value: String?)`: whatever the test declares, a filter's `Nickname` takes it
as `Nickname(null)`, and a filter's `Nickname?` as null.

A value class with no source annotation is left to other parameter resolvers, even when it wraps a
type such as `Boolean` that would otherwise be generated.

A compiled version of these, checked by the annotation processor, is `examples.ValueClasses` in the
`examples` module.

## Type Parameters

A parameter typed by a class's type parameter takes the type the test class binds it to, so a
generic contract test generates for each subclass:

```kotlin
abstract class SizeContract<T> {
    @GeneratedParametersTest
    fun size(@IntSource([0, 1, 10]) size: T) { /* ... */ }
}

class IntSizeTest : SizeContract<Int>()
```

A generic Kotlin interface works too, but Kotlin may add a method for the test to the class that binds
`T`, such as `size(int)` for the interface's `size(T)`, and JUnit takes that for a test as well. The test
still runs once: where JUnit finds both methods, the added one is skipped, and its reason names the other.
If the class, its superclasses and its interfaces declare the test more than once, such as with an
override or an overload with as many parameters, the added method fails, because it isn't clear which one
it stands for. Give them different names, or compile the interfaces and the classes that implement them
with `-jvm-default=no-compatibility`, which adds no such methods.

A compiled version of a generic interface, checked by the annotation processor, is
`examples.LinkedListTest` in the `examples` module.

A type parameter that isn't bound, such as a generic function's, takes its upper bound, `Any` unless
it declares one. If it declares several, it takes the first: `Comparable` for
`where T : Comparable<T>, T : Number`. A null case comes from `@WithNull` or a nullable declaration
(`size: T?`), not from the type it's bound to. Without a source annotation, such a parameter is left
to other parameter resolvers, even when it's bound to a type such as `Boolean` that would otherwise
be generated.

## Context Parameters and Suspending Tests

A context parameter is never generated. Like an extension receiver, it's left to other parameter
resolvers.

A test function can't have both context parameters and `suspend`: JUnit can't call one, as of 6.1.3,
whether it's a `@GeneratedParametersTest` or a plain `@Test`. JUnit's own message is `Unsupported
parameter kind: CONTEXT`; a `@GeneratedParametersTest` says what the cause is. Remove `suspend` and
wrap the body in `runBlocking<Unit>`. Without `<Unit>`, a body ending in `assertThrows`, for
example, gives the function another return type, and JUnit doesn't run it:

```kotlin
context(client: Client)
@GeneratedParametersTest
fun fetchesPages(@IntSource([1, 10]) size: Int) = runBlocking<Unit> {
    assertEquals(size, client.fetch(size).count())
}
```

As of 6.1.3, JUnit also can't discover a class that inherits a `suspend` test directly from a generic
interface, if one of the test's parameters is typed by the interface's type parameter. The whole test
run then fails, with `Failed to get Kotlin function for method`. A `@ParameterizedTest` fails the same
way:

```kotlin
interface StoreContract<T> {
    @GeneratedParametersTest
    suspend fun saves(@StringSource(["a", "b"]) value: T) { /* ... */ }
}

class TextStoreTest : StoreContract<String> // JUnit can't discover this class
```

Put a generic abstract class in between, and the test runs:

```kotlin
abstract class StoreTest<T> : StoreContract<T>

class TextStoreTest : StoreTest<String>()
```

## Values From a Function

No annotation can spell out a data class or a nested object. `@ValuesFrom` takes a parameter's
values from a function instead, and combines them with the other parameters like any other source:

```kotlin
data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    fun overlaps(other: DateRange): Boolean = start <= other.endInclusive && other.start <= endInclusive
}

class DateRangeTest {

    @GeneratedParametersTest
    fun overlapsIsSymmetric(@ValuesFrom("ranges") a: DateRange, @ValuesFrom("ranges") b: DateRange) {
        // runs with every ordered pair of the three ranges: nine invocations
        assertEquals(a.overlaps(b), b.overlaps(a))
    }

    companion object {
        @JvmStatic
        fun ranges(): List<DateRange> = listOf(
            DateRange(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31)),
            DateRange(LocalDate.of(2024, 1, 15), LocalDate.of(2024, 2, 15)),
            DateRange(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 3, 31))
        )
    }
}
```

The function takes no arguments and returns an array, a `Sequence`, or a `List`, `Set` or other
`Iterable` of the parameter's type. It is found by name the way a filter is: static, or in an object
or companion object, on the test class, its superclasses or its interfaces, and for a `@Nested`
class on the classes enclosing it. `@JvmStatic` is optional, and so is `public`. If the name is
overloaded, the overload that takes no arguments is used. If your tests run in parallel, see
[What Has to Be Thread-Safe](#what-has-to-be-thread-safe). To share a function between test classes,
name its class as well:

```kotlin
object Fixtures {
    fun ranges(): List<DateRange> = listOf(/* ... */)
}

@GeneratedParametersTest
fun overlapsItself(@ValuesFrom("com.example.Fixtures#ranges") range: DateRange) {
    assertTrue(range.overlaps(range))
}
```

A top-level function is named by the class its file compiles into: `com.example.FixturesKt#ranges`
for one declared in `Fixtures.kt`, or the name the file's `@file:JvmName` gives. A nested class can be
written `com.example.Fixtures.Dates#ranges` or, as the JVM names it, `com.example.Fixtures$Dates#ranges`.
In a Kotlin string, that `$` has to be escaped as `\$`.

```java
@GeneratedParametersTest
void overlapsIsSymmetric(@ValuesFrom("ranges") DateRange a, @ValuesFrom("ranges") DateRange b) {
}

static List<DateRange> ranges() {
    return List.of(/* ... */);
}
```

Values from a function work with everything else:

- **Filters and pairwise:** they see these values as they see any other.
- **`@WithNull`:** adds a null case after the function's values.
- **Value classes:** a function returning `List<Money>` works for a `Money` parameter.
- **Invocation ceiling:** the function's values count toward it. Reading stops once the ceiling is passed, so an endless `Sequence` fails with a message instead of hanging the run.

The element type has to match the parameter's: `List<Long>` is not accepted for a `Money` parameter.
Arrays fit as they do in Kotlin: `Array<Int>` is accepted for `Array<out Number>`, but not for
`Array<Number>`.
A function whose elements may be null needs a nullable parameter or `@WithNull`. One that returns no
values fails the test, unless the parameter has a value from another source or can be null. The
annotation processor checks the name, the arguments and the return type at compile time. The same
checks run when the test does, and each failure names the parameter and the function:

```text
@ValuesFrom("ranges") on [a]: [ranges] returns String values, but [a] is DateRange
```

The processor looks for the function in the same places the test run does, starting from the class
that declares the test. It can't tell which subclasses will run an inherited test, so it reports a
function that only a subclass has as missing. For a parameter whose type involves a type parameter, such
as `T` or `List<T>`, it reports only values that no subclass could take, such as strings for
`T : Number`. Whether a value fits the type a subclass binds `T` to is checked when the test runs.

A compiled version of these, checked by the annotation processor, is `examples.ValuesFrom` in the
`examples` module.

## Generated vs Random Values

- Range and explicit-value sources are deterministic by definition.
- `@RandomInstantSource` draws from a fixed seed, so the same bounds produce the same sequence.
- Invocation display names include resolved argument values, so failures show the generated value directly.

Change the seed to explore different values, deliberately rather than by accident:

```kotlin
@GeneratedParametersTest
fun expiry(@RandomInstantSource(min = "2024-01-01T00:00:00Z", max = "2025-01-01T00:00:00Z", size = 10, seed = 99L) at: Instant) {
}
```

### Offset bounds need a fixed clock

A fixed seed only makes a sequence reproducible if the range it draws from is also fixed. With
`useOffset = true` the bounds are resolved against the current instant, so by default they move with
the wall clock and a rerun tomorrow draws from a different window.

Fix the clock to make those reproducible:

```properties
# junit-platform.properties
com.wesleyhome.test.jupiter.clock.fixed.at=2024-01-01T00:00:00Z
com.wesleyhome.test.jupiter.clock.zone=UTC
```

or set one for a class or a run from an extension:

```kotlin
GeneratedParametersClock.set(extensionContext, Clock.fixed(instant, ZoneOffset.UTC))
```

Absolute bounds never depended on the clock and are unaffected by either.

## Performance and Memory

Generation model:

- Range sources count their values first. If the product of the counts is above the
  [invocation ceiling](#parameter-combinations), the test fails with the ceiling's message before any values are
  created, so a range too large to run can't exhaust memory.
- Below the ceiling, each parameter's values are created once, up front.
- Test invocations are iterated lazily across the Cartesian product.

Practical guidance:

- Keep ranges intentional.
- Prefer smaller random `size` values.
- Split high-cardinality tests into targeted suites.

## Parallel Execution

Generated tests run under JUnit's own
[parallel execution](https://docs.junit.org/current/writing-tests/parallel-execution.html). TestGamut needs no
settings for it:

```properties
# junit-platform.properties
junit.jupiter.execution.parallel.enabled=true
junit.jupiter.execution.parallel.mode.default=concurrent
```

The invocations of one generated test then run concurrently with each other, not only with other tests. They have the
same names and values as in a sequential run, but start and finish in any order.

To choose tests one by one, leave out `mode.default` and put `@Execution(ExecutionMode.CONCURRENT)` on a class or a
test. `parallel.enabled=true` is still needed. In a class with the `PER_CLASS` lifecycle or a `MethodOrderer`, tests
need that annotation even with `mode.default=concurrent`, or they run one at a time.

### What Has to Be Thread-Safe

- **Custom providers:** one instance serves every test in the JVM that uses its annotation, and several tests can call
  it at once. Keep it stateless, or make it thread-safe.
- **`@ValuesFrom` functions:** each runs before its test's first invocation, once for every parameter that names it.
  Tests that share a function can call it at once.
- **Filters:** one test calls its filters from a single thread. With `CARTESIAN`, that can be while earlier invocations
  of the same test are running; with `PAIRWISE`, it's before the first one. Tests that share a filter can call it at
  once.
- **Generated values:** each invocation gets its own combination, but the values in it are created once and shared by
  every invocation that uses them. Don't change a mutable one, such as an array from a `@ValuesFrom` function.
- **Test bodies:** JUnit's usual rules apply.

### Library Settings

These work as they do in a sequential run:

- The [invocation ceiling](#parameter-combinations) applies to each test separately, and is checked before any of its
  invocations run.
- [Report entries](#report-entries) are the same, one summary for each test and, if they're turned on, the values of
  each invocation. Only their order varies.
- The [fixed clock](#offset-bounds-need-a-fixed-clock) and its zone give every test the same time.

### Tests That Mostly Wait

By default, JUnit aims to run as many tests at once as there are processors. Tests that spend their time waiting for
HTTP, a database or a sleep can run more at once than that:

```properties
junit.jupiter.execution.parallel.config.strategy=fixed
junit.jupiter.execution.parallel.config.fixed.parallelism=64
```

Tests that keep a processor busy gain nothing from more threads than processors.

JUnit has no setting to run tests on virtual threads, as of 6.1.3, and TestGamut can't add one, because JUnit's
engine schedules the invocations. JUnit [decided against it for now](https://github.com/junit-team/junit-framework/issues/3442),
and may look at it again once it requires Java 21 or later.

## Why Not `@MethodSource`?

| Concern | `@MethodSource` | Generated Sources |
| --- | --- | --- |
| Boilerplate | Requires separate provider methods | Inlined annotation configuration |
| Type safety | Depends on method return wiring | Annotation-driven parameter typing |
| Range/date convenience | Manual list/stream construction | Built-in numeric and date/time sources |
| Compile-time validation | Limited by default | Supported via optional annotation processor |

When a type needs a function, `@ValuesFrom` supplies one parameter's values rather than whole rows
of arguments. TestGamut still combines them, so a function listing three ranges gives every pair
of ranges without writing the pairs out.

### `@CsvSource` vs Generated Parameters

`@CsvSource` for a combinatorial check requires manually listing every pair:

```java
@ParameterizedTest
@CsvSource({
    "1,10",
    "1,20",
    "1,30",
    "2,10",
    "2,20",
    "2,30",
    "3,10",
    "3,20",
    "3,30"
})
void multipliesAllPairs(int left, int right) {
    assertTrue((left * right) > 0);
}
```

Equivalent generated-parameter test (same 3 x 3 Cartesian product, no manual tuple list):

```java
@GeneratedParametersTest
void multipliesAllPairs(
    @IntRangeSource(min = 1, max = 3) int left,
    @IntRangeSource(min = 10, max = 30, increment = 10) int right
) {
    assertTrue((left * right) > 0);
}
```

## Annotation Processor

The optional annotation processor validates supported annotation configurations at compile time.

Example (compile-time error when `min > max`):

```java
@GeneratedParametersTest
void invalid(@IntRangeSource(min = 10, max = 1) int value) {
}
```

It also checks every `@ValuesFrom`: the function exists and can be called before the test instance
exists, takes no arguments, and returns an `Iterable`, `Sequence` or array of the parameter's type.

## Data Flow

```text
[Test Method] -> [Parameter Scan] -> [Per-Parameter Data Generation] -> [Invocation Iteration] -> [Test Execution]
```

## Custom Annotations and Providers

Define a parameter annotation, point it at a provider with `@SourceProvider`, and implement the
provider. `AbstractAnnotatedParameterDataProvider<T, A>` recovers both the parameter type `T` and
the annotation type `A` from the type arguments you supply, so it decides on its own which
parameters to claim:

```kotlin
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(CustomSourceDataProvider::class)
annotation class CustomSource(val min: Int, val max: Int, val increment: Int)

class CustomSourceDataProvider : AbstractAnnotatedParameterDataProvider<Int, CustomSource>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> {
        val annotation = findAnnotation(testParameter)!!
        return (annotation.min..annotation.max step annotation.increment).toList()
    }
}
```

Intermediate classes of your own between the provider and the library base are supported, so shared
behaviour across several providers can live in a base class you control.

A provider is an `object`, which may be a companion object, or a concrete class with a constructor
that takes no arguments or whose parameters all have defaults. The object or the constructor may be
private. One instance serves every test that uses its annotation, so if your tests run in parallel, see
[What Has to Be Thread-Safe](#what-has-to-be-thread-safe).

A provider built on the library's base classes matches a parameter by its class alone, without type
arguments: one for `List<String>` also claims a `List<Int>` parameter, whose test then fails when it
reads an element. Nor does it claim a subtype: a provider for `Number` doesn't take an `Int`
parameter.

For a provider that claims a parameter by type alone, without an annotation, extend
`AbstractParameterDataProvider<T>` instead and override only `createParameterOptionsData`.

To decide for yourself which parameters to claim, implement `ParameterDataProvider<T>` directly and
supply both members:

```kotlin
class CustomSourceDataProvider : ParameterDataProvider<Int> {
    override fun providesDataFor(testParameter: TestParameter): Boolean =
        testParameter.annotations.any { it is CustomSource }

    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> {
        val annotation = testParameter.annotations.filterIsInstance<CustomSource>().first()
        return (annotation.min..annotation.max step annotation.increment).toList()
    }
}
```

## Testing

Run all tests:

```bash
./gradlew test
```
