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


<div align="center">
  <img src="screenshots/home.jpg" width="30%" alt="Home" />
  <img src="screenshots/detail.jpg" width="30%" alt="Detail" />
  <img src="screenshots/person.jpg" width="30%" alt="Person" />
</div>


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
