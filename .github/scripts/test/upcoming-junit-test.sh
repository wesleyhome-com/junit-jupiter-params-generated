#!/usr/bin/env bash
# Tests upcoming-junit.sh against a stub of curl that serves each case's listing, without the
# network. Prints the cases that fail. SCRIPT_UNDER_TEST runs the cases against another copy of the
# script.
#
# Usage: upcoming-junit-test.sh
set -uo pipefail

SCRIPT="${SCRIPT_UNDER_TEST:-$(cd "$(dirname "$0")/.." && pwd)/upcoming-junit.sh}"
URL="https://repo.maven.apache.org/maven2/org/junit/junit-bom/maven-metadata.xml"
WORK="$(mktemp -d)"
trap 'rm -rf "${WORK}"' EXIT
mkdir -p "${WORK}/bin" "${WORK}/repo/gradle"
cd "${WORK}/repo" || exit 1

cat > "${WORK}/bin/curl" <<'STUB'
#!/usr/bin/env bash
echo "${!#}" >> "${WORK}/fetched"
if [[ -f "${WORK}/unreachable" ]]; then
  echo "curl: (6) Could not resolve host" >&2
  exit 6
fi
cat "${WORK}/listing"
STUB
chmod +x "${WORK}/bin/curl"
export WORK PATH="${WORK}/bin:${PATH}"

cases=0
failures=0

# listing <version...>
listing() {
  echo '<?xml version="1.0" encoding="UTF-8"?>'
  printf '<metadata>\n  <groupId>org.junit</groupId>\n  <artifactId>junit-bom</artifactId>\n  <versioning>\n'
  printf '    <latest>%s</latest>\n    <release>%s</release>\n    <versions>\n' "${!#}" "${!#}"
  printf '      <version>%s</version>\n' "$@"
  printf '    </versions>\n    <lastUpdated>20261127112440</lastUpdated>\n  </versioning>\n</metadata>\n'
}

catalog() {
  printf '[versions]\njunit-jupiter = "%s"\njunit-platform-launcher = "9.9.9"\n\n[libraries]\n' "$1"
  printf 'junit-jupiter-api = { module = "org.junit.jupiter:junit-jupiter-api", version.ref = "junit-jupiter" }\n'
}

run() {
  : > "${WORK}/out"
  : > "${WORK}/summary"
  : > "${WORK}/fetched"
  status=0
  stdout="$(GITHUB_OUTPUT="${WORK}/out" GITHUB_STEP_SUMMARY="${WORK}/summary" bash "${SCRIPT}" "$@" 2> "${WORK}/stderr")" \
    || status=$?
  out="$(< "${WORK}/out")"
  summary="$(< "${WORK}/summary")"
}

# verdict <name> <problem, or empty when the case passed>
verdict() {
  cases=$((cases + 1))
  if [[ -n "$2" ]]; then
    failures=$((failures + 1))
    echo "FAIL $1:$2"
    echo "     exit ${status}, printed: ${stdout} $(< "${WORK}/stderr")"
  fi
}

# picks <name> <catalog version> <version picked, or empty> <released version...>
picks() {
  local name="$1" current="$2" expected="$3" sentence problem=""
  shift 3
  catalog "${current}" > gradle/libs.versions.toml
  listing "$@" > "${WORK}/listing"
  run pick
  if [[ -n "${expected}" ]]; then
    sentence="Testing JUnit ${expected}, the newest JUnit ${current%%.*} release. The version catalog has ${current}."
  else
    sentence="Nothing to test: JUnit ${current}, the version catalog's, is the newest JUnit ${current%%.*} release, and every build tests it."
  fi
  (( status == 0 )) || problem+=" exited ${status}."
  [[ "${out}" == "version=${expected}" ]] || problem+=" wrote output: ${out}."
  [[ "${stdout}" == "${sentence}" ]] || problem+=" didn't print: ${sentence}"
  [[ "${summary}" == "${sentence}" ]] || problem+=" summary is: ${summary}"
  [[ "$(< "${WORK}/fetched")" == "${URL}" ]] || problem+=" fetched $(< "${WORK}/fetched")."
  verdict "${name}" "${problem}"
}

# refuses <name> <message>, for the catalog and listing already in place
refuses() {
  local problem=""
  run pick
  (( status == 1 )) || problem+=" exited ${status}, not 1."
  [[ -z "${out}${summary}" ]] || problem+=" wrote an output or a summary."
  [[ "${stdout}" == "::error::$2 Nothing was tested." ]] || problem+=" didn't print the error: $2"
  verdict "$1" "${problem}"
}

