#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
KEYSTORE_PROPS="$ANDROID_DIR/keystore.properties"

if [[ ! -f "$KEYSTORE_PROPS" ]]; then
  cat > "$KEYSTORE_PROPS" <<'EOF'
RELEASE_STORE_FILE=/full/path/to/booklove-release.keystore
RELEASE_STORE_PASSWORD=
RELEASE_KEY_ALIAS=booklove
RELEASE_KEY_PASSWORD=
EOF
  echo "Created $KEYSTORE_PROPS. Fill in passwords, then re-run."
  exit 1
fi

set -a
source "$KEYSTORE_PROPS"
set +a

if [[ -z "${RELEASE_STORE_FILE:-}" || -z "${RELEASE_STORE_PASSWORD:-}" || -z "${RELEASE_KEY_ALIAS:-}" || -z "${RELEASE_KEY_PASSWORD:-}" ]]; then
  echo "Missing RELEASE_* values in $KEYSTORE_PROPS."
  exit 1
fi

cd "$ROOT_DIR"
WEB_START_URL="${WEB_START_URL:-https://www.book.love}" npx cap sync android
cd "$ANDROID_DIR"
./gradlew bundleRelease
