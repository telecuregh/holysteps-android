#!/bin/bash
set -euo pipefail

# HolySteps Native — release build and publish
# Usage:   bash build-native.sh [version] [release notes]
# Example: bash build-native.sh 1.4.0 "Live rooms in your groups. Rings and watches through Health Connect."
#
# Builds two things from the same code:
#   • the direct-install APK (release build: includes the in-app updater and the site filter), published at
#     holysteps.org, where phones on the website build pick it up through the in-app updater;
#   • the Google Play bundle (play build: no self-update and no VPN site filter, as Play requires), to upload by hand.
# The version must match versionName in app/build.gradle.kts; leave it out to use that value.

SCRIPT_DIR="/home/telecuregh/deploy/same-server/holySteps/HolySteps-native"
DEPLOY_DIR="/home/telecuregh/deploy/same-server/holySteps"
GRADLE_FILE="$SCRIPT_DIR/app/build.gradle.kts"

export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"
export ANDROID_HOME="${ANDROID_HOME:-/home/telecuregh/android-sdk}"
BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
export PATH="$ANDROID_HOME/platform-tools:${BUILD_TOOLS:+$BUILD_TOOLS:}$PATH"

GRADLE_VERSION="$(grep -oP 'versionName\s*=\s*"\K[^"]+' "$GRADLE_FILE" | head -1)"
VERSION_CODE="$(grep -oP 'versionCode\s*=\s*\K[0-9]+' "$GRADLE_FILE" | head -1)"
VERSION="${1:-$GRADLE_VERSION}"
NOTES="${2:-HolySteps $VERSION}"

if [ -z "$GRADLE_VERSION" ] || [ -z "$VERSION_CODE" ]; then
  echo "❌ Could not read versionName/versionCode from $GRADLE_FILE"; exit 1
fi
if [ "$VERSION" != "$GRADLE_VERSION" ]; then
  echo "❌ You asked for $VERSION but the app is versionName $GRADLE_VERSION (versionCode $VERSION_CODE) in app/build.gradle.kts."
  echo "   Change it there first, or run without a version to release $GRADLE_VERSION."
  exit 1
fi
if ! [[ "$VERSION" =~ ^[0-9A-Za-z.\-]{1,32}$ ]]; then
  echo "❌ Version \"$VERSION\" has characters the updater won't accept (letters, numbers, dots, dashes only)."; exit 1
fi
if [ "${#NOTES}" -gt 600 ]; then
  echo "❌ Release notes are ${#NOTES} characters; the app shows at most 600. Shorten them."; exit 1
fi

echo "========================================"
echo "  HolySteps Native v$VERSION (code $VERSION_CODE)"
echo "========================================"

# ── 1. Check the AI key is set (the check never prints it) ───────────────────
GEMINI_KEY_VAL=$(grep "^GEMINI_API_KEY=" "$SCRIPT_DIR/local.properties" 2>/dev/null | cut -d= -f2- || true)
if [ -z "$GEMINI_KEY_VAL" ]; then
  echo ""
  echo "⚠️  WARNING: GEMINI_API_KEY is not set in local.properties"
  echo "   The app will build but AI Chat and Journal will use Groq fallback only."
  echo "   Press Enter to continue anyway, or Ctrl+C to abort and add the key first."
  read -r
fi
unset GEMINI_KEY_VAL

cd "$SCRIPT_DIR"

# Release signing: the key's password lives in local.properties (never in the build file). If it isn't there yet,
# set it up now with a fresh password (rotate-signing-password.sh), so this build can sign.
if ! grep -q '^HOLYSTEPS_STORE_PASSWORD=' "$SCRIPT_DIR/local.properties" 2>/dev/null; then
  ROTATE="$SCRIPT_DIR/../rotate-signing-password.sh"
  if [ -f "$ROTATE" ]; then
    echo "Setting up the release signing password (one time)…"
    bash "$ROTATE" || { echo "❌ Signing setup stopped (see the message above). Nothing was built."; exit 1; }
  else
    echo "❌ HOLYSTEPS_STORE_PASSWORD is missing from local.properties, and rotate-signing-password.sh isn't there."; exit 1
  fi
fi

# ── 2. Direct-install APK (website and in-app updater) ───────────────────────
echo ""
echo ">> Building release APK..."
./gradlew assembleRelease --no-daemon -q
BUILT_APK="$SCRIPT_DIR/app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$BUILT_APK" ]; then
  echo "❌ APK build failed — not found at $BUILT_APK"
  find "$SCRIPT_DIR/app/build/outputs" -name "*.apk" 2>/dev/null || true
  exit 1
