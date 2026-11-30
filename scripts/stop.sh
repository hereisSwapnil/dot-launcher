#!/usr/bin/env bash
# Force-stop Dot Launcher on the connected device

set -euo pipefail

if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH." >&2
    exit 1
fi

echo "Stopping Dot Launcher..."
adb shell am force-stop app.hereisswapnil.dot
echo "✓ Dot Launcher stopped."
