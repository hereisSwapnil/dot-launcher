#!/usr/bin/env bash
# Restart Dot Launcher on the connected device

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "Restarting Dot Launcher..."
"$SCRIPT_DIR/stop.sh"
sleep 1
"$SCRIPT_DIR/start.sh"
echo "✓ Dot Launcher restarted."
