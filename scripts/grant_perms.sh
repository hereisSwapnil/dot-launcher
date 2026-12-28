#!/usr/bin/env bash
# Grant runtime permissions used by Dot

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

echo "Enabling Notification Listener (OrdersListenerService for delivery tracking)..."
adb shell cmd notification allow_listener "$PKG/$PKG.feature.orders.data.service.OrdersListenerService" 2>/dev/null || true

echo "Note: If Usage or Notification access still needs approval on your device:"
echo "  1. Notification Access: adb shell am start -a android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"
echo "  2. Usage Access:        adb shell am start -a android.settings.USAGE_ACCESS_SETTINGS"
