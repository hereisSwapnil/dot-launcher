# Dot Launcher improvement plan

Keep the home screen quiet. Search finds installed apps and their published shortcuts. Layouts change what is visible, while mindful delays remain optional and specific to launches through Dot.

## Implemented in this update

| Area | What changed | Current boundaries |
| --- | --- | --- |
| Moving apps | Reorder the bottom bar, move between pages with the Move action or by holding at an edge, preview adjacent pages, and undo moves. Validate the full page selection before saving. | Cross-page drops append. Re-enter an edge to advance again. A new page created during a move stays after undoing the move. |
| Page navigation | Hold empty space to zoom out, swipe between live previews and drag a page to reorder it. Grid width follows available space, labels wrap and overflow can scroll. | Home stays first. Each drag moves one position. Undo is available on demand without a banner. The grid still has a maximum of four columns and 24 entries. |
| Search | Load up to two shortcuts for the leading app asynchronously. Keep Go bound to the highlighted app and apply the delay policy to shortcuts. | Availability depends on the app, profile and launcher access. |
| Mindful delays | Set per-app seconds and optional confirmation. Strict countdown is available in Settings. | An empty duration inherits the global value. Confirmation applies after the countdown. |
| Saved layouts | Personal, Work and Evening retain separate favorites, dock, pages and delays. Scheduling is optional and disabled by default. | The initial schedule has fixed local boundaries of midnight, 09:00 and 18:00. It runs on Home resume and minute ticks while Home is idle. |
| App actions | Hold and release for labeled actions. Select several pages or dock shortcuts, edit a delay or rename an app in a themed sheet. | Available actions depend on the surface and position. Android handles uninstall confirmation. |
| Settings | Choose appearance and layouts inline, toggle clock and date options, search hidden apps, edit and practice five gestures. | The editor leaves swipe up, horizontal navigation and long press alone. Profiles share appearance and gesture bindings. |
| Usage | Tap screen time to view today's most used apps and seven daily totals using one foreground-session calculation. | Usage access is optional. The calculation credits the most recently resumed app and depends on available event history. |
| Configuration | Preview on device or through ADB, save a private rollback snapshot before import, retain component and profile IDs, require confirmed exports and validate local files. | JSON exports cover the active layout. The private rollback includes all saved layouts. Previous wallpaper images are outside the snapshot. |
| Integrations | Stop logging raw delivery notification text. Hold a delivery to see its update time or hide that app’s orders locally. Show headset battery levels, offer a paired-device picker and keep connected taps silent. | Hiding is temporary and does not dismiss the source notification. |

See [Using Dot](README.md#using-dot) and the [configuration guide](CONFIGURATION.md).

## Verification record

- Run `./gradlew testDebugUnitTest lintDebug assembleDebug`. The suite has 31 tests, including full-page rejection, atomic move and undo, stale undo, profile isolation, schedule boundaries, preview warnings and offline work-component identity.
- Galaxy A35 checks during development covered cross-page movement in both directions, page overview, dock drag and undo, screen-time details, shortcut search, optional confirmation with Go back, gesture practice, verified export and rejected preview. The latest A35 pass also covered app and dock actions, page selection, delay editing, Settings scrolling, gesture practice and hidden-app filtering. Back discarded a pending hidden-app change. The exported configuration matched before and after testing.
- Signed release builds require a matching local signing configuration. ADB preview and export work without changing the default launcher or applying test configurations.

## Remaining priorities

### 1. Protect saved layouts

- Test restore using a disposable device with personal and work copies of the same app, inactive layouts, missing shortcuts and a paused profile. Check rollback after restart, failed writes and unavailable storage.
- Add explicit profile mapping for transfers to another device. Show app names and line-by-line differences in previews. Prevent accidental replacement of unresolved entries.
- Make creating a page and moving to it a single undoable operation. Add Undo to page deletion and prevent an obsolete Undo action crossing layout changes.

### 2. Refine navigation and accessibility

- Let a cross-page drop choose a slot and preview it under the finger. Allow continuous reordering across several pages in one drag. Retain the labeled one-step actions for people who prefer tapping.
- Verify large text, landscape, 24-item pages, 48 dp touch targets, TalkBack, disabled animations and both navigation modes on API 31 and a recent device.
- Keep favorites steady as orders, alarms and headset controls appear. Test rapid drawer reopen and cancelled page gestures. Measure frame time and search latency on the same device with 300 or more apps.
- Add a live appearance preview and finer icon controls. Keep unsupported gesture bindings out of the editor.

### 3. Extend optional controls

- Offer editable layout times and weekday choices. Check time-zone changes, midnight, manual overrides and interrupted gestures. Retain manual switching.
- Verify per-app rules against a paused work profile, strict mode, system Home and every supported launch route. Consider an optional local count of deliberate cancellations.
- Test overnight sessions and split screen before adding configurable usage exclusions. Test stale delivery ETAs with synthetic notifications and headset actions with paired hardware.
