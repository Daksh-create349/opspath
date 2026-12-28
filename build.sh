#!/usr/bin/env bash
set -euo pipefail

# Build OpsPath APK using Android SDK command-line tools (no Gradle daemon required).
# Required environment variables:
#   ANDROID_HOME          Path to Android SDK (defaults to /opt/android-sdk)
#   KEYSTORE_PATH         Path to your signing keystore (.jks)
#   KEYSTORE_ALIAS        Key alias inside the keystore
#   KEYSTORE_PASS         Keystore password
#   KEY_PASS              Key password (defaults to KEYSTORE_PASS)

ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-35.0.0}"
PLATFORM_VERSION="${PLATFORM_VERSION:-android-35}"

BT="$ANDROID_HOME/build-tools/$BUILD_TOOLS_VERSION"
AJAR="$ANDROID_HOME/platforms/$PLATFORM_VERSION/android.jar"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
BUILD_DIR="$ROOT_DIR/build"

if [ ! -f "$AJAR" ]; then
  echo "Error: android.jar not found at $AJAR" >&2
  exit 1
fi

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/compiled" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex"

"$BT/aapt2" compile --dir "$ANDROID_DIR/res" -o "$BUILD_DIR/compiled/res.zip"

"$BT/aapt2" link \
  -o "$BUILD_DIR/unaligned.apk" \
  -I "$AJAR" \
  --manifest "$ANDROID_DIR/AndroidManifest.xml" \
  --java "$BUILD_DIR/gen" \
  -A "$ANDROID_DIR/assets" \
  --auto-add-overlay \
  "$BUILD_DIR/compiled/res.zip"

javac --release 8 -Xlint:none -cp "$AJAR" -d "$BUILD_DIR/classes" \
  "$BUILD_DIR/gen/dev/opspath/app/R.java" \
  "$ANDROID_DIR/src/dev/opspath/app/MainActivity.java"

"$BT/d8" --lib "$AJAR" --min-api 24 --output "$BUILD_DIR/dex" \
  $(find "$BUILD_DIR/classes" -name '*.class')

(cd "$BUILD_DIR/dex" && zip -q -u "$BUILD_DIR/unaligned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk"

OUT_APK="$BUILD_DIR/OpsPath.apk"
if [ -n "${KEYSTORE_PATH:-}" ] && [ -n "${KEYSTORE_ALIAS:-}" ] && [ -n "${KEYSTORE_PASS:-}" ]; then
  "$BT/apksigner" sign \
    --ks "$KEYSTORE_PATH" \
    --ks-key-alias "$KEYSTORE_ALIAS" \
    --ks-pass "pass:$KEYSTORE_PASS" \
    --key-pass "pass:${KEY_PASS:-$KEYSTORE_PASS}" \
    --min-sdk-version 24 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$OUT_APK" "$BUILD_DIR/aligned.apk"
  echo "Signed APK written to: $OUT_APK"
else
  cp "$BUILD_DIR/aligned.apk" "$OUT_APK"
  echo "Unsigned aligned APK written to: $OUT_APK"
  echo "Set KEYSTORE_PATH, KEYSTORE_ALIAS, and KEYSTORE_PASS to produce a signed release APK."
fi
