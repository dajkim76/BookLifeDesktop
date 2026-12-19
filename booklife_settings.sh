#!/usr/bin/env bash
set -euo pipefail

# BookLife Desktop 설정·데이터 백업 / 복원 / 리셋 스크립트 (macOS)
# 사용법:
#   ./booklife_settings.sh backup  [debug|release|all] [--out DIR]
#   ./booklife_settings.sh restore <backup_dir> [debug|release]
#   ./booklife_settings.sh reset   [debug|release|all] [--yes]

BACKUP_ROOT_DEFAULT="$HOME/BookLifeBackups"

usage() {
    cat <<'EOF'
BookLife Desktop 설정·데이터 관리 스크립트

사용법:
  ./booklife_settings.sh backup  [debug|release|all] [--out DIR]
  ./booklife_settings.sh restore <backup_dir> [debug|release]
  ./booklife_settings.sh reset   [debug|release|all] [--yes]

대상(target):
  debug   : BookLife(DEBUG)  (Application Support/BookLife-Debug, Keychain/Prefs debug 노드)
  release : BookLife         (Application Support/BookLife, Keychain/Prefs release 노드)
  all     : debug + release 모두 (backup / reset 전용, 기본값: debug)

예시:
  ./booklife_settings.sh backup debug
  ./booklife_settings.sh backup all --out ~/Desktop/booklife_bak
  ./booklife_settings.sh restore ~/BookLifeBackups/debug_20261219_153000 debug
  ./booklife_settings.sh reset debug
  ./booklife_settings.sh reset debug --yes
EOF
}

resolve_target_vars() {
    local target="$1"
    case "$target" in
        debug)
            DATA_DIR="$HOME/Library/Application Support/BookLife-Debug"
            CACHE_DIR="$HOME/Library/Caches/BookLife-Debug"
            KEYCHAIN_SERVICE="com.mdiwebma.booklife.desktop.debug.oauth"
            PREFS_NODE="com.mdiwebma.booklife.desktop.debug"
            ;;
        release)
            DATA_DIR="$HOME/Library/Application Support/BookLife"
            CACHE_DIR="$HOME/Library/Caches/BookLife"
            KEYCHAIN_SERVICE="com.mdiwebma.booklife.desktop.oauth"
            PREFS_NODE="com.mdiwebma.booklife.desktop"
            ;;
        *)
            echo "알 수 없는 대상: $target (debug | release | all)" >&2
            exit 1
            ;;
    esac
}

export_prefs() {
    local node="$1"
    local out_file="$2"
    cat <<EOF | jshell -q - >/dev/null
import java.io.FileOutputStream;
import java.util.Properties;
import java.util.prefs.Preferences;
Preferences p = Preferences.userRoot().node("$node");
Properties props = new Properties();
for (String k : p.keys()) {
    String v = p.get(k, null);
    if (v != null) props.setProperty(k, v);
}
try (FileOutputStream fos = new FileOutputStream("$out_file")) {
    props.store(fos, "BookLife Preferences ($node)");
}
/exit
EOF
}

import_prefs() {
    local node="$1"
    local in_file="$2"
    cat <<EOF | jshell -q - >/dev/null
import java.io.FileInputStream;
import java.util.Properties;
import java.util.prefs.Preferences;
Preferences p = Preferences.userRoot().node("$node");
p.clear();
Properties props = new Properties();
try (FileInputStream fis = new FileInputStream("$in_file")) {
    props.load(fis);
}
for (String k : props.stringPropertyNames()) {
    p.put(k, props.getProperty(k));
}
p.flush();
/exit
EOF
}

clear_prefs() {
    local node="$1"
    cat <<EOF | jshell -q - >/dev/null
import java.util.prefs.Preferences;
Preferences root = Preferences.userRoot();
if (root.nodeExists("$node")) {
    Preferences p = root.node("$node");
    p.removeNode();
    root.flush();
}
/exit
EOF
}

do_backup_one() {
    local target="$1"
    local out_root="$2"
    resolve_target_vars "$target"

    local stamp
    stamp="$(date +%Y%m%d_%H%M%S)"
    local dest="$out_root/${target}_${stamp}"
    mkdir -p "$dest"

    echo "[$target] 백업 시작 → $dest"

    if [[ -d "$DATA_DIR" ]]; then
        cp -a "$DATA_DIR" "$dest/data"
        echo "  - DB/이미지 복사 완료 ($DATA_DIR)"
    else
        echo "  - 데이터 폴더 없음 (건너뜀)"
    fi

    if TOKEN="$(security find-generic-password -s "$KEYCHAIN_SERVICE" -a "google_drive" -w 2>/dev/null)"; then
        (
            umask 077
            printf '%s' "$TOKEN" > "$dest/oauth_keychain.json"
        )
        unset TOKEN
        echo "  - Keychain OAuth 토큰 백업 완료 (권한 600)"
    else
        echo "  - Keychain OAuth 토큰 없음 (건너뜀)"
    fi

    export_prefs "$PREFS_NODE" "$dest/prefs.properties"
    echo "  - 앱 설정(Preferences) 백업 완료"
    echo "[$target] 백업 완료: $dest"
}

