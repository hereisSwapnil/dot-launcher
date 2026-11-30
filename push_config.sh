#!/usr/bin/env bash
# Push Dot Launcher config to device and reload
# Convenience wrapper pointing to scripts/push_config.sh
exec "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/scripts/push_config.sh" "$@"
