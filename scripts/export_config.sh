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
DEVICE_CONFIG="/sdcard/Android/data/$PKG/files/config.json"

echo "--> Triggering EXPORT_CONFIG on device..."
adb shell am broadcast -n "$PKG/.AdbReceiver" -a "$PKG.EXPORT_CONFIG" > /dev/null 2>&1 || true

sleep 0.5

echo "--> Pulling live config to $DEST_FILE..."
mkdir -p "$(dirname "$DEST_FILE")"
adb pull "$DEVICE_CONFIG" "$DEST_FILE"

echo "✓ Config exported successfully to $DEST_FILE!"
