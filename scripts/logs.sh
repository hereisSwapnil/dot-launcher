#!/usr/bin/env bash
# Stream live logcat filtered to Dot Launcher

set -euo pipefail

if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH." >&2
    exit 1
fi

echo "Streaming Dot Launcher logs (Ctrl+C to stop)..."
adb logcat -v time -s DotLayout:V DotHeadset:V DotUsage:V AndroidRuntime:E
