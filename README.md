<p align="center">
  <img src="assets/logo.png" alt="Dot Launcher Logo" width="480" style="border-radius: 16px;">
</p>

<h1 align="center">Dot</h1>

<p align="center">
  <strong>The first prompt-ready, ultra-minimalist Android launcher.</strong><br>
  Distraction-free home screen with instant app search, live delivery tracking, zero-tap headset handoff, and pure text/intent configuration.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square" alt="MIT License">
  <img src="https://img.shields.io/badge/Android-12.0+_(API_31+)-3DDC84.svg?style=flat-square&logo=android&logoColor=white" alt="Android 12+">
  <img src="https://img.shields.io/badge/Architecture-100%25_Native_Java-ED8B00.svg?style=flat-square" alt="Native Java">
  <img src="https://img.shields.io/badge/Privacy-100%25_On--Device-success.svg?style=flat-square" alt="100% On-Device">
  <img src="https://img.shields.io/badge/Telemetry-Zero-lightgrey.svg?style=flat-square" alt="Zero Telemetry">
</p>

---

## ✨ The Story Behind Dot

Modern smartphones are built like casino floors — notification badges, noisy feeds, infinite widget carousels, and visual dopamine traps everywhere you look.

Even existing "minimalist" launchers often lose the plot:
- **Subscription Paywalls:** Charging $30/year just to hide app icons or change a font size.
- **Heavy Frameworks:** Laggy WebViews, multi-megabyte bundle bloat, and background battery drain.
- **Tedious Configuration Menus:** 15 submenus just to pin 4 apps or configure a single custom shortcut.
- **Privacy Trade-offs:** Analytics trackers phoning home every time you open an app.

Your phone should be a quiet, razor-sharp tool — an extension of your intent. 

So I built **Dot**. It’s featherlight, blazingly fast, completely offline, and designed so that your entire setup can be configured simply through text commands and prompts.

---

## 🎯 What Dot Does

Dot strips your phone down to what actually matters: time, intent, and fast access.

- ⚪ **Ultra-Minimal Canvas:** Clean typography, monochrome icon fading, zero visual noise, and distraction-free navigation.
- ⚡ **Prompt & Config-Driven (ADB-First):** Control your pages, dock, and favorites using simple broadcast intents. Feed your desired setup to an AI prompt, run the generated ADB command, and your launcher reconfigures itself instantly.
- 🛵 **Ambient Order Tracking:** Passive live progress rings for active food and grocery deliveries (Zomato, Swiggy, Blinkit, Zepto, BigBasket) right on your home screen — without opening the apps.
- ⚡ **Zap Headset Handoff:** One tap on the Zap icon connects your paired Bluetooth headset, coordinately releasing it from nearby Macs running PodBar over local mDNS.
- 🔒 **100% On-Device & Private:** No network server, no cloud accounts, no analytics SDKs. It runs purely on local hardware APIs.

---

## 🔥 Key Features

| Feature | Description |
| :--- | :--- |
| **Instant Search** | Fast fuzzy search with smart keyboard auto-focus and alphabetical fast-scroller. |
| **Dynamic Dock** | Up to 4 essential app shortcuts or deep app actions pinned at the bottom. |
| **Delivery Tracker** | Real-time countdown ring and minutes remaining extracted cleanly from active delivery notifications. |
| **Zap Bluetooth Button** | Instant headset connect / reconnect sequence with zero navigation through system Bluetooth settings. |
| **PodBar Peer Sync** | Speaks Bonjour (`_podbar._tcp`) to signal local macOS devices to yield single-point Bluetooth audio devices. |
| **Double-Tap Lock** | Accessible, zero-friction double-tap anywhere on the canvas to sleep the display. |
| **Swipe Down Shade** | Single swipe down gesture to pull down Android notification shade without finger gymnastics. |
| **Color & Scale Modes** | Clean contrast presets (OLED True Black, Charcoal, Light Paper) and adjustable scale factors. |

---

## 📦 Quick Start & Installation

### 🛠️ Developer CLI with `just`

