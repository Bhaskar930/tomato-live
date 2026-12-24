#!/usr/bin/env sh
set -eu

MAVEN_PROJECTBASEDIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WRAPPER_PROPERTIES="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.properties"

if [ ! -f "$WRAPPER_PROPERTIES" ]; then
  echo "Missing $WRAPPER_PROPERTIES" >&2
  exit 1
fi

distributionUrl=$(sed -n 's/^distributionUrl=//p' "$WRAPPER_PROPERTIES" | head -n 1)
if [ -z "$distributionUrl" ]; then
  echo "Missing distributionUrl in $WRAPPER_PROPERTIES" >&2
  exit 1
fi

MVN_CACHE_DIR="${MAVEN_USER_HOME:-$HOME/.m2}/wrapper/dists"
ZIP_NAME=$(basename "$distributionUrl")
DIST_NAME="${ZIP_NAME%-bin.zip}"
DEST_DIR="$MVN_CACHE_DIR/$DIST_NAME"
MVN_BIN="$DEST_DIR/$DIST_NAME/bin/mvn"

if [ ! -x "$MVN_BIN" ]; then
  mkdir -p "$DEST_DIR"
  TMP_ZIP="$DEST_DIR/$ZIP_NAME"
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$distributionUrl" -o "$TMP_ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -qO "$TMP_ZIP" "$distributionUrl"
  else
    echo "Need curl or wget to download Maven wrapper distribution" >&2
    exit 1
  fi
  unzip -oq "$TMP_ZIP" -d "$DEST_DIR"
  rm -f "$TMP_ZIP"
  chmod +x "$MVN_BIN"
fi

exec "$MVN_BIN" -f "$MAVEN_PROJECTBASEDIR/pom.xml" "$@"
