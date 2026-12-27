# Configure Dot with ADB

Use one authorized Android device with Dot installed. Run these commands from the repository root. The scripts also work without [just](Justfile).

## Save the current layout

```sh
adb devices
./scripts/export_config.sh .local/before.json
python3 -m json.tool .local/before.json
cp .local/before.json .local/config.json
```

Check that the export reflects your latest changes before editing. The export script pulls the device file without checking whether Dot regenerated it. Use a fresh backup filename if you already have a snapshot. The default export path is `.local/config.json`, which can overwrite edits.

Keep personal config files under the Git-ignored `.local/` directory. They can contain installed app names, labels and paired device names.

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
  "delayed_apps": ["com.google.android.youtube"]
}
```

- The order of `favorites` and each page’s `apps` determines the layout. Supplying a list replaces that list. Export after dragging items if you want to keep the new order in your next config.
- Search matches both “Chat” and “WhatsApp”. An exact visible name ranks ahead of an exact match on the original name. Hidden apps remain excluded.
- Use the identifiers from your export to distinguish personal and work apps. Unavailable apps can be skipped during import.
- `delay_seconds` accepts a nonnegative integer. Strict mode disables tap and Back cancellation in the countdown. Leaving Dot cancels the pending launch. Delays apply to launches through Dot, including matching dock shortcuts and app gestures.
- `match_system_wallpaper` can replace **both home and lock screen wallpapers**. Review this setting before pushing. A config export does not back up wallpaper images.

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
