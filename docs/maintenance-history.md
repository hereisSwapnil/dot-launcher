# Maintenance history

## Launcher changes

| Release or change | What shipped |
| --- | --- |
| v1.1.0 | Guided setup and permission-aware toggles for launcher access and optional capabilities. |
| v1.2.0 | Drag reordering and page overview, saved layouts, themed app actions, shortcut search, per-app countdowns, usage details, configuration preview and rollback. Headphone controls gained an optional picker and quieter reconnect behavior. Delivery tracking stopped logging raw notification text. |
| v1.3.0 | Configurable dock long-press actions, including a Google QR scanner action. The double-tap lock configuration and Dot accessibility service were removed. |
| Documentation consolidation | Maintained guides moved into `docs/`. The old root guide paths point here to preserve the links in the project README. The earlier design and config drafts described older implementations. Use the current source map and field reference when acting on those areas. |

Use Git history for individual changes. See the [roadmap](roadmap.md) for open verification and feature work.

## Earlier device checks

The previous improvement plan recorded Galaxy A35 checks for cross-page moves in both directions, overview, dock drag and undo, screen time, shortcut search, confirmation with **Go back**, gesture practice, confirmed export and rejected preview. A later pass covered app and dock actions, page selection, delay editing, Settings scrolling and hidden-app filtering. Back discarded an uncommitted hidden-app change and the recorded exports matched before and after that pass.

These are historical checks against earlier builds. Use the [device checklist](development.md#device-checklist) to record current behavior.
