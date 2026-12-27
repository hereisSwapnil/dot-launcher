#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
source_file="${1:-$root/.local/config.json}"
pkg=app.hereisswapnil.dot
file="/sdcard/Android/data/$pkg/files/preview-$$-$RANDOM.json"
adb shell mkdir -p "$(dirname "$file")"
trap 'adb shell rm -f "$file" >/dev/null 2>&1 || true' EXIT
adb push "$source_file" "$file"
result=$(adb shell am broadcast -n "$pkg/.AdbReceiver" -a "$pkg.PREVIEW_CONFIG" --es path "$file")
if [[ "$result" != *'result=1, data="PREVIEW '* ]]; then
    echo "Preview failed. No settings applied." >&2
    exit 1
fi
echo "$result" | sed -n 's/.*data="PREVIEW \(.*\)".*/\1/p'
