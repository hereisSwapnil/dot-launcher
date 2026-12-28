<div align="center">
  <img src="assets/logo.png" alt="Dot Launcher" width="240" />

  **An AI-first, distraction-free Android launcher.**

  A native Java launcher for Android 12 and newer. Arrange apps directly on your phone or use a JSON file you or an AI agent can edit.
</div>

---

## Why I built it

Customizing a phone launcher shouldn't mean digging through twenty settings menus just to pin apps, tweak fonts, or turn on a gesture. I wanted a calm, fast Android home screen where you can just tell an AI agent what you want—and let it configure your entire setup, enable features, and push updates straight to your phone.

## Real-world screen time impact

Measured directly from on-device Android `UsageStatsManager` history:

| Period | Screen Time (excl. Maps) | Daily Average | YouTube (Mindful Delay target) |
| :--- | :--- | :--- | :--- |
| **Previous month** *(Oct 24 – Nov 23, without Dot)* | 107h 14m | **3h 34m / day** | 29h 38m (~59m / day) |
| **Previous week** *(Dec 4 – Dec 11, with Dot)* | 13h 55m | **1h 59m / day** *(-44%)* | 1h 45m (~15m / day, *-75%*) |

## Screenshots

| Home (with live Blinkit ETA ring) | App drawer search | Dot settings |
| :---: | :---: | :---: |
| ![Dot Home screen with Blinkit order progress](media/screenshots/home.png) | ![Dot App Drawer scrolled with search](media/screenshots/drawer.png) | ![Dot Settings menu](media/screenshots/settings.png) |

| Icon page — AI & Tools | Icon page — Finance & Go |
| :---: | :---: |
| ![Dot AI and Tools icon page](media/screenshots/page-ai-tools.png) | ![Dot Finance and Go icon page](media/screenshots/page-finance.png) |

## What it does

- **AI-first configuration** — Describe your ideal setup to an agent, generate a config, and apply themes, favorites, dock shortcuts, icon pages, and gestures without touching a menu
- **Ultra-minimal home screen** — Clean clock, date, daily screen time, pinned text favorites, and monochrome dock shortcuts
- **Fast fuzzy search** — Swipe up and start typing to find any app, even with typos or work-profile apps
- **Mindful delays** — Add a short pause before opening distracting apps to break autopilot habits
- **Live delivery rings** — Passive ETA countdown rings for active food and grocery orders right on your home screen
- **Instant headset controls** — Reconnect headphones, check reported battery levels and switch supported noise-control modes on Home
- **Effortless gestures** — Double-tap to lock, swipe down for notifications, and swipe across custom icon pages

## Using Dot

| To do this | Gesture |
| --- | --- |
| Reorder favorites | Hold a name until it lifts, drag up or down, then release. |
| Reorder icons | Hold an icon, then drag within a page or pause at a side edge to preview an adjacent page. Release to move it. |
| Arrange the bottom bar | Hold and drag an app or shortcut. Moves save silently. Long-press an app or shortcut and select **Undo** to reverse the latest eligible edit. |
| See all pages | Hold empty space on Home or an app page, or tap a page title. Swipe across the zoomed-out previews. Tap the center preview or checkmark to open it. |
| Reorder pages | Hold a centered app page and drag left or right by one position. You can keep dragging after the initial hold. Home stays first. |
| Manage pages | In the overview, use the plus to add a page, the pencil to rename, the bin to delete, or the curved arrow to undo an eligible edit. |
| Manage an app | Hold and release without moving. Tap **Pin** or **Unpin** for Home, **Pages** for icon pages, or **Dock** for apps and shortcuts. **Earlier** and **Later** move an item one slot. |
| Find an app | Swipe up and type its original or custom name. Go opens the bold first match. The first app can also offer up to two shortcuts. A blank search or no matches opens nothing. |
| Pause before launching | Long-press an app and choose **Delay**. Choose a per-app duration or leave it blank for the default. Enable **Ask before opening** for a second choice after the pause. |
| Connect headphones | Tap the headphone icon to reconnect. Hold it to choose a paired audio device. Tapping while connected is silent. |
| Open Dot settings | Hold empty space, then tap the gear in the overview. |

On an icon page, **Move** transfers the icon to another page. **Pages** lets you select several pages at once. Full pages are dimmed unless the app is already there. Tap **Save** to apply the selection or Back to discard it. Cross-page moves append to the destination. Export the current layout before applying a configuration.

Under **Dot settings → Navigation**, turn off **Headphone button** to hide the icon. To reconnect by gesture, choose **Gestures**, select a gesture and assign **Connect headphones**. Automatic connection uses Dot’s accessibility service. Without it, Dot opens Android Bluetooth settings.

Double-tap screen locking is handled by Samsung's built-in **Double tap to turn off screen** gesture. Dot leaves its own double-tap action empty so Samsung can perform the normal lock behavior, which keeps fingerprint unlock and Google Pay compatibility. Accessibility is only needed for optional system actions such as opening notifications, screenshots, quick settings, and automatic headphone connection.

Tap screen time to see today’s top apps and the past seven days. In Dot settings, tap a theme, text size, alignment or icon style to apply it immediately. Use **Gestures → Try gestures** to practice without triggering actions.

To hide an app from the drawer, hold it there and choose **Hide**. To bring it back, open **Hidden apps** in Settings, clear its checkmark and tap **Save**. Hidden apps appear first. Searching keeps your pending selections.

Switch between Personal, Work and Evening under **Saved layout**. Each new layout starts as a copy of the active one. The optional daily schedule uses local time and refreshes when Home is active. Selecting a layout manually disables scheduling.

## Build and install

Use JDK 17, Android SDK Platform 36 and ADB. Connect one authorized device running Android 12 or later.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Choose Dot as your default Home app in Android settings. If Dot is already installed, use an APK signed with the same key to preserve your setup. A debug build cannot update a release build signed with a different key.

## Config and setup

Start with [config.example.json](config.example.json) or export your current layout. The [configuration guide](CONFIGURATION.md) covers backups, app labels, mindful delays and how to read import results.

Built-in presets and device definitions live in:
- [presets.json](app/src/main/assets/presets.json) — themes, font sizes, alignments, and clock/date formats
- [gestures.json](app/src/main/assets/gestures.json) — available canvas gestures and default actions
- [headsets.json](app/src/main/assets/headsets.json) — supported Bluetooth ANC profiles
- [delivery_apps.json](app/src/main/assets/delivery_apps.json) — supported delivery tracking apps

The [Justfile](Justfile) includes shortcuts for development. `just deploy` installs a debug build and applies a local configuration if present. Use `just push` for configuration changes alone.

See the [improvement plan](IMPROVEMENT_PLAN.md) for completed work, device checks and remaining priorities.

---

<div align="center">
  Made by <a href="https://github.com/hereisSwapnil">hereisSwapnil</a> · Built for focus
</div>