do_restore_one() {
    local src="$1"
    local target="$2"
    resolve_target_vars "$target"

    if [[ ! -d "$src" ]]; then
        echo "백업 폴더가 존재하지 않습니다: $src" >&2
        exit 1
    fi

    echo "[$target] 복원 시작 ← $src"

    if [[ -d "$src/data" ]]; then
        rm -rf "$DATA_DIR"
        mkdir -p "$(dirname "$DATA_DIR")"
        cp -a "$src/data" "$DATA_DIR"
        echo "  - DB/이미지 복원 완료 ($DATA_DIR)"
    fi

    if [[ -f "$src/oauth_keychain.json" ]]; then
        local token
        token="$(cat "$src/oauth_keychain.json")"
        security add-generic-password -U -s "$KEYCHAIN_SERVICE" -a "google_drive" -w "$token" >/dev/null
        unset token
        echo "  - Keychain OAuth 토큰 복원 완료"
    fi

    if [[ -f "$src/prefs.properties" ]]; then
        import_prefs "$PREFS_NODE" "$src/prefs.properties"
        echo "  - 앱 설정(Preferences) 복원 완료"
    fi

    echo "[$target] 복원 완료"
}

do_reset_one() {
    local target="$1"
    resolve_target_vars "$target"

    echo "[$target] 리셋 진행 중..."

    if [[ -d "$DATA_DIR" ]]; then
        rm -rf "$DATA_DIR"
        echo "  - 데이터 폴더 삭제 완료 ($DATA_DIR)"
    fi

    if [[ -d "$CACHE_DIR" ]]; then
        rm -rf "$CACHE_DIR"
        echo "  - 캐시 폴더 삭제 완료 ($CACHE_DIR)"
    fi

    if security delete-generic-password -s "$KEYCHAIN_SERVICE" -a "google_drive" >/dev/null 2>&1; then
        echo "  - Keychain OAuth 토큰 삭제 완료"
    fi

    clear_prefs "$PREFS_NODE"
    echo "  - 앱 설정(Preferences) 삭제 완료"
    echo "[$target] 리셋 완료"
}

CMD="${1:-}"
shift || true

case "$CMD" in
    backup)
        TARGET="${1:-debug}"
        if [[ "$TARGET" == --* ]]; then
            TARGET="debug"
        else
            shift || true
        fi
        OUT_DIR="$BACKUP_ROOT_DEFAULT"
        while [[ $# -gt 0 ]]; do
            case "$1" in
                --out)
                    OUT_DIR="$2"
                    shift 2
                    ;;
                *)
                    echo "알 수 없는 옵션: $1" >&2
                    usage
                    exit 1
                    ;;
            esac
        done
        if [[ "$TARGET" == "all" ]]; then
            do_backup_one debug "$OUT_DIR"
            do_backup_one release "$OUT_DIR"
        else
            do_backup_one "$TARGET" "$OUT_DIR"
        fi
        ;;
    restore)
        if [[ $# -lt 1 ]]; then
            echo "복원할 백업 폴더 경로를 지정해 주세요." >&2
            usage
            exit 1
        fi
        SRC_DIR="$1"
        TARGET="${2:-debug}"
        do_restore_one "$SRC_DIR" "$TARGET"
        ;;
    reset)
        TARGET="${1:-debug}"
        if [[ "$TARGET" == --* ]]; then
            TARGET="debug"
        else
            shift || true
        fi
        AUTO_YES=false
        while [[ $# -gt 0 ]]; do
            case "$1" in
                --yes|-y)
                    AUTO_YES=true
                    shift
                    ;;
                *)
                    echo "알 수 없는 옵션: $1" >&2
                    usage
                    exit 1
                    ;;
            esac
        done
        if [[ "$AUTO_YES" != "true" ]]; then
            read -r -p "[$TARGET] 대상의 DB, 이미지, 캐시, Google OAuth, 앱 설정을 모두 삭제합니다. 계속할까요? (y/N): " confirm
            if [[ ! "$confirm" =~ ^[Yy]$ ]]; then
                echo "취소되었습니다."
                exit 0
            fi
        fi
        if [[ "$TARGET" == "all" ]]; then
            do_reset_one debug
            do_reset_one release
        else
            do_reset_one "$TARGET"
        fi
        ;;
    -h|--help|"")
        usage
        ;;
    *)
        echo "알 수 없는 명령: $CMD" >&2
        usage
        exit 1
        ;;
esac
