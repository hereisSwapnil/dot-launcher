# Dot Launcher improvement plan

Keep the text favorites, quiet dock and bottom-aligned icon pages. Prioritize reliable gestures, predictable launches and recoverable configuration changes.

## Implemented

| Area | Changes |
| --- | --- |
| Home and icon pages | Hold and drag to reorder, preview neighboring positions, release without moving for the menu, or use one-step Move commands. A cancelled drag preserves the order. |
| Navigation | Cancelled swipes settle back. Interrupting an animation starts from the visible position. Rebuilding pages preserves the selected page when possible. |
| Drawer | Search original and custom names, highlight the first result and clear an empty result. Blank Go and repeated hardware Enter events cannot launch an app. |
| Mindful delay | A modal countdown blocks underlying interactions. Matching dock shortcuts and package gestures respect the delay. |
| Configuration | Validate supplied values, stage changes before committing, defer wallpaper updates and report import results to ADB. See the [configuration guide](CONFIGURATION.md). |
| Performance and checks | Limit concurrent icon loads, discard stale results, enable lint error enforcement and add JVM regression tests. |

## Verification baseline

- Run `./gradlew testDebugUnitTest lintDebug assembleDebug`. The current suite has 17 tests for search ranking, editor actions, config handling, pager decisions and reorder positions. Lint reports zero errors and nine warnings.
- The signed release was tested on a Samsung Galaxy A35. Checks included Home, drawer search, blank Enter, clearing no matches, page navigation, cancelling a normal delay, rejecting a negative delay, reordering favorites and icons, cancelling an icon drag and opening the Move menu.
- The device checks covered an existing layout. Strict mode, work-profile launch policies, a full grid across multiple rows and accessibility still need device coverage.

## Next priorities

### 1. Protect saved layouts and launches

- Make export return an explicit result, as import does. A failed export must never replace a local backup with a stale device file.
- Add a configuration preview with changed lists, unresolved apps and wallpaper effects. Keep a last-known-good settings snapshot and verify restore across restarts.
- Exercise strict countdown behavior on Android 12 and a recent Android release. Test Back, Home, a second touch, a dock shortcut and the same package in personal and work profiles. Leaving Dot must never trigger a later launch.

### 2. Improve layout and motion

- Test large text, small screens, landscape and full pages. Size the grid from available space, allow longer labels and keep the last row reachable.
- Keep favorites steady as delivery and headset controls appear. Check TalkBack navigation, 48 dp touch targets and disabled animations.
- Test rapid drawer open and close cycles with keyboard transitions. Measure frame times and search latency with 300 or more apps before moving ranking off the main thread.
- Extend reordering to cross-page drags and the bottom bar. Preview the destination, preserve the source on cancellation and keep a menu alternative.

### 3. Add optional controls

- Group Settings into Appearance, Gestures, Focus and Integrations. Show permission status beside each feature.
- Build a gesture editor from the [gesture catalog](app/src/main/assets/gestures.json). Warn about conflicting navigation gestures and provide a reset action.
- Pilot manual Work and Evening profiles once snapshot restoration is reliable. Test timed return after a restart.
- Offer an optional Open or Go back choice at the end of a mindful delay. Keep automatic opening as the default.
