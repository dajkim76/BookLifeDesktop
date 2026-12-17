#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

SIGN_IDENTITY="${MAC_CODESIGN_IDENTITY:-LocalDevCert}"

if ! security find-identity -v -p codesigning | grep -Fq "\"$SIGN_IDENTITY\""; then
    echo "Error: Code signing identity \"$SIGN_IDENTITY\" not found in keychain." >&2
    security find-identity -v -p codesigning >&2 || true
    exit 1
fi

./gradlew :desktopApp:createReleaseDistributable

APP_PATH="desktopApp/build/compose/binaries/main-release/app/BookLife Desktop.app"
if [[ ! -d "$APP_PATH" ]]; then
    echo "Error: App bundle not found at $APP_PATH" >&2
    exit 1
fi

APP_VERSION=$(/usr/libexec/PlistBuddy -c "Print :CFBundleShortVersionString" "$APP_PATH/Contents/Info.plist" 2>/dev/null || echo "1.0.0")
DMG_DIR="desktopApp/build/compose/binaries/main-release/dmg"
DMG_PATH="$DMG_DIR/BookLife Desktop-${APP_VERSION}.dmg"
STAGING_DIR="desktopApp/build/compose/binaries/main-release/dmg-staging"

echo ""
echo "Signing app bundle with \"$SIGN_IDENTITY\"..."
codesign --force --deep --sign "$SIGN_IDENTITY" "$APP_PATH"
codesign --verify --deep --strict --verbose=2 "$APP_PATH"

echo ""
echo "Creating DMG at $DMG_PATH..."
rm -rf "$STAGING_DIR" "$DMG_PATH"
mkdir -p "$DMG_DIR" "$STAGING_DIR"
ditto "$APP_PATH" "$STAGING_DIR/BookLife Desktop.app"
ln -s /Applications "$STAGING_DIR/Applications"
hdiutil create -volname "BookLife Desktop" -srcfolder "$STAGING_DIR" -ov -format UDZO "$DMG_PATH"
rm -rf "$STAGING_DIR"
codesign --force --sign "$SIGN_IDENTITY" "$DMG_PATH"

echo ""
echo "Signed Mac release output:"
echo "  App: $APP_PATH"
echo "  DMG: $DMG_PATH"
