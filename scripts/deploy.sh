#!/usr/bin/env bash
# Full deploy: build APK, install to device, push config, and start app

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "=== Step 1/4: Building APK ==="
"$SCRIPT_DIR/build.sh"

echo "=== Step 2/4: Installing APK to device ==="
"$SCRIPT_DIR/install.sh"

echo "=== Step 3/4: Pushing Dot Launcher Config ==="
if [ -f "$SCRIPT_DIR/../.local/config.json" ] || [ -f "$SCRIPT_DIR/../private/config.json" ] || [ -f "$SCRIPT_DIR/../config.json" ]; then
    "$SCRIPT_DIR/push_config.sh"
else
    echo "Notice: Neither .local/config.json nor config.json found. Skipping config push."
fi

echo "=== Step 4/4: Launching Dot Launcher ==="
"$SCRIPT_DIR/start.sh"

echo "✓ Full deployment completed!"
