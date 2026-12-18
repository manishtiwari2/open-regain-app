#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# package-source.sh — create the source ZIP for OpenStudy Focus (macOS/Linux).
#
# Usage:
#   ./scripts/package-source.sh            # version 1.0.0 (default)
#   ./scripts/package-source.sh 1.2.0      # custom version
#
# Output:
#   dist/open-study-focus-source-<version>.zip
#
# The archive contains the full source, docs, Gradle wrapper and these
# scripts, and EXCLUDES: .git, .gradle, build outputs, local.properties,
# IDE files, keys, caches and the dist folder itself.
# ---------------------------------------------------------------------------
set -euo pipefail

VERSION="${1:-1.0.0}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NAME="open-study-focus-source-${VERSION}"
OUT_DIR="${ROOT}/dist"
ZIP_PATH="${OUT_DIR}/${NAME}.zip"

mkdir -p "${OUT_DIR}"
rm -f "${ZIP_PATH}"

STAGE="$(mktemp -d)"
trap 'rm -rf "${STAGE}"' EXIT
DEST="${STAGE}/${NAME}"
mkdir -p "${DEST}"

# Copy the project, excluding generated/private files.
if command -v rsync >/dev/null 2>&1; then
  rsync -a \
    --exclude '.git/' \
    --exclude '.gradle/' \
    --exclude '.kotlin/' \
    --exclude 'build/' \
    --exclude 'dist/' \
    --exclude '.idea/' \
    --exclude '.cxx/' \
    --exclude 'local.properties' \
    --exclude '*.iml' \
    --exclude '*.apk' \
    --exclude '*.aab' \
    --exclude '*.keystore' \
    --exclude '*.jks' \
    --exclude '*.p12' \
    --exclude '.DS_Store' \
    --exclude 'Thumbs.db' \
    "${ROOT}/" "${DEST}/"
else
  # Fallback without rsync (tar-based copy with the same exclusions).
  (cd "${ROOT}" && tar \
    --exclude='.git' \
    --exclude='.gradle' \
    --exclude='.kotlin' \
    --exclude='build' \
    --exclude='dist' \
    --exclude='.idea' \
    --exclude='.cxx' \
    --exclude='local.properties' \
    --exclude='*.iml' \
    --exclude='*.apk' \
    --exclude='*.aab' \
    --exclude='*.keystore' \
    --exclude='*.jks' \
    --exclude='*.p12' \
    --exclude='.DS_Store' \
    --exclude='Thumbs.db' \
    -cf - .) | (cd "${DEST}" && tar -xf -)
fi

# Build the zip from inside the staging folder so paths are name-prefixed.
(cd "${STAGE}" && zip -qr "${ZIP_PATH}" "${NAME}")

echo "Created: ${ZIP_PATH}"
echo "Verifying archive contents..."

# Capture the listing once (avoids SIGPIPE from `unzip | head` under pipefail).
LISTING="$(unzip -l "${ZIP_PATH}")"
echo "${LISTING}" | sed -n '1,16p'
echo "..."
echo "${LISTING}" | tail -n 4

# Sanity checks: required files present, forbidden files absent.
# Patterns are prefixed with the archive root folder so the check only looks
# at entry names (never the archive's own path shown in the unzip header).
for required in "README.md" "LICENSE" "gradlew" "gradle/wrapper/gradle-wrapper.jar" "scripts/package-source.ps1"; do
  if ! printf '%s\n' "${LISTING}" | grep -F -q "${NAME}/${required}"; then
    echo "ERROR: missing required file in ZIP: ${required}" >&2
    exit 1
  fi
done
for forbidden in "local.properties" ".git/" "build/" ".gradle/" "dist/" ".keystore" ".jks" ".idea/"; do
  if printf '%s\n' "${LISTING}" | grep -F -q "${NAME}/${forbidden}"; then
    echo "ERROR: forbidden path in ZIP: ${forbidden}" >&2
    exit 1
  fi
done
echo "OK: ZIP verified (${ZIP_PATH})."