# Something newer than the catalog
picks "a milestone of the next minor" 6.1.3 6.2.0-M1 5.14.4 6.0.3 6.1.2 6.1.3 6.2.0-M1
picks "a patch" 6.1.3 6.1.4 6.1.3 6.1.4
picks "the next minor's milestone over a later patch" 6.1.3 6.2.0-M1 6.1.3 6.2.0-M1 6.1.4
picks "a release candidate over a milestone" 6.1.3 6.2.0-RC1 6.1.3 6.2.0-M1 6.2.0-M2 6.2.0-RC1
picks "a final release over its release candidates" 6.1.3 6.2.0 6.1.3 6.2.0-M1 6.2.0-RC1 6.2.0
picks "a final release listed before its candidates" 6.1.3 6.2.0 6.2.0 6.2.0-RC1 6.1.3
picks "M10 over M9" 6.1.3 6.2.0-M10 6.1.3 6.2.0-M10 6.2.0-M9
picks "minor 10 over minor 9" 6.9.0 6.10.0 6.10.0 6.9.0 6.9.1
picks "a release candidate for a catalog on a milestone" 6.2.0-M1 6.2.0-RC1 6.1.3 6.2.0-M1 6.2.0-RC1
picks "the final release for a catalog on a release candidate" 6.2.0-RC1 6.2.0 6.1.3 6.2.0-RC1 6.2.0

# Nothing newer
picks "the catalog has the newest" 6.1.3 "" 6.0.3 6.1.2 6.1.3
picks "only candidates of the catalog's version" 6.2.0 "" 6.1.3 6.2.0-M1 6.2.0-RC1 6.2.0
picks "a backport after the catalog's version" 6.1.3 "" 6.1.3 5.14.5 6.0.4

# Other major versions
picks "the next major is left out" 6.1.3 "" 6.1.3 7.0.0-M1
picks "a major that starts with the same digit is left out" 6.1.3 "" 6.1.3 60.0.0 16.2.0
picks "a catalog on the next major" 7.0.0 7.1.0-M1 6.2.0 7.0.0 7.1.0-M1

# A listing that can't be used never counts as "nothing newer"
incomplete="${URL} doesn't list JUnit 6.1.3, the version catalog's, so it can't be the whole listing."
catalog 6.1.3 > gradle/libs.versions.toml
listing 6.0.3 6.2.0-M1 > "${WORK}/listing"
refuses "a listing without the catalog's version" "${incomplete}"
listing 6.1.30 6.1.3-RC1 > "${WORK}/listing"
refuses "a listing with only versions like the catalog's" "${incomplete}"
listing 5.14.4 7.0.0 > "${WORK}/listing"
refuses "a listing without the catalog's major" "${incomplete}"
echo '<html><body>Too many requests</body></html>' > "${WORK}/listing"
refuses "a page that isn't a listing" "${incomplete}"
: > "${WORK}/listing"
refuses "an empty answer" "${incomplete}"
listing 6.1.3 6.2.0-M1 > "${WORK}/listing"
touch "${WORK}/unreachable"
refuses "no connection" "Couldn't fetch JUnit's releases from ${URL}."
rm "${WORK}/unreachable"

printf '#!/usr/bin/env bash\nexit 2\n' > "${WORK}/bin/sort"
chmod +x "${WORK}/bin/sort"
refuses "sort fails" "Couldn't compare JUnit's releases."
rm "${WORK}/bin/sort"

# The version catalog
rm gradle/libs.versions.toml
refuses "no catalog" "gradle/libs.versions.toml was not found."
echo 'junit-jupiter-api = { module = "org.junit.jupiter:junit-jupiter-api" }' > gradle/libs.versions.toml
refuses "a catalog without the version" "gradle/libs.versions.toml should have one junit-jupiter version, and it has 0."
{ catalog 6.1.3; catalog 6.1.2; } > gradle/libs.versions.toml
refuses "a catalog with two" "gradle/libs.versions.toml should have one junit-jupiter version, and it has 2."
catalog 6.2.0-M1 > "${WORK}/other.toml"
run pick "${WORK}/other.toml"
problem=""
[[ "${status}" == 0 && "${out}" == "version=" ]] || problem=" didn't use the catalog it was given."
verdict "reads the catalog it's given" "${problem}"