fi
echo ">> APK built: $(du -sh "$BUILT_APK" | cut -f1)"

# ── 3. Signature check: phones only accept an update signed with the same key ─
if command -v apksigner >/dev/null 2>&1; then
  if ! apksigner verify "$BUILT_APK" >/dev/null 2>&1; then
    echo "❌ The APK's signature doesn't verify. Not publishing."; exit 1
  fi
  CERT_HASH=$(apksigner verify --print-certs "$BUILT_APK" 2>/dev/null | grep "SHA-256" | head -1 | awk '{print $NF}' || true)
  echo ">> Signature OK (cert SHA-256: ${CERT_HASH:-unknown})"
else
  echo ">> (apksigner not found — skipping the signature check)"
fi

# ── 4. Google Play bundle (play build) ───────────────────────────────────────
echo ""
echo ">> Building Google Play bundle..."
BUILT_AAB="$SCRIPT_DIR/app/build/outputs/bundle/play/app-play.aab"
rm -f "$BUILT_AAB"
if ./gradlew bundlePlay --no-daemon -q && [ -f "$BUILT_AAB" ]; then
  echo ">> AAB built: $(du -sh "$BUILT_AAB" | cut -f1)"
else
  echo "⚠️  Play bundle build failed — publishing the APK anyway; rerun later for Play."
  BUILT_AAB=""
fi

# ── 5. Publish. Copy under a temporary name, then rename, so nobody downloads a half-copied file ──
place() { cp "$1" "$DEPLOY_DIR/.$2.part" && mv -f "$DEPLOY_DIR/.$2.part" "$DEPLOY_DIR/$2"; }
APK_NAME="HolySteps-${VERSION}-release.apk"
AAB_NAME="HolySteps-${VERSION}-play.aab"
echo ""
echo ">> Publishing to $DEPLOY_DIR ..."
place "$BUILT_APK" "$APK_NAME"
place "$BUILT_APK" "HolySteps-latest-release.apk"
echo ">> APK published: $(du -sh "$DEPLOY_DIR/$APK_NAME" | cut -f1)"
if [ -n "$BUILT_AAB" ]; then
  place "$BUILT_AAB" "$AAB_NAME"
  echo ">> AAB saved: $DEPLOY_DIR/$AAB_NAME"
fi

# ── 6. Version manifest, written last: the moment it changes, phones see the new version ──
# The server adds the APK's SHA-256 and size itself when it serves /holysteps/update.json.
NOTES_JSON=$(printf '%s' "$NOTES" | sed 's/\\/\\\\/g; s/"/\\"/g' | tr '\n\r\t' '   ')
cat > "$DEPLOY_DIR/.holysteps-update.json.part" <<EOF
{
  "versionName": "$VERSION",
  "versionCode": $VERSION_CODE,
  "apkUrl": "https://holysteps.org/holysteps/apk/${APK_NAME}",
  "releaseNotes": "$NOTES_JSON",
  "releasedAt": "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
}
EOF
mv -f "$DEPLOY_DIR/.holysteps-update.json.part" "$DEPLOY_DIR/holysteps-update.json"
echo ">> holysteps-update.json updated"

# Nothing to restart: the HolySteps-admin container reads the APK and holysteps-update.json straight from this
# folder (read-only volume), so the new build is live now.

echo ""
echo "========================================"
echo "  ✅ HolySteps v$VERSION is LIVE!"
echo "========================================"
echo "  Install page : https://holysteps.org/holysteps-install"
echo "  Direct APK   : https://holysteps.org/holysteps/apk/${APK_NAME}"
echo "  Update check : https://holysteps.org/holysteps/update.json"
if [ -n "$BUILT_AAB" ]; then
  echo ""
  echo "  ── Google Play ────────────────────────"
  echo "  Bundle       : $DEPLOY_DIR/$AAB_NAME"
  echo "  Upload at    : https://play.google.com/console → Production → Create new release"
fi
echo "========================================"
