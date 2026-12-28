# Configure Dot with JSON

Use [config.example.json](../config.example.json) for a new setup. For an existing setup, export first and keep private files under Git-ignored `.local/`. Exports can include app identities, custom labels, and Bluetooth names or addresses.

## Back up, preview and apply

Run from the repository root with ADB on your PATH, Python 3 available for export, and one authorized device connected. If several devices are connected, set `ANDROID_SERIAL` to the intended device serial. Choose the intended **Saved layout** in Dot first. Use fresh filenames to protect earlier backups and drafts.

```sh
adb devices -l
./scripts/export_config.sh .local/before.json
cp .local/before.json .local/proposed.json
```

Edit the proposed file, then validate the JSON and ask the installed launcher to preview it.

```sh
python3 -m json.tool .local/proposed.json >/dev/null
./scripts/preview_config.sh .local/proposed.json
```

Review additions, removals, reorder notices, unavailable apps, capacity warnings and wallpaper effects. The preview runs the import staging logic against the phone's current preferences without saving or applying effects. Some integration data is interpreted at runtime, so a successful preview does not prove shortcut availability, regex matches, or Bluetooth compatibility.

```sh
./scripts/push_config.sh .local/proposed.json
./scripts/export_config.sh .local/after.json
```

Check the active layout on the phone and compare the after export with the intended change. The push script waits for a confirmed apply result. The export script pulls a fresh file, checks its required arrays, then replaces the requested destination. Its default destination is `.local/config.json`, which can overwrite a draft.

On the phone, **Dot settings → Import configuration** opens the Android file picker and previews a local JSON file up to 1 MiB. **Restore previous setup** restores the private preferences snapshot taken before an import, including inactive layouts. An exported JSON file covers the active layout and shared fields only. Reapply a reviewed backup to restore its represented settings. Neither method restores wallpaper images, deleted apps or inaccessible shortcuts.

| Apply result | What it means |
| --- | --- |
| `APPLIED` | Dot committed preferences and finished the requested effects. |
| `REJECTED` | Parsing or section validation failed before the settings commit. |
| `SAVE_FAILED` | Dot could not confirm snapshot or preference persistence. Inspect the current state before retrying. |
| `EFFECT_FAILED` | Preferences were saved, but a follow-up effect failed. Check the wallpaper and preferences separately. |
| No confirmation | Check the connection and installed build. Older builds may change settings without returning a result. Inspect the active layout before retrying. |

For details, run `adb logcat -d -s DotConfig DotLayout`. Work from a fresh export if someone edited the layout after the original backup.

## JSON reference

