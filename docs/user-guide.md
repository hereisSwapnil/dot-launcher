# Using Dot

Install Dot and choose it under Android's **Default home app** setting. Open Dot settings by holding empty space on Home and tapping the gear in the page overview. Dot can offer setup for optional capabilities as you enable them.

## Home, pages and drawer

| Action | How it works |
| --- | --- |
| Find an app | Swipe up with the default binding and type the original name or a custom label. Search tolerates typos. Android profiles may supply separate results for the same app. The keyboard's **Go** opens the highlighted first match. An empty query or no match leaves the drawer open. |
| Launch a published shortcut | The first search result can show up to two shortcuts after loading. Eligible shortcuts can also be added to the dock. Availability depends on the app, its Android profile and Dot's launcher access. |
| Edit an app | Hold and release without dragging. Depending on the surface, the action sheet offers pinning, page selection, moving, dock placement, hiding, renaming, delays and system app actions. Android handles uninstall confirmation. |
| Reorder a list | Hold and drag a favorite, dock item or page icon. A page icon dragged to a side edge previews the adjacent page. Release to append to that page, or use **Move** to choose the destination directly. An eligible **Undo** reverses the latest edit. |
| Manage pages | Hold empty space or tap a page title to open live previews. Swipe through them and tap the centered preview or the checkmark to open it. Hold and drag a centered app page to reorder it one position at a time. Use the overview controls to add, rename or delete pages. Home stays first. |
| Put an app on several pages | Choose **Pages** from its action sheet, select the pages and tap **Save**. Back discards pending selections. Full destinations are unavailable unless the app is already there. |
| Hide or restore a drawer entry | Choose **Hide** from the drawer action sheet. In Settings, open **Hidden apps**, clear its checkmark and tap **Save**. Search within the picker preserves pending selections. |

Home supports seven text favorites and four dock items. Icon pages support up to 24 entries in up to four columns. Use [JSON configuration](configuration.md) to bind an action to a dock item's long press.

## Saved layouts

**Settings → Saved layout** switches between Personal, Work and Evening. The first visit to a layout copies the active one. Each then keeps its own favorites, pages, dock and delay settings. Appearance, gestures, hidden apps, custom labels and dock long-press mappings are shared. A Dot saved layout is independent of Android work profiles.

**Daily schedule** switches at 00:00, 09:00 and 18:00 local time when Home resumes or on minute ticks while Home is idle. Manual selection turns scheduling off. Select the intended layout before importing or exporting.

## Appearance and gestures

Settings offers theme, text size, alignment, icon treatment, wallpaper visibility, clock, AM/PM indicator, date and next alarm. **Match system wallpaper to Dot** sets both home and lock screen wallpapers to a solid color. Back up wallpaper images separately if you want to restore them later.

**Navigation → Gestures** edits pinch-in and provides a practice surface that reports recognized gestures without executing actions. The [JSON gesture catalog](configuration.md#gestures-and-actions) includes additional bindings. Horizontal navigation, item holds and canvas gestures share touch handling, so a binding may be preempted by the relevant page or item interaction.

## Wellbeing and integrations

| Feature | What to expect | Required access |
| --- | --- | --- |
| Mindful delays | Use an app's **Delay** action to enable a countdown, optionally override the default seconds, and ask for confirmation afterward. Strict countdown disables tap and Back cancellation during the countdown. Leaving Dot cancels the pending launch. Rules apply on supported launch paths through Dot, including matching app shortcuts. | No extra permission |
| Screen time | Tap the Home total for today's top apps and seven daily totals. Dot estimates foreground use from Android activity events and credits the most recently resumed app. Totals depend on the event history the device provides. | Android Usage access |
| Delivery tracking | Home shows rings for supported food and grocery delivery notifications with a recognizable ETA. Holding a ring shows its update time or lets you hide orders from that app locally. The source notification stays in Android. | Android Notification access |
| Headphones | Tap the Home button to reconnect or open the paired-device picker when needed. Hold it to choose an audio device. A connected tap is silent. Reported battery and ANC modes depend on the headset and Android. Toggle the button under **Navigation**. | Android Nearby devices for Bluetooth connection |
| Published shortcuts and profile apps | Results and shortcuts depend on the apps and profiles Android exposes to Dot. Paused or unavailable profiles can limit launch and shortcut discovery. | Default Home role for full launcher access |

For integration troubleshooting and device checks, see [Development](development.md#device-checklist).
