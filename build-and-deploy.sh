#!/bin/bash
set -e

echo "=== HolySteps Native Build & Deploy ==="

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_APK="/home/telecuregh/deploy/same-server/Healthfitnessfaith/HolySteps-1.0.0-release.apk"

# 1. Build release APK
echo ""
echo ">> Building release APK..."
cd "$SCRIPT_DIR"
./gradlew assembleRelease --no-daemon

# 2. Find the built APK
BUILT_APK="$SCRIPT_DIR/app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$BUILT_APK" ]; then
    echo "ERROR: APK not found at $BUILT_APK"
    exit 1
fi

echo ">> Built APK: $(du -h "$BUILT_APK" | cut -f1)"

# 3. Copy to deploy location
echo ""
echo ">> Deploying to $DEPLOY_APK ..."
cp "$BUILT_APK" "$DEPLOY_APK"
echo ">> Deployed: $(du -h "$DEPLOY_APK" | cut -f1)"

# 4. Restart amdan Docker
echo ""
echo ">> Restarting amdan Docker..."
cd /home/telecuregh/deploy/same-server/amdan
docker compose up -d
echo ">> Docker restarted"

echo ""
echo "=== Done! ==="
echo "Install at: https://amdanholdings.getonthejob.com/holysteps-install"
