<div align="center">
  <img src="assets/logo.png" alt="Dot Launcher" width="240" />

  **An AI-first, distraction-free Android launcher.**

  Built native in Java with zero bloat—designed so AI agents can set up your home screen, configs, gestures, and features from a single file.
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
- **Instant headset controls** — Quick-connect paired Bluetooth headphones with Zap and switch ANC/Ambient modes inline
- **Effortless gestures** — Double-tap to lock, swipe down for notifications, and swipe across custom icon pages

## Config & setup

Everything in Dot is driven by a human-readable JSON file—see [config.example.json](config.example.json) for a full sample setup covering themes, gestures, mindful delays, dock shortcuts, and pages.

Built-in presets and device definitions live in:
- [presets.json](app/src/main/assets/presets.json) — themes, font sizes, alignments, and clock/date formats
- [gestures.json](app/src/main/assets/gestures.json) — available canvas gestures and default actions
- [headsets.json](app/src/main/assets/headsets.json) — supported Bluetooth ANC profiles
- [delivery_apps.json](app/src/main/assets/delivery_apps.json) — supported delivery tracking apps

To build, install, or push a config to your device with one command, see [Justfile](Justfile) (`just deploy`, `just push`, `just export`).

---

<div align="center">
  Made by <a href="https://github.com/hereisSwapnil">hereisSwapnil</a> · Built for focus
</div>
