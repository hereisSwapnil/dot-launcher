# Architecture and source map

Dot is a single Android application module with programmatic Java views. The package root is [app.hereisswapnil.dot](../app/src/main/java/app/hereisswapnil/dot/). Most features divide presentation, domain contracts and use cases, and data implementations into adjacent packages. Android activities and adapters coordinate the platform-facing work.

## Entry points

| Entry point | Responsibility |
| --- | --- |
| [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) | Declares the Home role entry, package visibility queries, requested permissions, receiver and notification listener. |
| [DotApp](../app/src/main/java/app/hereisswapnil/dot/DotApp.java) and [AppContainer](../app/src/main/java/app/hereisswapnil/dot/core/di/AppContainer.java) | Construct shared repositories, registry assets and the configuration manager. The container creates feature view models and attaches the delivery data source. |
| [HomeActivity](../app/src/main/java/app/hereisswapnil/dot/HomeActivity.java) | Hosts Home, the drawer, icon pages and overview. Builds views, observes feature state, arbitrates touch and owns the launch and activity lifecycle paths. |
| [SettingsActivity](../app/src/main/java/app/hereisswapnil/dot/SettingsActivity.java) | Hosts appearance, layouts, permission setup, gesture practice, hidden apps and reviewed JSON import and restore. |
| [AdbReceiver](../app/src/main/java/app/hereisswapnil/dot/AdbReceiver.java) | Receives explicit shell broadcasts under `android.permission.DUMP`. Runs import, preview and export off the main thread and reports their ordered-broadcast results. |
| [OrdersListenerService](../app/src/main/java/app/hereisswapnil/dot/feature/orders/data/service/OrdersListenerService.java) | Receives Android notification events after Notification access is granted. Parses relevant updates into live orders and removes orders when their source notifications disappear. |

## Feature ownership

| Feature | Start here | Data and boundaries |
| --- | --- | --- |
| [Home](../app/src/main/java/app/hereisswapnil/dot/feature/home/) | `HomeViewModel`, `HorizontalPagerController`, `PageOverview`, `ReorderDrag`, `PageEdgeDrag`, `LayoutEdits` | `HomeRepositoryImpl` and `HomeLocalDataSource` store favorites, dock and pages. `ShortcutDataSource` uses Android launcher shortcuts. `LayoutProfiles` swaps the saved keys for the active layout. |
| [Drawer](../app/src/main/java/app/hereisswapnil/dot/feature/drawer/) | `DrawerViewModel`, `SearchAppsUseCase` and root `DrawerSubmit` | `AppsLocalDataSource` enumerates launchable apps and profiles. Search ranks original and custom names and omits hidden keys. The view model refreshes apps and loads leading shortcuts asynchronously. |
| [Gestures](../app/src/main/java/app/hereisswapnil/dot/feature/gestures/) | `CanvasGestureDetector` → `GestureDispatcher` → `GestureViewModel` → `ExecuteGestureUseCase` | `GestureCatalog` reads the gesture asset and the repository stores bindings. `ActionExecutorImpl` dispatches platform actions or calls back into Home for navigation and app launches. |
| [Settings](../app/src/main/java/app/hereisswapnil/dot/feature/settings/) | `SettingsViewModel` and `SettingsActivity` | `SettingsRepositoryImpl` resolves current appearance with `PresetRegistry`. `AppearanceConfigSection` handles JSON and applies wallpaper effects after a successful preference commit. |
| [Wellbeing](../app/src/main/java/app/hereisswapnil/dot/feature/wellbeing/) | `ScreenTimeWidget`, `WellbeingViewModel`, `MindfulDelayManager` | `UsageStatsDataSource` estimates foreground usage. The repository reads the active layout's delay rules, and Home sends the launch paths through the countdown before invoking Android. |
| [Orders](../app/src/main/java/app/hereisswapnil/dot/feature/orders/) | `OrdersListenerService`, `OrdersViewModel`, `OrderTrackerWidget` | `DeliveryAppRegistry` resolves package rules and ETA regexes. `OrdersDataSource` holds live orders in memory, keyed by notification, and posts updates to observers on the main thread. |
| [Audio](../app/src/main/java/app/hereisswapnil/dot/feature/audio/) | `AudioViewModel`, `AudioRepositoryImpl`, `BluetoothAudioDataSource` | `HeadsetRegistry` matches advertised UUIDs with definitions. `HeadsetProtocolChannel` handles supported protocol commands. Home renders the picker, connection state, reported battery and available noise modes. |

For themed sheets and permission prompts, see [core/ui](../app/src/main/java/app/hereisswapnil/dot/core/ui/). Android resources are in [res](../app/src/main/res/) and runtime definitions are in [assets](../app/src/main/assets/).

## State and identity

[PrefKeys](../app/src/main/java/app/hereisswapnil/dot/core/preferences/PrefKeys.java) opens the private `dot` SharedPreferences file. Active layout fields use normal keys. `LayoutProfiles` saves inactive copies with `layout.<index>.` prefixes. It switches the owned keys together, and fields outside its inclusion list are shared.

[InstalledApp](../app/src/main/java/app/hereisswapnil/dot/core/model/InstalledApp.java) and [AppKeyResolver](../app/src/main/java/app/hereisswapnil/dot/core/config/AppKeyResolver.java) carry component and Android user identity. Keep those keys intact through storage, search, page moves, export and launch. Dot's Personal, Work and Evening layouts are independent of Android users.

## Configuration flow

1. Settings or ADB submits JSON to [ConfigManager](../app/src/main/java/app/hereisswapnil/dot/core/config/ConfigManager.java).
2. The manager stages writes through seven `ConfigSection` implementations registered by `AppContainer`. Each is under its feature's `data/config` package. The sections own input parsing and export.
3. Preview supplies [ConfigPreview](../app/src/main/java/app/hereisswapnil/dot/core/config/ConfigPreview.java) as an editor. It collects staged writes and warnings without committing.
4. Apply stages the same sections, writes the private [PreferenceSnapshot](../app/src/main/java/app/hereisswapnil/dot/core/config/PreferenceSnapshot.java), commits the editor, then runs post-commit effects. The result distinguishes an effect failure from failure to save.
5. Export merges the feature sections into one JSON object for the active layout. Preferences and app enumeration feed Home's refresh paths.

## Where to extend

- **Config field** · Update the owning `ConfigSection` and keep parsing and export in sync. Verify missing values, malformed input, preview and round trips. For a layout-specific preference, inspect `LayoutProfiles.included` as well.
- **Gesture or action** · Trace touch ownership through Home, then the gesture catalog, `ActionType` and `ActionExecutorImpl`. Check the Settings picker and practice surface if they should expose the change.
- **Delivery app or headset** · Start with the corresponding asset and registry. Use sanitized ETA examples for delivery rules. Check the supported driver and modes before adding a headset definition.
- **Home display** · Follow the widget lifecycle and Home's observers. Check resume, pause, page changes, rotation and permission changes when the display depends on platform data.
