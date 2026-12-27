#!/usr/bin/env bash
# Export live configuration from device to local JSON file

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH." >&2
    exit 1
fi

DEST_FILE="${1:-$REPO_ROOT/.local/config.json}"
PKG="app.hereisswapnil.dot"
DEVICE_CONFIG="/sdcard/Android/data/$PKG/files/export-$$-$RANDOM.json"
mkdir -p "$(dirname "$DEST_FILE")"
tmp=$(mktemp "$DEST_FILE.XXXXXX")
cleanup() {
    rm -f "$tmp"
    adb shell rm -f "$DEVICE_CONFIG" >/dev/null 2>&1 || true
}
trap cleanup EXIT
response=$(adb shell am broadcast -n "$PKG/.AdbReceiver" -a "$PKG.EXPORT_CONFIG" --es path "$DEVICE_CONFIG")
if [[ "$response" != *'result=1, data="EXPORTED"'* ]]; then
    echo "Export not confirmed. Existing backup preserved." >&2
    exit 1
fi
adb pull "$DEVICE_CONFIG" "$tmp"
python3 -c 'import json,sys
with open(sys.argv[1]) as f: data=json.load(f)
if not isinstance(data,dict) or not all(isinstance(data.get(k),list) for k in ["favorites","pages","dock"]): sys.exit("Incomplete export")' "$tmp"
mv "$tmp" "$DEST_FILE"
echo "Configuration exported to $DEST_FILE"
