#!/usr/bin/env bash
# Set Dot Launcher as default home app on device

set -euo pipefail

if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH." >&2
    exit 1
fi

PKG="app.hereisswapnil.dot"
ACTIVITY="$PKG/.HomeActivity"
ACTION="${1:-set}"

case "$ACTION" in
  --ui|ui|settings|-s)
    echo "Opening Default Home App settings on device..."
    adb shell am start -a android.settings.HOME_SETTINGS
    ;;
  check|status)
    echo "Current Default Home Activity:"
    adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
    ;;
  set|*)
    echo "Setting $ACTIVITY as default launcher..."
    adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$PKG" 2>/dev/null || true
    adb shell cmd package set-home-activity "$ACTIVITY"
    echo "Verification:"
    adb shell cmd role get-role-holders --user 0 android.app.role.HOME | grep "$PKG" >/dev/null \
      && adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | grep "$PKG" \
      && echo "✓ Dot Launcher is now the default launcher!" \
      || echo "Please select Dot Launcher in Settings."
    ;;
esac
