#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

./gradlew :desktopApp:packageReleaseDmg

echo ""
echo "Mac release DMG output:"
find desktopApp/build/compose/binaries -maxdepth 4 -name "*.dmg" -o -name "*.app" 2>/dev/null || true
