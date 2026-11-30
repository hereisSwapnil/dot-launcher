#!/usr/bin/env bash
# Launch Dot Launcher on the connected device

set -euo pipefail

if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH." >&2
    exit 1
fi

echo "Launching Dot Launcher..."
adb shell am start -n app.hereisswapnil.dot/.HomeActivity
