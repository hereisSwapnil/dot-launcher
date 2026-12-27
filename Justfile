# Dot Launcher Development Command Runner
# Requires `just` (https://github.com/casey/just)

# List all available commands
default:
    @just --list

# Connect to device via ADB over Wi-Fi (e.g. `just connect 192.168.1.50`)
connect ip:
    @./scripts/connect.sh {{ip}}

# List connected ADB devices
devices:
    @./scripts/devices.sh

# Push launcher config to device and reload instantly without stopping the app
push config="":
    @./scripts/push_config.sh {{config}}

# Export live configuration from device to local file (default: .local/config.json)
export out="":
    @./scripts/export_config.sh {{out}}

# Set Dot Launcher as the default home app on device
set-default:
    @./scripts/set_default.sh

# Open system Default Home App chooser in Settings
home-settings:
    @./scripts/set_default.sh --ui

# Build debug APK
build:
    @./scripts/build.sh

# Install APK to device (with runtime permissions automatically granted)
install:
    @./scripts/install.sh

# Start Dot Launcher on device
start:
    @./scripts/start.sh

# Stop Dot Launcher on device
stop:
    @./scripts/stop.sh

# Restart Dot Launcher on device
restart:
    @./scripts/restart.sh

# Full deploy: build APK, install to device, push config, and start app
deploy:
    @./scripts/deploy.sh

# Stream live logcat filtered to Dot Launcher
logs:
    @./scripts/logs.sh

# Grant permissions (Bluetooth, Notifications) and configure LockService Accessibility
grant-perms:
    @./scripts/grant_perms.sh

# Clean build cache and temporary files
clean:
    @./scripts/clean.sh

# Validate and preview a config on the connected device without applying it
preview config="":
    @./scripts/preview_config.sh {{config}}
