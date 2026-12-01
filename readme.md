# Now Playing — Samsung One UI 9 Edition

[![Latest Release](https://img.shields.io/github/v/release/Nessuno6/AmbientMusicMod?label=Release&color=3E91FF)](https://github.com/Nessuno6/AmbientMusicMod/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

A modernized, **Samsung One UI 9** & **Android 17 (API 37)** fork of Ambient Music Mod that brings Google Pixel's offline **Now Playing** music recognition to Samsung Galaxy and Android devices — redesigned from the ground up in Jetpack Compose with native One UI 9 widgets, real-time wallpaper blur, Samsung Now Bar live notifications, Modes & Routines actions, and automatic album artwork.

---

## Features

### Native Samsung One UI 9 Experience
- **Full Jetpack Compose Redesign**: Built strictly with One UI 9 design tokens (neutral light `#F3F3F5`/`#FCFCFF` & true-black dark `#010102`/`#17171A`, `#3E91FF`/`#5FA4FF` accent, 26dp flat card groups, floating glass bottom navigation pill, One UI recoil press feedback, and a redesigned One UI 9 squircle app icon).
- **Automatic Song Artwork**: Displays rounded album covers in the Hub, Song History, and Home Screen widgets automatically via Spotify oEmbed & iTunes Search API (cached in memory + disk, zero sign-in required).
- **Samsung Now Bar (Optional)**: Toggle **Settings → Lock screen → Show song in Now Bar** to promote the recognised track into One UI 9's Lock Screen / AOD Now Bar using Android 16/17 Live Updates (`POST_PROMOTED_NOTIFICATIONS` + `setRequestPromotedOngoing`).
- **Unified Single Notification**: One clean notification per recognised track that opens directly to the **Song History** tab on tap, with a quick **Spotify** action.

### Lock Screen & Home Screen Widgets
- **Native Samsung Lock Screen Widgets (`1×1`, `2×1`, `3×1`, `4×1`)**: Registered with `samsung.appwidget.monotone.info` so they appear directly in Samsung's native Lock Screen widget picker (not just LockStar). Tapping silently starts background recognition with a live animated audio waveform and only opens the app when a song is already identified.
- **Responsive Home Screen Widgets (`1×1` through `4×2`+)**: Starter presets for `1×1`, `2×1`, `3×1`, `4×1`, `1×2`, `2×2`, and `4×2` — all freely resizable across grid sizes with:
  - **Real-Time One UI Wallpaper Blur** (`RemoteViews.semSetBlurInfo` + `SemBlurInfo.Builder`)
  - **Show album art in widget** toggle (Settings → Home screen widget)
  - **No widget background** toggle for transparent text over your wallpaper
  - Built-in **Turn On / Turn Off** power button synced with the Quick Settings tile

### Automation, Controls & Updates
- **Samsung Modes & Routines Integration**: Headless app actions exported as static shortcuts (**Turn on Now Playing**, **Turn off Now Playing**, **Toggle Now Playing**, **Recognise**) — available in **Modes and Routines → Then → Apps → Open an app or do an app action → Now Playing**.
- **Quick Settings Tile**: Synced Quick Panel toggle to turn Now Playing on or off from anywhere.
- **Auto-open in Spotify**: Optional toggle to launch newly identified tracks directly in Spotify.
- **In-App GitHub Updater**: Check for new releases, download APKs with progress, and install directly from **Settings → About → Update from GitHub**.

### Android 14–17 & AOD Reliability
- **Shizuku 14+ & Root Compatibility**: Fixed `IllegalStateException: Not an attached client` crashes, added binder-dead auto-recovery, `ShellProxyService` lazy reconnect, and dynamic `AudioRecordCompat` reflection for Android 14–17.
- **AOD / Doze-Proof Background Listening**: Uses `PendingIntent`-backed `setExactAndAllowWhileIdle` alarms + 15-second capped partial `WakeLock` so recognition keeps running on Always-On Display.
- **Fast Recognition Intervals**: Supports **10s**, **15s** (default, 0s buffer), **30s**, **1m**, **2m**, **3m**, and **5m** intervals, plus optional Adaptive Period and Bedtime Mode.
- **Multi-Country Offline Catalogs**: Primary country + up to 2 extra country databases stored on-device for 100% offline matching, with Google Song Search fallback for On Demand.

---

## Requirements: Shizuku vs Root

**Root is NOT required** for core Now Playing recognition — **Shizuku** (started via Wireless Debugging) is enough.

| Feature | Shizuku (No Root) | Root (Shizuku as `uid 0` / KernelSU / Magisk) |
|---|:---:|:---:|
| Offline background & AOD song recognition | Yes | Yes |
| Song History, Album Art & Spotify Auto-Open | Yes | Yes |
| Lock Screen (`1×1`–`4×1`) & Home Screen (`1×1`–`4×2`+) Widgets | Yes | Yes |
| Notifications, Now Bar, Quick Tile & Modes & Routines | Yes | Yes |
| Lock Screen Overlay (Accessibility) | Yes | Yes |
| On Demand fallback (Google Song Search) | Yes | Yes |
| Native Lock Screen Owner Info | — | Yes |
| Auto-restart Shizuku without Wireless Debugging | — | Yes |

---

## How It Works

1. **Scheduler (`AmbientMusicModForegroundService` + `AlarmTimeout`)**: Runs a `specialUse` foreground service that wakes reliably on exact Doze/AOD-exempt alarms (every 15s by default) and holds a short 15s `WakeLock` while listening.
2. **Privileged Audio Capture (`ShizukuService` + `AudioRecordCompat`)**: Captures an ~8-second audio clip in the background via Shizuku/Root without requiring the app to be in the foreground.
3. **Offline Fingerprinting (`PixelAmbientMusic` companion)**: Matches the clip locally using Google's on-device NNFP engine against your downloaded country song databases (no internet required for recognition).
4. **UI & System Outputs**: Updates Song History, fetches/caches album artwork, updates all Lock Screen & Home Screen widgets, posts a unified History notification (or Now Bar live pill), and optionally opens the track in Spotify.

---

## Installation

1. Install and start **[Shizuku](https://shizuku.rikka.app/)** (via Wireless Debugging or Root).
2. Download the latest APK from the **[Releases page](https://github.com/Nessuno6/AmbientMusicMod/releases/latest)** and install it.
3. Grant Shizuku, Notification, and Unrestricted Battery permissions.
4. *(Samsung One UI)* For the optional **Now Bar** pill, enable **Settings → Lock screen → Show song in Now Bar** in the app and allow Now Playing under **Phone Settings → Lock screen and AOD → Now bar → Live notifications**.
5. *(Recommended)* Disable notifications for the companion `PixelAmbientMusic` package so only this app posts song notifications.

---

## Building from Source

> **Note:** Both this app (`com.kieronquinn.app.ambientmusicmod`) and the companion `PixelAmbientMusic` APK (`com.kieronquinn.app.pixelambientmusic`) must be signed with the **same keystore** so the signature-level `ACCESS_SERVICE` permission is granted.

1. Clone the repository:
   ```bash
   git clone https://github.com/Nessuno6/AmbientMusicMod.git
   ```
2. Ensure **JDK 21** and Android SDK (API 36 platform) are installed.
3. Create `local.properties` in the project root:
   ```properties
   sdk.dir=<path to your Android SDK>
   storeFile=<path to your keystore>
   keyAlias=<keystore alias>
   storePassword=<keystore password>
   keyPassword=<key password>
   ```
4. Build the release APK:
   ```bash
   ./gradlew :app:assembleRelease --no-daemon
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`

---

## Licence & Credits

- **Licence:** Distributed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE). All fork modifications by IlDea ([github.com/Nessuno6](https://github.com/Nessuno6)) are open under the same licence.
- **Upstream:** Forked from [KieronQuinn/AmbientMusicMod](https://github.com/KieronQuinn/AmbientMusicMod) and [KieronQuinn/NowPlaying](https://github.com/KieronQuinn/NowPlaying).
- **Third-Party Libraries & Assets:**
  - Local copy of [google/private-compute-services](https://github.com/google/private-compute-services) ([Apache 2.0](https://github.com/google/private-compute-services/blob/master/LICENSE)).
  - One UI icons via [thatjoshguy67/oneui-icons](https://github.com/thatjoshguy67/oneui-icons).
