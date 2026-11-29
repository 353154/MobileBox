<div align="center">

# MobileBox

**A native TVBox client for phones: TMDB for discovery, your subscription for playback.**

![Build](https://img.shields.io/github/actions/workflow/status/353154/MobileBox/build.yml?label=build)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/license-TODO-lightgrey)

<a href="README_ZH.md">简体中文</a> | <strong>English</strong>

</div>

---

## Overview

TVBox subscriptions can search and play, but their UI was built for TV remotes. TMDB has clean metadata and charts, but cannot play anything.

MobileBox joins them: TMDB drives discovery and presentation, the subscription drives actual playback, and the whole interaction model is rebuilt for touch on a single Compose module.

<!-- TODO: add screenshots or a GIF of home / detail / player, ideally three side by side -->
<div align="center"><em>Screenshots placeholder — TBD</em></div>

---

## Features

- **Zero-config, clean repository** — no subscription URLs or API keys in source or release artifacts; credentials come from a local `local.properties` or from the user at runtime.
- **Immersive detail sheet with in-place playback** — shared-element poster transition, playback starts inside the detail page, automatic multi-source failover, text color adapted to poster luminance.
- **Purpose-built mobile player** — Media3 (ExoPlayer) only: brightness/volume/seek gestures, double-tap pause, picture-in-picture, background audio, frame capture, live timeshift.
- **Live TV with automatic line failover** — start-up timeout (9s), stall (12s) and player errors each advance to the next configured line, remembering the last working line per channel.
- **Watch history and tracking** — millisecond-accurate resume, history merged per title + episode, WebDAV backup with union merge.
- **Architecture enforced at build time** — 13 structural rules wired into `preBuild`, plus `allWarningsAsErrors`.

---

## Quick start

### Requirements

| Dependency | Version |
| :--- | :--- |
| JDK | 17 |
| Android SDK | 34 (Android 14) |
| Minimum runtime | Android 7.0 (API 24) |
| Gradle | Provided by the wrapper |

### Build and install

```bash
git clone https://github.com/353154/MobileBox.git
cd MobileBox
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The first launch is an empty-state guide: open Settings, add a subscription (TVBox JSON / M3U) and a TMDB API key, then the home screen fills in.

> [!TIP]
> To skip manual setup, bake the subscription URL and key into a personal build via `local.properties` — see below.

---

## Configuration

Both entries are optional. Left empty, the app stays in the zero-config guide state and ships no data.

### Compile-time (`local.properties`)

Ignored by `.gitignore`, never committed.

| Key | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `sdk.dir` | String | — | Android SDK path, written by Android Studio |
| `DEFAULT_SUB_URL` | String | empty | TVBox config fetched once on first launch when non-empty |
| `TMDB_TOKEN` | String | empty | TMDB v4 Read Access Token, compiled into `BuildConfig` |

```properties
sdk.dir=/path/to/your/android/sdk
DEFAULT_SUB_URL=https://your-domain.com/tvbox.json
TMDB_TOKEN=<your TMDB v4 read access token>
```

### Runtime (in-app Settings)

| Setting | Location | Description |
| :--- | :--- | :--- |
| Subscription | Settings → Sources | Multiple sites selectable; categories and lists follow immediately |
| TMDB credentials | Settings → Metadata | Overrides the compiled-in token; metadata scraping is off until set |

---

## Architecture

One Gradle module (`:app`), one `MainActivity`. Deliberately no multi-module split and no generic ViewModel layer — screens consume repository singletons and orchestrate their own requests.

```text
com.damon.mobilebox
├── core
│   ├── format      # the single contract for time and date parsing
│   ├── model       # shared detail / route / episode models
│   └── text        # title normalization and year extraction
├── data
│   ├── settings    # playback and TMDB region preferences (single source of truth)
│   ├── source      # cross-package orchestration: TMDB entries → playable routes
│   ├── tmdb        # TMDB queries, auth, failover and caches
│   ├── tvbox       # subscription parsing, crawler network layer, EPG
│   └── watch       # viewing stats, favorites, WebDAV sync
└── ui
    ├── navigation  # single source for route strings and typed arguments
    ├── detail      # immersive detail sheet and in-place playback
    ├── player      # Media3 layer, gestures, PiP, live route guard
    ├── main        # five-tab shell and TMDB home content
    ├── search      # dual-source search (TMDB / subscriptions)
    └── …           # category / person / profile / settings / theme / components
```

Dependencies point one way: `ui` → `data`, never back. Rule R12 enforces this at build time.

---

## Development

```bash
# architecture rules + JVM tests + build in one command
./gradlew :app:verifyArchitecture :app:testDebugUnitTest :app:assembleDebug
```

- Current baseline: 127 JVM tests, 21 instrumented tests, 13 architecture rules, zero warnings across Debug and Release.
- Read the [engineering ledger](engineering/README.md) before changing anything: current architecture, dependency direction, build constraints and per-batch verification results live there.
- Instrumented tests live in `app/src/androidTest` and require a physical device.

<details>
<summary>Four gotchas when running instrumented tests on a device</summary>

1. The screen must be awake — a sleeping device reports an empty accessibility tree and waits time out.
2. Do not assume "launch means the shell is visible": the app restores its last route, so tests wake up and press back to the shell first.
3. The home screen runs a permanent infinite animation; do not use `waitForIdle`, use fixed short waits.
4. Keep `android.injected.androidTest.leaveApksInstalledAfterRun=true` in `gradle.properties` — AGP otherwise uninstalls the APKs after the run and wipes `/data/data`, taking subscriptions and watch history with it.

</details>

<details>
<summary>FAQ</summary>

**The home screen loads, but a title says no playable source was found.**
Expected. When TMDB has an entry and your subscription has no matching stream, the app shows metadata and says so rather than inventing a URL.

**Posters sometimes fail to load.**
Crawler CDNs frequently fail the https handshake. Images are downgraded to http and retried automatically; grep logs for `MB-IMG`.

**Old history entries have no resume position.**
`positionMs` was added later; older records need one playback session before progress is written.

**Why only one playback engine?**
The engine is fixed to Media3 ExoPlayer on purpose — no settings row for something that cannot actually be switched.

</details>

---

## Contributing

- Run the verification command above before opening a PR; failing architecture rules or warnings block the merge.
- Migrate every caller and delete the old implementation within the same change — no parallel implementations.
- Changes to product semantics, persistence formats or playback fallback start as an issue marked pending confirmation.
- Commit messages follow `type(scope): summary`.

---

## License and disclaimer

<!-- TODO: pick a license (e.g. MIT) and add a LICENSE file; until then no rights are granted -->

This repository currently has **no LICENSE file**, so all rights are reserved. Add one before allowing reuse, and update both this section and the badge above.

> [!WARNING]
> Provided for personal study of Android architecture and media playback. All metadata and stream URLs come from public third-party sources or from the user's own configuration; this repository hosts and distributes no copyrighted media.
