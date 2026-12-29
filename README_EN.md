# Rumbland 🇬🇧 English

> 🇩🇪 [Deutsche Version (README.md)](README.md) · 🇬🇧 You are reading the English version.

A small, standalone **Rumble client for Android TV** — built because the official app on a television was unbearable. (About as usable as a remote without batteries.)

![Ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)
[Support on Ko-fi](https://ko-fi.com/Habermann76)

## Why this app exists

I actually built Rumbland to watch wrestling with a good friend. In the process I discovered so much interesting stuff on Rumble that a proper client was needed — with focus navigation, follow buttons and everything a TV interface needs.

The app was created in my spare time — “vibe coding” is fun, but it costs a bit too. If Herbert and the free API keys are no longer enough, a small contribution on Ko-fi helps: for more coffee and L-theanine.

## Benefits at a glance

- ✅ **Remote-first:** D-pad/focus navigation, made for the couch, not for a touchscreen gymnast.
- ✅ **Browsing:** Live, Recommended (real videos from the category pills), categories, search with instant results, channel pages, Shorts.
- ✅ **Login, two verified ways:** username + password (Rumble hash login) and **pairing code** — enter the code at [rumble.com/pair](https://rumble.com/pair), no typing on the TV needed.
- ✅ **Follow:** visible follow button on channel pages + context menu (long-press OK), “Following” overview.
- ✅ **Player:** ExoPlayer with HLS quality selection, **adaptive quality** (line measurement at start + auto-downgrade on a weak connection), buffering indicator, geo-block auto-tunnel, **pause action bar** (channel / follow / favourite / watch later).
- ✅ **Portrait correctly:** portrait videos (Shorts, 9:16) shown in correct proportions instead of stretched — configurable.
- ✅ **Network:** proxy tunnel, OpenVPN profiles (OpenVPN app), GL.iNet Opal router control, auto mode (off/proxy/VPN/Opal).
- ✅ **Settings:** global video quality (ask / auto / 1080p–360p), buffering normal/max for weak lines, proxy choice including your own/paid entries, Opal tunnel choice.
- ✅ **Update system:** automatic check against GitHub releases at startup + button in settings — download and install directly from the app.

## What's new in 0.1.8

- **Self-update:** At startup the app automatically checks the newest GitHub release — if a new version is available, a dialog offers “Download & Install”. The APK is loaded inside the app and installed via the system installer (allow “Install unknown apps” once). The same check is available manually under Settings → “Check for update”, including an “you are up to date” message. No detour through browser or file manager anymore.

## What's new in 0.1.7

- **Global video quality:** new “Video quality” setting — “Ask every time” (previous dialog), “Auto (adaptive)” or fixed levels 1080p/720p/480p/360p as an upper limit.
- **Line measurement at startup:** in Auto mode the app measures the real connection (~400 KB through the active proxy/VPN tunnel, max 5 s) parallel to loading the video data and starts directly at the fitting level.
- **Auto-downgrade on weak lines:** if a video keeps buffering despite tunnel retries (>12 s), the player steps the bitrate ceiling down gradually and restarts the same URL — so you watch at lower quality instead of watching a loading spinner perform.

## What's new in 0.1.6

- **“Following” repaired:** followed channels could not be opened (“Video collection not found”) — the API returns bare numeric IDs there; the correct collection ID is `_c<id>`, which the parser now builds automatically.
- **Videos actually start:** `media.details` delivered only ~6 MB teaser mp4s for videos. Now the real **HLS stream** (`api=7`, 360p/720p/1080p variants) is preferred; mp4 is only a fallback.
- **Video format configurable:** portrait videos are no longer stretched to 16:9.
- **Buffering for bad lines:** “Buffering: Max — bad line” activates a large ExoPlayer buffer (90 s–4 min) — fewer stutters on weak Wi-Fi/VPN, slightly longer start time.

## Installation

Debug APK: `Rumbland.apk` in the repo root (release assets additionally). On the TV: `adb install -r Rumbland.apk`, then restart the app.

## Technology

- Pure Java Android (no Gradle), manual toolchain build (`build.ps1`: aapt2 → javac → d8 → zipalign → sign)
- `RumbleApi` — service.php client with cookie jar (`__cf_bm` handling), geo-block detection, okhttp path for auth-critical calls
- Reverse-engineering status and API details in [`AGENTS.md`](AGENTS.md)

## Ko-fi

The app is free. If you like it: **[ko-fi.com/Habermann76](https://ko-fi.com/Habermann76)** — for coffee, L-theanine and the next iteration.