Use top-level fields for new configs. The importer also supports legacy nested forms such as `home`, `appearance`, `app_drawer`, `digital_wellbeing` and `bluetooth`; the [config section sources](architecture.md#configuration-flow) define precedence. Use strict JSON for tooling. The app itself can strip line and block comments.

Most omitted fields leave stored values alone. Explicit collections usually replace the corresponding list or map. Two important exceptions are that a supplied `gestures` object resets omitted bindings to their catalog defaults, and each import resets the stored `match_system_wallpaper` flag unless the payload explicitly enables it. An empty `pages` array leaves the page list unchanged.

### Layout and search

| Field | Values and effects |
| --- | --- |
| `favorites` | Ordered app identifiers, up to seven. |
| `dock` | Up to four ordered apps or shortcuts. Use an app identifier, `package::shortcut_id` for a discoverable primary-profile shortcut, or the exact exported entry. Legacy object entries accept `package` and optional `type` and `shortcut_id`. |
| `dock_long_press` | Map from exact exported dock entry to an [action](#gestures-and-actions). An unmapped entry or `none` opens the regular menu. |
| `pages` | Ordered objects with `name`, ordered `apps` and optional `id`. Preserve exported IDs when editing existing pages. Each page holds up to 24 apps. |
| `hidden_apps` | Drawer exclusion list. An empty array clears it. |
| `custom_labels` | Map from app identifier to a visible label. Supplying the map replaces the current labels. Search still matches original names. |

Use exact exported `package/activity#serial` keys to preserve Android activity and profile identity. Unqualified packages prefer the primary profile. Qualifiers such as `#work` and `#clone` match a non-primary profile and can be ambiguous. An exact component key with a numeric serial can be retained while a profile is paused. Exported dock shortcuts encode package, shortcut ID and user serial separated by JSON-escaped tabs. Preserve those values verbatim on the same device and recheck serial mappings and shortcut availability on another device.

### Appearance

| Field | Values and effects |
| --- | --- |
| `theme` | `dark`, `light`, `black` or `amoled`. A hex string such as `#121212` sets a custom background. Prefer named presets over legacy numeric indices. |
| `background`, `foreground` | Custom Android hex colors. Use six-digit RGB or eight-digit ARGB with a leading `#`. |
| `font_scale`, `alignment` | `small`, `medium`, `large` and `left`, `center`, `right`, respectively. |
| `icon_saturation`, `icon_alpha` | Use numbers from 0 to 1 for page icons. |
| `clock`, `date` | Boolean visibility or preset names. Clock examples include `12h`, `ampm`, `24h` and `24h_pad`. Date examples include `full`, `short`, `numeric` and `iso`. Both accept `off`. For separate clock patterns or a custom date pattern, use `clock_and_date` with `clock_format_12h`, `clock_format_24h` or `date_format`. |
| `next_alarm` | Boolean for the next scheduled system alarm indicator. |
| `wallpaper` | Boolean for whether Dot shows the system wallpaper. |
| `match_system_wallpaper` | `true` replaces both home and lock screen wallpapers with Dot's background color after save. An export can contain this flag, so review it before reapplying. |

The [preset asset](../app/src/main/assets/presets.json) lists IDs, aliases, defaults and date/clock patterns.

### Gestures and actions

`gestures` maps `swipe_up`, `swipe_left`, `swipe_right`, `long_press` and `pinch_in` to actions. Default bindings and boolean shorthand are defined in [gestures.json](../app/src/main/assets/gestures.json). When editing one entry, carry over the other existing entries to preserve their bindings. Canvas interaction can take precedence over a binding.

Action strings shared with `dock_long_press` include `none`, `app_drawer`, `settings`, `zap`, `flashlight`, `camera`, `qr_scanner` or a launchable package name. Package actions launch through Android's package intent for the current user. QR scanning depends on a compatible Google Play services activity.

### Wellbeing and integrations

| Field | Values and effects |
| --- | --- |
| `screen_time` | Boolean Home screen-time display. Android Usage access is separate. |
| `delay_seconds`, `strict_delay` | Nonnegative integer countdown and boolean strict mode. |
| `delayed_apps` | App identifiers that get a countdown. |
| `app_delays` | Full replacement map of app identifiers to rules with optional `seconds` and `confirm`. Missing seconds inherits the global duration. Include an app in `delayed_apps` to enable its rule. |
| `show_headphone_button` | Boolean. Hide the Home button independently of the `zap` action. |
| `zap_bluetooth` | Boolean or ordered list of paired names, name fragments or addresses. `true` enables reconnect, `false` disables it and clears targets, and a nonempty list sets targets and enables it. Choosing a device can add its address to the list. |
| `zap_prefer_last`, `headsets` | Boolean preference for the last connected match, and optional UUID-keyed headset definitions layered over [headsets.json](../app/src/main/assets/headsets.json). |
| `delivery_tracking` | Boolean, enabled package list, or object with `enabled`, `monitored_packages` and `apps`. A boolean clears the package filter. A nonempty package list limits monitoring. Android Notification access is separate. |
| `delivery_apps` | Map of package names to rule objects with optional `eta_regex`, layered over [delivery_apps.json](../app/src/main/assets/delivery_apps.json). The first capture group provides ETA minutes. |

This example enables a delay for one app. Merge with the existing delay collections if other app rules should carry over.

```json
{
  "delayed_apps": ["com.google.android.youtube"],
  "app_delays": {
    "com.google.android.youtube": { "seconds": 10, "confirm": true }
  }
}
```

The [agent workflow](agent-workflows.md#edit-a-live-configuration) covers how to make a focused change and verify it on the intended layout.
