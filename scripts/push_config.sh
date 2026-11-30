#!/usr/bin/env bash
# Push Dot Launcher config to device and reload live without restarting the app

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

# Check if adb is installed
if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH. Please install Android Platform Tools." >&2
    exit 1
fi

# Determine config file
CONFIG_FILE=""
if [ -n "${1:-}" ]; then
    CONFIG_FILE="$1"
elif [ -f "$REPO_ROOT/.local/config.json" ]; then
    CONFIG_FILE="$REPO_ROOT/.local/config.json"
elif [ -f "$REPO_ROOT/private/config.json" ]; then
    CONFIG_FILE="$REPO_ROOT/private/config.json"
elif [ -f "$REPO_ROOT/config.json" ]; then
    CONFIG_FILE="$REPO_ROOT/config.json"
fi

if [ -z "$CONFIG_FILE" ] || [ ! -f "$CONFIG_FILE" ]; then
    echo "Error: Config file not found!" >&2
    echo "Usage: ./scripts/push_config.sh [path/to/config.json]" >&2
    echo "Create .local/config.json using config.example.json as a template." >&2
    exit 1
fi

PKG="app.hereisswapnil.dot"
TARGET_DIR="/sdcard/Android/data/$PKG/files"

echo "--> Pushing $(basename "$CONFIG_FILE") to device ($TARGET_DIR/config.json)..."
adb shell mkdir -p "$TARGET_DIR" > /dev/null 2>&1 || true
adb push "$CONFIG_FILE" "$TARGET_DIR/config.json"

echo "--> Sending APPLY_CONFIG broadcast..."
adb shell am broadcast -n "$PKG/.AdbReceiver" -a "$PKG.APPLY_CONFIG" > /dev/null 2>&1 || true

echo "✓ Successfully pushed Dot Launcher configuration! Changes applied instantly."
