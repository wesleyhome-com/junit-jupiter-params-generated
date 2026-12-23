#!/usr/bin/env bash
# Builds the Pages site from the stored site plus one new set of docs, and the website.
#
# The stored site (the gh-pages branch) keeps every release under v/<version>/ and the main branch
# under snapshot/. The rest is derived on every build: latest/ is a copy of the newest GA release (a
# plain X.Y.Z version), and the root is the website, whose dependencies have to be installed. It
# names only releases whose docs are part of the site.
#
# A snapshot publish records its version in snapshot/version.txt, which labels the snapshot in the
# selector on every later publish, including release publishes that do not know it.
#
# When a selector script is given, it replaces the copy in every stored version, so pages built from
# older tags get the current version selector too.
#
# Usage: build-pages-site.sh <snapshot|release> <docs dir> <stored site dir> <output dir> <version> <selector js> <website dir>
set -euo pipefail

MODE="${1:?mode (snapshot or release) is required}"
DOCS_DIR="${2:-docs}"
STORED_DIR="${3:-gh-pages}"
OUT_DIR="${4:-site}"
VERSION="${5:-}"
SELECTOR_JS="${6:-}"
WEBSITE_DIR="${7:?website dir is required}"

if [[ ! -d "${DOCS_DIR}" ]]; then
  echo "Documentation directory '${DOCS_DIR}' was not found."
  exit 1
fi

rm -rf "${OUT_DIR}"
mkdir -p "${OUT_DIR}"

for kept in v snapshot CNAME; do
  if [[ -e "${STORED_DIR}/${kept}" ]]; then
    cp -R "${STORED_DIR}/${kept}" "${OUT_DIR}/${kept}"
  fi
done

case "${MODE}" in
  snapshot)
    rm -rf "${OUT_DIR}/snapshot"
    cp -R "${DOCS_DIR}/." "${OUT_DIR}/snapshot/"
    if [[ -n "${VERSION}" ]]; then
      echo "${VERSION}" > "${OUT_DIR}/snapshot/version.txt"
    fi
    ;;
  release)
    if [[ -z "${VERSION}" ]]; then
      echo "Release mode requires a version argument."
      exit 1
    fi
    rm -rf "${OUT_DIR}/v/${VERSION}"
    mkdir -p "${OUT_DIR}/v"
    cp -R "${DOCS_DIR}/." "${OUT_DIR}/v/${VERSION}/"
    ;;
  *)
    echo "Unknown mode '${MODE}'. Expected 'snapshot' or 'release'."
    exit 1
    ;;
esac

if [[ -n "${SELECTOR_JS}" ]]; then
  for stored in "${OUT_DIR}"/v/*/ "${OUT_DIR}/snapshot/"; do
    if [[ -f "${stored}images/version-selector.js" ]]; then
      cp "${SELECTOR_JS}" "${stored}images/version-selector.js"
    fi
  done
fi

# "~" sorts before everything in version order, which puts 4.1.0-RC1 below 4.1.0.
mapfile -t RELEASES < <(find "${OUT_DIR}/v" -mindepth 1 -maxdepth 1 -type d -printf '%f\n' 2>/dev/null \
  | sed 's/-/~/' | sort -Vr | sed 's/~/-/' || true)

LATEST_GA=""
for v in "${RELEASES[@]}"; do
  if [[ "${v}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    LATEST_GA="${v}"
    break
  fi
done

if [[ -z "${LATEST_GA}" ]]; then
  echo "Nothing to publish: the site has no X.Y.Z release."
  exit 1
fi
DEFAULT_PATH="v/${LATEST_GA}/"

cp -R "${OUT_DIR}/${DEFAULT_PATH}." "${OUT_DIR}/latest/"
# Dokka builds of other projects may link to these docs by the root, where the API docs used to be.
if [[ -f "${OUT_DIR}/latest/package-list" ]]; then
  cp "${OUT_DIR}/latest/package-list" "${OUT_DIR}/package-list"
fi

(cd "${WEBSITE_DIR}" && PUBLISHED_VERSIONS="${RELEASES[*]}" npm run build)
cp -R "${WEBSITE_DIR}/.vitepress/dist/." "${OUT_DIR}/"

touch "${OUT_DIR}/.nojekyll"

{
  echo "{"
  echo "  \"latest\": \"${DEFAULT_PATH}\","
  echo "  \"versions\": ["
  separator=" "
  for v in "${RELEASES[@]}"; do
    label="${v}"
    if [[ "${v}" == "${LATEST_GA}" ]]; then
      label="${v} (latest)"
    fi
    echo "   ${separator}{\"label\": \"${label}\", \"path\": \"v/${v}/\"}"
    separator=","
  done
  if [[ -d "${OUT_DIR}/snapshot" ]]; then
    snapshot_label="snapshot"
    if [[ -s "${OUT_DIR}/snapshot/version.txt" ]]; then
      snapshot_label="$(< "${OUT_DIR}/snapshot/version.txt")"
    fi
    echo "   ${separator}{\"label\": \"${snapshot_label}\", \"path\": \"snapshot/\"}"
  fi
  echo "  ]"
  echo "}"
} > "${OUT_DIR}/versions.json"

echo "Published ${MODE}${VERSION:+ ${VERSION}}; default docs: ${DEFAULT_PATH}"
