#!/usr/bin/env sh
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
PROPERTIES="$APP_HOME/gradle/wrapper/gradle-wrapper.properties"
DIST_URL=$(sed -n 's/^distributionUrl=//p' "$PROPERTIES" | sed 's/\\:/:/g')
EXPECTED_SHA=$(sed -n 's/^distributionSha256Sum=//p' "$PROPERTIES" | tr 'A-F' 'a-f')
[ -n "$DIST_URL" ] || { echo "distributionUrl is missing" >&2; exit 1; }
[ -n "$EXPECTED_SHA" ] || { echo "distributionSha256Sum is required" >&2; exit 1; }
DIST_NAME=$(basename "$DIST_URL" .zip)
DIST_DIR=${DIST_NAME%-bin}
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
INSTALL_DIR="$GRADLE_USER_HOME/pes-wrapper/$DIST_NAME"
GRADLE_BIN="$INSTALL_DIR/$DIST_DIR/bin/gradle"
CHECKSUM_FILE="$INSTALL_DIR/.distribution.sha256"
if [ ! -x "$GRADLE_BIN" ] || [ ! -f "$CHECKSUM_FILE" ] || [ "$(cat "$CHECKSUM_FILE" 2>/dev/null || true)" != "$EXPECTED_SHA" ]; then
  rm -rf "$INSTALL_DIR"
  mkdir -p "$INSTALL_DIR"
  ARCHIVE="$INSTALL_DIR/$DIST_NAME.zip"
  echo "Downloading pinned Gradle distribution: $DIST_NAME"
  if command -v curl >/dev/null 2>&1; then
    curl --fail --location --proto '=https' --proto-redir '=https' --tlsv1.2 --connect-timeout 20 --max-time 600 --retry 2 "$DIST_URL" -o "$ARCHIVE"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$ARCHIVE" "$DIST_URL"
  else
    echo "curl or wget is required to bootstrap Gradle." >&2
    exit 1
  fi
  if command -v sha256sum >/dev/null 2>&1; then
    ACTUAL_SHA=$(sha256sum "$ARCHIVE" | awk '{print $1}')
  elif command -v shasum >/dev/null 2>&1; then
    ACTUAL_SHA=$(shasum -a 256 "$ARCHIVE" | awk '{print $1}')
  else
    echo "sha256sum or shasum is required to verify Gradle." >&2
    rm -f "$ARCHIVE"
    exit 1
  fi
  if [ "$ACTUAL_SHA" != "$EXPECTED_SHA" ]; then
    echo "Gradle distribution checksum mismatch; refusing to execute it." >&2
    rm -f "$ARCHIVE"
    exit 1
  fi
  unzip -q -o "$ARCHIVE" -d "$INSTALL_DIR"
  rm -f "$ARCHIVE"
  printf '%s' "$EXPECTED_SHA" > "$CHECKSUM_FILE"
fi
exec "$GRADLE_BIN" -p "$APP_HOME" "$@"
