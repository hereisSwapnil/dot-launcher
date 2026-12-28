# Roadmap

## Protect saved layouts

- Verify restore on a disposable device with personal and work copies of the same app, inactive layouts, unavailable shortcuts and a paused profile. Check after restart and test failed writes and unavailable storage.
- Surface explicit profile mappings for transfers between devices. Show app names and line-by-line differences in previews and protect entries whose identity cannot be resolved.
- Make page creation and move a single undoable operation. Add undo for page deletion and invalidate stale undo when layouts change.

## Navigation and accessibility

- Preview an insertion slot for cross-page drops and allow continuous page reordering across several positions. Retain labeled one-step actions.
- Verify large text, landscape, full pages, 48 dp touch targets, TalkBack, disabled animations and both Android navigation modes on API 31 and a recent device.
- Keep favorite placement stable as delivery rings, alarms and headset controls appear. Test rapid drawer reopening and cancelled gestures. Measure frame time and search latency with at least 300 installed apps.
- Explore an appearance preview and finer icon controls.

## Optional controls

- Explore editable layout times and weekdays. Test time zone changes, midnight, manual overrides and interrupted gestures.
- Verify per-app delays on paused work profiles, every supported launch route, strict mode and system Home. Consider a local count of deliberate cancellations.
- Check overnight and split-screen usage before adding usage exclusions. Verify stale ETAs with synthetic notifications and headset actions with paired hardware.

## Retired surfaces

Keep lock and accessibility-service instructions out of current guides. Dot uses the Android system path for screen locking. Old local drafts may mention PodBar and peer sync. The current manifest and audio implementation have no companion sync surface to configure. See [maintenance history](maintenance-history.md).
