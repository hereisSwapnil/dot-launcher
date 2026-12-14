#!/usr/bin/env bash
# Grant runtime permissions and enable accessibility service

set -euo pipefail

if ! command -v adb >/dev/null 2>&1; then
    echo "Error: 'adb' command not found in PATH." >&2
    exit 1
fi

PKG="app.hereisswapnil.dot"

echo "Granting runtime permissions for $PKG..."
adb shell pm grant "$PKG" android.permission.BLUETOOTH_CONNECT 2>/dev/null || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell pm grant "$PKG" android.permission.READ_MEDIA_IMAGES 2>/dev/null || true
adb shell appops set "$PKG" GET_USAGE_STATS allow 2>/dev/null || true

echo "Enabling Accessibility Service (LockService for double-tap lock & zap)..."
CURRENT_ACC=$(adb shell settings get secure enabled_accessibility_services 2>/dev/null || echo "")
DOT_ACC="$PKG/$PKG.core.platform.LockService"

if [[ "$CURRENT_ACC" != *"$DOT_ACC"* ]]; then
  if [ -z "$CURRENT_ACC" ] || [ "$CURRENT_ACC" = "null" ]; then
    NEW_ACC="$DOT_ACC"
  else
    NEW_ACC="${CURRENT_ACC}:${DOT_ACC}"
  fi
  adb shell settings put secure enabled_accessibility_services "$NEW_ACC" 2>/dev/null || true
  adb shell settings put secure accessibility_enabled 1 2>/dev/null || true
  echo "✓ Enabled LockService in accessibility settings."
else
  echo "✓ LockService accessibility already enabled."
fi

echo "Enabling Notification Listener (OrdersListenerService for delivery tracking)..."
adb shell cmd notification allow_listener "$PKG/$PKG.feature.orders.data.service.OrdersListenerService" 2>/dev/null || true

echo "Note: If Usage or Notification access still needs approval on your device:"
echo "  1. Notification Access: adb shell am start -a android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"
echo "  2. Usage Access:        adb shell am start -a android.settings.USAGE_ACCESS_SETTINGS"
