# Configure Dot with ADB

Use one authorized Android device with Dot installed. Run these commands from the repository root. The scripts also work without [just](Justfile).

## Save the current layout

```sh
adb devices
./scripts/export_config.sh .local/before.json
python3 -m json.tool .local/before.json
cp .local/before.json .local/config.json
```

Check that the export reflects your latest changes before editing. The script requires Python 3 and waits for Dot to confirm a fresh export. It validates the downloaded JSON before replacing your local copy. Use a fresh backup filename if you already have a snapshot. The default export path is `.local/config.json`, which can overwrite edits.

Keep personal config files under the Git-ignored `.local/` directory. They can contain installed app names, labels and paired device names.

## Headphone shortcut

Set `show_headphone_button` to `false` to hide the Home icon while keeping the `zap` gesture available. Set `zap_bluetooth` to a list of paired device names, name fragments or Bluetooth addresses. Choosing a new device in the picker adds its address to this list. Treat exports as private. Set `zap_prefer_last` to `true` to prefer the last connected match. Setting `zap_bluetooth` to `false` disables reconnect and clears the target list.

## Edit a layout

The [example](config.example.json) shows a complete setup. This excerpt illustrates how related fields work together.

```json
{
  "favorites": ["com.whatsapp", "com.spotify.music"],
  "custom_labels": {"com.whatsapp": "Chat"},
  "pages": [
    {"name": "Tools", "apps": ["com.android.settings", "com.google.android.apps.maps"]}
  ],
  "delay_seconds": 5,
  "strict_delay": false,
  "delayed_apps": ["com.google.android.youtube"],
  "app_delays": {
    "com.google.android.youtube": {"seconds": 10, "confirm": true}
  },
  "next_alarm": true
}
```

- The order of `favorites` and each page’s `apps` determines the layout. Supplying a list replaces that list. Export after dragging items if you want to keep the new order in your next config.
- Search matches both “Chat” and “WhatsApp”. An exact visible name ranks ahead of an exact match on the original name. Hidden apps remain excluded.
- `dock_long_press` optionally maps an exact exported dock entry to an action such as `qr_scanner`, `settings`, `app_drawer`, or an installed package name. Unmapped entries keep their normal edit menu, and dragging still rearranges the dock.
- Use the identifiers from your export to distinguish personal and work apps. Unavailable apps can be skipped during import.
- `delay_seconds` accepts a nonnegative integer. Strict mode disables tap and Back cancellation in the countdown. Leaving Dot cancels the pending launch. Delays apply to launches through Dot, including matching dock shortcuts and app gestures.
- `match_system_wallpaper` can replace **both home and lock screen wallpapers**. Review this setting before pushing. A config export does not back up wallpaper images.
- `app_delays` replaces per-app overrides. Include the same apps in `delayed_apps` to enable their countdowns. Omitting `seconds` uses the global duration.
- To choose what to export, hold empty space, tap the gear and choose **Saved layout**. Manual selection turns off **Daily schedule**. Re-enable it afterward if needed.
- Exports cover the active layout. Page IDs, component names and user serials preserve device-specific identities. Verify profile mappings manually when moving to another device. Dock shortcuts use escaped tab separators to retain the profile.
- Personal, Work and Evening store their own favorites, pages, dock and delays. Other settings are shared. The optional schedule selects Personal at midnight, Work at 09:00 and Evening at 18:00 when Home is active.

## Preview before applying

```sh
./scripts/preview_config.sh .local/config.json
```

The preview runs import validation on the device without committing changes. Check counts, missing items, capacity warnings and wallpaper effects. You can also choose **Dot settings → Import configuration** to review a local JSON file up to 1 MiB. After an import, **Restore previous setup** restores the preceding private preferences snapshot, including inactive layouts. It cannot restore wallpaper images.

## Apply and verify

```sh
./scripts/push_config.sh .local/config.json
```

The script uploads the file and waits for Dot to acknowledge the import. The current script requires a launcher build that returns a result. An older build can apply settings without confirming them.

| Result | Meaning and next step |
| --- | --- |
| `APPLIED` | Dot saved the preferences and completed requested effects. Check the layout on the phone. |
| `REJECTED` | Parsing or section validation failed before preferences were committed. Fix the reported section and retry. |
| `SAVE_FAILED` | Dot could not confirm persistence. Check device storage and inspect the current settings before retrying. |
| `EFFECT_FAILED` | Preferences were saved, but a follow-up effect such as the wallpaper update failed. Check the wallpaper separately. |
| No confirmation | Check the device connection and installed Dot version. Inspect the current layout before retrying. |

For details, run `adb logcat -d -s DotConfig DotLayout`. To reapply a reviewed snapshot, run `./scripts/push_config.sh .local/before.json`. This restores the settings represented in that file. It cannot restore deleted apps, unavailable shortcuts or previous wallpaper images.
