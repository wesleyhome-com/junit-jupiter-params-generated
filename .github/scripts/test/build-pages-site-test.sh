#!/usr/bin/env bash
# Tests build-pages-site.sh against a stub of npm that writes a one-page website, without Node.
# Prints the checks that fail.
#
# Usage: build-pages-site-test.sh
set -uo pipefail

SCRIPT="${SCRIPT_UNDER_TEST:-$(cd "$(dirname "$0")/.." && pwd)/build-pages-site.sh}"
WORK="$(mktemp -d)"
trap 'rm -rf "${WORK}"' EXIT
cd "${WORK}" || exit 1
mkdir -p bin website stored/{snapshot,latest} stored/v/{4.1.0,4.1.0-RC1,4.0.0} docs/images

cat > bin/npm <<'STUB'
#!/usr/bin/env bash
[[ -f fails ]] && exit 1
mkdir -p .vitepress/dist
echo "website for ${PUBLISHED_VERSIONS}" > .vitepress/dist/index.html
STUB
chmod +x bin/npm
export PATH="${WORK}/bin:${PATH}"

for docs in snapshot v/4.1.0 v/4.1.0-RC1 v/4.0.0; do
  echo "docs ${docs}" > "stored/${docs}/index.html"
  echo "packages ${docs}" > "stored/${docs}/package-list"
done
mkdir -p stored/v/4.0.0/images
echo "old selector" > stored/v/4.0.0/images/version-selector.js
echo "new selector" > selector.js
echo "docs.example.com" > stored/CNAME
echo "4.1.1-SNAPSHOT" > stored/snapshot/version.txt
echo "old API page" > stored/navigation.html
echo "old API docs" > stored/latest/index.html
echo "docs new" > docs/index.html
echo "packages new" > docs/package-list
echo "old packages" > stored/package-list

checks=0
failures=0

# contains <file> <text>
contains() {
  checks=$((checks + 1))
  if ! grep -qF -- "$2" "site/$1" 2>/dev/null; then
    failures=$((failures + 1))
    echo "FAILED (${current}): site/$1 should contain '$2', but is: $(cat "site/$1" 2>&1)"
  fi
}

# absent <file>
absent() {
  checks=$((checks + 1))
  if [[ -e "site/$1" ]]; then
    failures=$((failures + 1))
    echo "FAILED (${current}): site/$1 shouldn't exist"
  fi
}

# refused <argument...>
refused() {
  checks=$((checks + 1))
  if bash "${SCRIPT}" "$@" > output 2>&1; then
    failures=$((failures + 1))
    echo "FAILED (${current}): the script should have failed"
  fi
}

current="snapshot"
bash "${SCRIPT}" snapshot docs stored site 4.1.2-SNAPSHOT selector.js website > output || cat output
contains index.html "website for 4.1.0 4.1.0-RC1 4.0.0"
contains latest/index.html "docs v/4.1.0"
contains snapshot/index.html "docs new"
contains package-list "packages v/4.1.0"
contains v/4.0.0/images/version-selector.js "new selector"
contains versions.json '"latest": "v/4.1.0/"'
contains versions.json '"label": "4.1.2-SNAPSHOT"'
contains CNAME "docs.example.com"
absent navigation.html
absent v/4.1.2-SNAPSHOT
[[ -f site/.nojekyll ]] || { failures=$((failures + 1)); echo "FAILED: no .nojekyll"; }

current="new release"
bash "${SCRIPT}" release docs stored site 4.1.1 selector.js website > output || cat output
contains index.html "website for 4.1.1 4.1.0 4.1.0-RC1 4.0.0"
contains latest/index.html "docs new"
contains v/4.1.1/index.html "docs new"
contains package-list "packages new"
contains versions.json '"latest": "v/4.1.1/"'
contains versions.json '"label": "4.1.1-SNAPSHOT"'

current="older release published again"
bash "${SCRIPT}" release docs stored site 4.0.0 selector.js website > output || cat output
contains v/4.0.0/index.html "docs new"
contains latest/index.html "docs v/4.1.0"
contains versions.json '"latest": "v/4.1.0/"'

current="pre-release"
bash "${SCRIPT}" release docs stored site 4.2.0-RC1 selector.js website > output || cat output
contains index.html "website for 4.2.0-RC1 4.1.0"
contains latest/index.html "docs v/4.1.0"

current="website that doesn't build"
touch website/fails
refused snapshot docs stored site 4.1.2-SNAPSHOT selector.js website
rm website/fails

current="no website"
refused snapshot docs stored site 4.1.2-SNAPSHOT selector.js

current="no X.Y.Z release"
rm -rf stored/v/4.1.0 stored/v/4.0.0
refused snapshot docs stored site 4.1.2-SNAPSHOT selector.js website

echo "$((checks - failures)) of ${checks} checks passed"
(( failures == 0 ))
