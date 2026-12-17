#!/usr/bin/env bash
set -euo pipefail

AUTO_YES=false
if [[ "${1:-}" == "-y" || "${1:-}" == "--yes" ]]; then
    AUTO_YES=true
fi

APP_SUPPORT_BOOKLIFE="$HOME/Library/Application Support/BookLife"
APP_SUPPORT_DESKTOP="$HOME/Library/Application Support/BookLife Desktop"
JAVA_PREFS_PLIST="$HOME/Library/Preferences/com.apple.java.util.prefs.plist"
APP_PREFS_PLIST="$HOME/Library/Preferences/com.mdiwebma.booklife.desktop.plist"
KEYCHAIN_SERVICE="com.mdiwebma.booklife.desktop.oauth"
KEYCHAIN_ACCOUNT="google_drive"

echo "BookLife macOS 앱의 모든 로컬 데이터와 설정을 삭제합니다:"
echo "  - $APP_SUPPORT_BOOKLIFE"
echo "  - $APP_SUPPORT_DESKTOP"
echo "  - $JAVA_PREFS_PLIST"
echo "  - $APP_PREFS_PLIST"
echo "  - Keychain: $KEYCHAIN_SERVICE ($KEYCHAIN_ACCOUNT)"
echo ""
echo "※ 앱이 실행 중이라면 먼저 종료한 뒤 실행하세요."

if [[ "$AUTO_YES" == false ]]; then
    read -r -p "계속하시겠습니까? [y/N] " reply
    case "$reply" in
        [yY]|[yY][eE][sS]) ;;
        *)
            echo "취소되었습니다."
            exit 0
            ;;
    esac
fi

rm -rf "$APP_SUPPORT_BOOKLIFE"
rm -rf "$APP_SUPPORT_DESKTOP"

# cfprefsd 메모리 캐시까지 함께 제거하기 위해 defaults delete 후 plist 삭제
defaults delete com.apple.java.util.prefs >/dev/null 2>&1 || true
defaults delete com.mdiwebma.booklife.desktop >/dev/null 2>&1 || true
rm -f "$JAVA_PREFS_PLIST" "$APP_PREFS_PLIST"

security delete-generic-password -s "$KEYCHAIN_SERVICE" -a "$KEYCHAIN_ACCOUNT" >/dev/null 2>&1 || true

echo "초기화 완료: BookLife macOS 앱이 처음 설치된 상태로 복원되었습니다."
