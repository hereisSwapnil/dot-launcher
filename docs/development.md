# Build, test and troubleshoot

Use JDK 17, Android SDK Platform 36 and the checked-in Gradle wrapper. Install Android Platform Tools for ADB device work and Python 3 for the export script. Use an Android 12 or newer device or emulator. The [app build file](../app/build.gradle) and [wrapper properties](../gradle/wrapper/gradle-wrapper.properties) declare the toolchain and SDK levels.

## Local verification

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Unit tests cover drawer submit and ranking, config staging and preview, layout switching, page movement and undo, pager and drag state, and headphone behavior. See [app/src/test](../app/src/test/). Android UI, permissions, real notifications and Bluetooth still need device checks.

For an authorized development device, install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Choose Dot as default Home in Android settings to test the launcher role. Updating an existing installation requires a matching signing key. A signature mismatch is a reason to use the matching build or a separate test device, since uninstalling deletes local Dot settings.

To build a signed release, populate the ignored `key.properties` file using [key.properties.example](../key.properties.example) and an authorized keystore. Run `./gradlew assembleRelease` for an APK or `./gradlew bundleRelease` for an app bundle. Both validate the signing setup.

## Script reference

Run from the repository root. [Justfile](../Justfile) wraps the scripts for people with `just` installed.

| Task | Command or behavior |
| --- | --- |
| Connect and inspect | `just connect <ip[:port]>` connects to an already available ADB endpoint and defaults to port 5555. `just devices` lists devices. |
| Build or clean | `just build` assembles debug. `just clean` runs Gradle clean. |
| Install and open | `just install` installs debug for user 0 with runtime permission grants and builds first if the APK is missing. `just start`, `just stop` and `just restart` target Dot. |
| Choose Home | `just home-settings` opens the Android chooser. `just set-default` attempts to set Dot as default Home for user 0. `./scripts/set_default.sh status` checks the current Home handler. |
| Config operations | `just export <path>`, `just preview <path>`, and `just push <path>` wrap the [config workflow](configuration.md#back-up-preview-and-apply). |
| Deploy | `just deploy` builds, installs, may push a local config, and opens Dot. It checks `.local/config.json`, `private/config.json`, then `config.json`. |
| Permissions and logs | `just grant-perms` attempts runtime and special access grants for development. Verify the resulting state in Android Settings. `just logs` streams layout, headset, usage and Android runtime tags. |

The root [push_config.sh](../push_config.sh) and [sync-config.sh](../sync-config.sh) both delegate to the push script. For reliable config changes use preview and confirmed apply. The receiver also supports lightweight layout broadcasts. `LIST_SHORTCUTS` takes a `pkg` extra and logs primary-user shortcut IDs to `DotLayout`. `SET_HOME` takes comma-separated `apps`, `SET_DOCK` takes comma-separated `items`, and `SET_PAGE` takes a `name` and `apps`, or `delete=true`. These direct edits do not use the JSON import preview and snapshot flow.

## Device checklist

On an authorized device or emulator, check only the surfaces affected by the change. Record Android version, default Home status, relevant permission state and what you exercised.

| Surface | Exercise |
| --- | --- |
| Home and pages | Cold start and resume, swipe through pages, drag within and across pages, cancel a drag, try a full destination, and check Undo after an eligible move. Check large text, orientation and system Back. |
| Drawer and launches | Search by original and custom names, press Go on an empty query or no match, and try a leading shortcut. With Android profile access, verify that equivalent package names launch the intended profile. |
| Layouts and config | Save a disposable backup, preview valid and malformed drafts, check export identity round trips, and verify layout switching and restore after restart. Exercise apply and restore on a test layout. |
| Wellbeing | Check tap and Back behavior during ordinary and strict countdowns, confirm or cancel afterward, and leave Dot mid-countdown. Check screen-time permission and daily totals. |
| Integrations | Exercise delivery tracking with sanitized notifications and check removal or local hiding. Check headphone behavior with Bluetooth permission denied, with a paired headset, and with supported noise modes. |

If shortcuts are missing, check the Home role, Android profile availability and whether the publisher exposes them. If screen time or delivery tracking is missing, check the app toggle and the separate Android access grant. For configuration failures, see the [apply results](configuration.md#back-up-preview-and-apply). Keep private exports and notification details out of shared logs and reports.
