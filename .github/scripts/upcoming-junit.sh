#!/usr/bin/env bash
# Picks the JUnit release upcoming-junit.yml runs the tests on, and reports what failed on it.
#
# pick: the newest release on Maven Central of the version catalog's JUnit major version, milestones
#   and release candidates included, or none when that's the catalog's own, which every build tests.
#   A listing that can't be fetched or read fails the run: it doesn't count as "nothing newer".
# report: the tests and tasks a Gradle log says failed, and how to run them again.
#
# Both write to $GITHUB_STEP_SUMMARY, and pick writes version, blank for none, to $GITHUB_OUTPUT,
# when those are set. Tested by test/upcoming-junit-test.sh.
#
# Usage: upcoming-junit.sh pick [version catalog]
#        upcoming-junit.sh report <JUnit version> <Gradle log>
set -euo pipefail

LISTING_URL="https://repo.maven.apache.org/maven2/org/junit/junit-bom/maven-metadata.xml"
SUMMARY="${GITHUB_STEP_SUMMARY:-/dev/null}"
MAX_REPORTED_LINES=200

fail() {
  echo "::error::$1 Nothing was tested."
  exit 1
}

pick() {
  local catalog="${1:-gradle/libs.versions.toml}" found current major listing releases newest result
  [[ -f "${catalog}" ]] || fail "${catalog} was not found."
  mapfile -t found < <(sed -n 's/^junit-jupiter *= *"\([^"]*\)".*/\1/p' "${catalog}")
  if (( ${#found[@]} != 1 )); then
    fail "${catalog} should have one junit-jupiter version, and it has ${#found[@]}."
  fi
  current="${found[0]}"
  major="${current%%.*}"

  listing="$(curl --fail --silent --show-error --location --retry 5 --retry-all-errors --max-time 60 "${LISTING_URL}")" \
    || fail "Couldn't fetch JUnit's releases from ${LISTING_URL}."
  releases="$(sed -nE "s/.*<version>(${major}\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?)<\/version>.*/\1/p" <<<"${listing}")"
  if ! grep -qxF -- "${current}" <<<"${releases}"; then
    fail "${LISTING_URL} doesn't list JUnit ${current}, the version catalog's, so it can't be the whole listing."
  fi
  # "~" sorts before everything in version order, which puts 6.2.0-RC1 below 6.2.0.
  newest="$(printf '%s\n' "${releases}" | sed 's/-/~/' | sort -V | tail -n 1 | sed 's/~/-/')" \
    || fail "Couldn't compare JUnit's releases."

  if [[ "${newest}" == "${current}" ]]; then
    newest=""
    result="Nothing to test: JUnit ${current}, the version catalog's, is the newest JUnit ${major} release, and every build tests it."
  else
    result="Testing JUnit ${newest}, the newest JUnit ${major} release. The version catalog has ${current}."
  fi
  echo "${result}"
  printf '%s\n\n' "${result}" >> "${SUMMARY}"
  [[ -z "${GITHUB_OUTPUT:-}" ]] || echo "version=${newest}" >> "${GITHUB_OUTPUT}"
}

report() {
  local version="${1:?JUnit version is required}" log="${2:?Gradle log is required}" failures total
  # Gradle prints a failed test's exception on the indented lines after it.
  failures="$(awk '
    /^\* What went wrong:/ { explaining = 1; next }
    /^\* Try:/ { explaining = 0 }
    / FAILED$/ { print; failed = 1; next }
    failed && /^ / { print; next }
    { failed = 0 }
    explaining && NF { print }
  ' "${log}")"

  echo "::error::The tests failed on JUnit ${version}. The run's summary lists the failures and what to do."
  {
    echo "### The tests failed on JUnit ${version}"
    echo
    echo "If \`main\`'s own build passes, the cause is probably a change in JUnit ${version}. Run the tests on it with:"
    echo
    echo '```bash'
    echo "./gradlew check -PjunitVersion=${version} --continue"
    echo '```'
    echo
    echo "Then open an issue for what has to change here, or in JUnit, before that version is final."
    echo "This run's \`test-reports\` artifact has the full reports."
    echo
    if [[ -z "${failures}" ]]; then
      echo "The log names no failure, so Gradle may have been stopped, as it is when it times out."
    else
      echo '```text'
      head -n "${MAX_REPORTED_LINES}" <<<"${failures}"
      echo '```'
      total="$(wc -l <<<"${failures}")"
      if (( total > MAX_REPORTED_LINES )); then
        echo
        echo "The log has $(( total - MAX_REPORTED_LINES )) more of these lines."
      fi
    fi
  } >> "${SUMMARY}"
}

MODE="${1:-}"
case "${MODE}" in
  pick | report)
    shift
    "${MODE}" "$@"
    ;;
  *)
    echo "Usage: upcoming-junit.sh pick [version catalog] | report <JUnit version> <Gradle log>" >&2
    exit 2
    ;;
esac