A [Justfile](file:///Users/hereisswapnil/Desktop/dot-launcher/Justfile) is provided for all core development and configuration tasks (matching CameraTV development conventions):

```bash
# List all commands
just

# Full deploy: build APK, install to device, push config, and start app
just deploy

# Push local JSON configuration (.local/config.json)
just push

# Set Dot Launcher as the default home app
just set-default

# Export live config from phone back to local JSON
just export

# Stream live launcher logs
just logs
```

| Recipe | Description |
| :--- | :--- |
| `just push [path]` | Push config to device and reload live (default: `.local/config.json`) |
| `just export [path]` | Export live config from device to local JSON file |
| `just set-default` | Set Dot as the default home launcher via ADB |
| `just home-settings` | Open Android's Default Home App chooser settings |
| `just deploy` | Full deploy: build, install, push config, and start app |
| `just build` | Build debug APK (`./gradlew assembleDebug`) |
| `just install` | Install APK with runtime permissions auto-granted (`-g`) |
| `just start` | Launch Dot Launcher |
| `just stop` | Force-stop Dot Launcher |
| `just restart` | Restart Dot Launcher |
| `just logs` | Stream live launcher logs (`DotLayout`, `DotHeadset`, `DotUsage`) |
| `just grant-perms` | Grant permissions and configure Accessibility Service |
| `just devices` | List connected ADB devices |
| `just connect <ip>` | Connect to device via ADB over Wi-Fi |
| `just clean` | Clean Gradle build artifacts and cache |

---

### Manual Setup via ADB
Connect your phone with **USB Debugging** enabled:

```bash
git clone https://github.com/hereisSwapnil/dot.git
cd dot

# Build debug APK and install
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 2. Set Dot as Default Home
When prompted, select **Dot** as your default home app (or enable it in **Settings → Apps → Default Apps → Home app**).

### 3. Grant Optional Capabilities
- **Double-Tap Lock & Swipe Down:** Settings → Accessibility → Installed Apps → Turn on **"Dot: double-tap lock"**.
- **Delivery Tracker Ring:** Settings → Special App Access → Notification Access → Enable for **"Dot: delivery tracking"**.

---

## 🤖 AI Prompt & Config-Driven Control

Dot features a dedicated internal broadcast receiver (`AdbReceiver`) designed to let scripts and LLMs personalize your home screen with zero manual dragging:

### Configure Home Favorites
```bash
adb shell am broadcast \
  -n app.hereisswapnil.dot/.AdbReceiver \
  -a app.hereisswapnil.dot.SET_HOME \
  --es apps "com.whatsapp,com.spotify.music,com.google.android.apps.photos"
```

### Configure Dock Shortcuts
```bash
adb shell am broadcast \
  -n app.hereisswapnil.dot/.AdbReceiver \
  -a app.hereisswapnil.dot.SET_DOCK \
  --es apps "com.google.android.dialer,com.google.android.apps.messaging,com.android.chrome"
```

### Query Installed App Shortcuts
```bash
adb shell am broadcast \
  -n app.hereisswapnil.dot/.AdbReceiver \
  -a app.hereisswapnil.dot.LIST_SHORTCUTS
```

> **Prompting Example:** You can ask any LLM: *"Here is my list of installed apps. Generate an ADB command for Dot launcher to set my dock to Phone, Messages, and Browser, and my home favorites to Kindle and Notion."*

---

## 🏗️ Architecture

```
[ Ambient Sensors / mDNS / Notifications ]
                   │
                   ▼
       ┌────────────────────────┐
       │     Dot System Core     │
       ├────────────────────────┤
       │ • LockService (A11y)   │ ──► Double-Tap Lock & Swipe Down
       │ • Orders (Listener)    │ ──► Live Delivery Minutes & Ring
       │ • Audio & Headset      │ ──► Bluetooth RFCOMM / Auto-Connect
       │ • Peers (Bonjour/NSD)  │ ──► PodBar macOS Headset Release
       │ • AdbReceiver          │ ──► Prompt/Intent Hot-Reconfiguration
       └───────────┬────────────┘
                   │
                   ▼
        [ Minimal Home View Canvas ]
  ┌─────────────────────────────────────────┐
  │  [⚡ Zap]                      10:45 AM  │
  │                                         │
  │  WhatsApp                               │
  │  Spotify                                │
  │  Notion                                 │
  │                                         │
  │  🛵 Blinkit • 8 mins [━━━━━●───]       │
  │                                         │
  │  [ 📞 ]     [ 💬 ]     [ 🌐 ]     [ ⚙️ ] │
  └─────────────────────────────────────────┘
```

---

## 🎮 Gestures & Navigation

- **Tap App Name:** Open application.
- **Long-Press App:** Open app options (Pin to Home, Dock, Hide, or App Info).
- **Swipe Up:** Open the full alphabetical app drawer.
- **Swipe Down:** Pull down the notification shade.
- **Double Tap (Empty Space):** Lock and turn off screen.
- **Tap Zap Icon (`⚡`):** Connect / handoff primary Bluetooth headphones.

---

## 📜 License

Distributed under the **MIT License**.

---

<p align="center">
  Crafted with care by <strong><a href="https://github.com/hereisSwapnil">Swapnil</a></strong>
</p>
