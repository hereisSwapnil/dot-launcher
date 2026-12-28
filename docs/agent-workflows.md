# Agent workflows

[AGENTS.md](../AGENTS.md) gives the repository-wide instructions. Use this page to choose the narrowest change and verify it through the same entry point a person uses.

## Edit a live configuration

1. Identify the requested changes and target device and saved layout. For offline work, use the supplied export or start from the public example and flag entries whose identity needs checking on the device.
2. Export to a fresh backup, then create a separate draft under `.local/`. Work from exact app/component/profile identifiers and shortcut IDs in the export. If an app is missing or several profiles match, resolve the identity before changing a replacement list.
3. Edit the requested fields. Keep list order and page IDs unless changing them is part of the request. Preserve other entries when replacing a list or map. Review coupled fields such as `delayed_apps` and `app_delays`, and check all gesture bindings if you include `gestures`. Review any inherited wallpaper flag.
4. Validate the JSON locally and preview it on the selected device if available. Inspect warnings and compare the proposal to the backup, including fields whose changes may be summarized only as preference keys. A config draft or preview does not require changing the Home role or granting permissions.
5. If the task includes applying the config, push the reviewed file and check for `APPLIED`. Export afterward to a fresh path and compare the affected fields. If there is no confirmation or only an effect failure, inspect the actual state before retrying. See the [configuration guide](configuration.md#back-up-preview-and-apply) for commands and recovery.

Example request to give an agent:

> Draft a config for my active Dot layout. Rename the existing Spotify entry to Audio and give YouTube a 10-second delay with confirmation. Keep my other labels and delay rules. Save a separate draft and preview it on my connected test phone.

## Change the application

| Task | Trace before editing | Verify |
| --- | --- | --- |
| Change layout behavior | Home entry point → `HomeViewModel` → repository → storage and active profile | Capacity checks, cancelled gestures, scope of Undo, saved identity |
| Change search or launch | Drawer query and submit → search ranking → Home launch/shortcut path | Empty and no-match queries, custom labels, async results, profile and delay behavior |
| Change config parsing | Settings and ADB → `ConfigManager` → owning section → prefs and export | Old exports, new fields, preview parity, invalid input, omission and replacement semantics |
| Change an integration | Manifest and permissions → registry and data source → widget or Home | Feature disabled, access denied, missing hardware or notification data, normal update and cleanup |
| Update documentation | [Source map](architecture.md) → owning implementation → tests and scripts | Links and anchors, command examples, active feature behavior and any device-only claims |

Use the [development checks](development.md) that match the change. In the handoff, name the files or fields changed, commands run, and device coverage or unverified behavior. For config work, include the backup and draft locations without copying personal values into the handoff.