# reports <name> <expected summary, from the failures on>, for the log in place
reports() {
  local problem=""
  run report 6.2.0-M1 "${WORK}/gradle.log"
  (( status == 0 )) || problem+=" exited ${status}."
  [[ "${stdout}" == "::error::The tests failed on JUnit 6.2.0-M1. The run's summary lists the failures and what to do." ]] \
    || problem+=" didn't print the error."
  [[ "${summary}" == "### The tests failed on JUnit 6.2.0-M1"$'\n'* ]] || problem+=" the summary has no heading."
  grep -qxF -- "./gradlew check -PjunitVersion=6.2.0-M1 --continue" <<< "${summary}" || problem+=" the summary lacks the command."
  [[ "${summary}" == *$'full reports.\n\n'"$2" ]] || problem+=" the summary ends: ${summary#*full reports.}"
  verdict "$1" "${problem}"
}

cat > "${WORK}/gradle.log" <<'LOG'
> Task :validation:compileKotlin
> Task :junit-jupiter-params-generated:test

FirstTest > testOne() FAILED
    java.lang.NoSuchMethodError at FirstTest.kt:12
        Caused by: java.lang.ClassNotFoundException at FirstTest.kt:3

FirstTest > testTwo() PASSED

SecondTest > named(int) > [1] v=1 FAILED
    org.opentest4j.AssertionFailedError at SecondTest.kt:40

52 tests completed, 2 failed

> Task :junit-jupiter-params-generated:test FAILED
> Task :examples:test

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':junit-jupiter-params-generated:test'.
> There were failing tests.

* Try:
> Run with --scan to get full insights.

BUILD FAILED in 3m 2s
LOG
reports "failed tests, their exceptions and the failed task" '```text
FirstTest > testOne() FAILED
    java.lang.NoSuchMethodError at FirstTest.kt:12
        Caused by: java.lang.ClassNotFoundException at FirstTest.kt:3
SecondTest > named(int) > [1] v=1 FAILED
    org.opentest4j.AssertionFailedError at SecondTest.kt:40
> Task :junit-jupiter-params-generated:test FAILED
Execution failed for task '"':junit-jupiter-params-generated:test'"'.
> There were failing tests.
```'

cat > "${WORK}/gradle.log" <<'LOG'
> Task :examples:checkExamples FAILED

FAILURE: Build completed with 2 failures.

1: Task failed with an exception.
-----------
* What went wrong:
Execution failed for task ':examples:checkExamples'.
> IntSourceExample: 3 tests passed, not 4

* Try:
> Run with --info option to get more log output.
==============================================================================

2: Task failed with an exception.
-----------
* What went wrong:
Could not resolve org.junit.jupiter:junit-jupiter-api:6.2.0-M1.

* Try:
> Run with --info option to get more log output.
LOG
reports "failures without a failed test" '```text
> Task :examples:checkExamples FAILED
Execution failed for task '"':examples:checkExamples'"'.
> IntSourceExample: 3 tests passed, not 4
Could not resolve org.junit.jupiter:junit-jupiter-api:6.2.0-M1.
```'

for (( i = 1; i <= 201; i++ )); do echo "ManyTest > test${i}() FAILED"; done > "${WORK}/gradle.log"
reports "more failures than a summary should hold" '```text
'"$(head -n 200 "${WORK}/gradle.log")"'
```

The log has 1 more of these lines.'

echo '> Task :junit-jupiter-params-generated:test' > "${WORK}/gradle.log"
reports "a run that was stopped" "The log names no failure, so Gradle may have been stopped, as it is when it times out."

# Calls
run unknown
problem=""
[[ "${status}" == 2 && -z "${out}${summary}" ]] || problem=" didn't refuse."
verdict "an unknown mode" "${problem}"

catalog 6.1.3 > gradle/libs.versions.toml
listing 6.1.3 6.2.0-M1 > "${WORK}/listing"
status=0
stdout="$(env -u GITHUB_OUTPUT -u GITHUB_STEP_SUMMARY bash "${SCRIPT}" pick 2>&1)" || status=$?
problem=""
[[ "${status}" == 0 && "${stdout}" == "Testing JUnit 6.2.0-M1, the newest JUnit 6 release. The version catalog has 6.1.3." ]] \
  || problem=" failed."
verdict "runs without GITHUB_OUTPUT and GITHUB_STEP_SUMMARY" "${problem}"

if (( failures > 0 )); then
  echo "upcoming-junit: ${failures} of ${cases} cases failed."
  exit 1
fi
echo "upcoming-junit: all ${cases} cases passed."
