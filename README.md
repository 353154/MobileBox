# MobileBox 📱

<p align="center">
  <strong>English</strong> | <a href="README_ZH.md">简体中文</a>
</p>

> A modern, high-performance streaming media mobile client built from scratch adhering to **Clean Architecture** and Unidirectional Data Flow (UDF). Powered by **Jetpack Compose** and **Material Design 3**.

---

## ✨ Key Features

### 1. 🛡️ Zero-Config by Default & BYO-Config Privacy Isolation
- **100% Clean Codebase**: The repository and default distribution contain zero hardcoded video subscription links or private API keys.
- **Flexible Configuration Options**:
  - **Compile-Time Build Injection**: Inject your personal `DEFAULT_SUB_URL` and `TMDB_TOKEN` via `local.properties` (gitignored) for private local builds;
  - **Runtime Client Customization**: Users can configure their own TMDB API Key and TVBox subscription URLs inside the Settings screen with intelligent empty-state guides and network fallback prompts.

### 2. 🎬 TMDB Media Scraping & Dynamic Poster Wall
- **Rich Media Catalog**: Curated trending movies, popular series, and now-playing collections;
- **Immersive Cast & Crew Gallery**: Fullscreen poster background walls for artists, adaptive cross-fade scrims, and personal career timelines;
- **Built-in DNS Anti-Poisoning & Fallback**: Custom direct DNS resolver and Cloudflare Worker backup proxy ensure fast scraping even under constrained network environments.

### 3. 🖼️ Golden Ratio Posters & Gyroscope 3D Parallax
- **Unified 2:3 Golden Ratio**: All movie/TV covers strictly conform to the 2:3 standard ratio, eliminating portrait distortion;
- **Hardware Gyroscope 3D Tilt**: Real-time angular velocity feedback delivers subtle depth perspective and dynamic specular sheen reflections.

### 4. 🍿 Immersive Details & In-Place Video Player
- **Shared-Element Transitions**: Seamless hero card flight transitions between screens;
- **In-Place Playback State Machine**: Immediate video playback directly within the detail sheet, automatic multi-source failover relay, and episode progress memory;
- **Intelligent Color Tuning**: Dynamically adjusts foreground text contrast (light/dark) based on poster luminance analysis.

### 5. 📺 Professional Mobile Player Core
- **Media3 (ExoPlayer) Driven**: Optimized low-latency playback pipeline for on-demand and live streaming;
- **Intuitive Touch Gestures**: Left vertical swipe for brightness, right vertical swipe for volume, horizontal swipe for precision seeking, double-tap to pause/resume;
- **Optimized Landscape Layout**: Fullscreen landscape view automatically avoids camera cutouts (`displayCutoutPadding`), featuring a dedicated thumb-friendly "Channel Guide" pill button;
- **System-Level Features**: Picture-in-Picture (PiP) window mode, background audio playback, and seamless hardware/software decoding switching.

### 6. 🕒 Watch History & Follow-Up Tracking
- **Standard 16:9 Video Thumbnails**: Replaced distorted posters in watch history with authentic 16:9 video frame captures;
- **Snug Physical Progress Bar**: Progress bar is magnetically docked directly beneath the thumbnail image;
- **Precision Resume**: Millisecond-accurate timestamp persistence and seamless synchronization with your watchlist.

### 7. 🔍 Modern Tonal Search & Source Management
- **Filled/Tonal Minimalist Design**: Borderless soft-gray search bar with high-contrast filter chips (TMDB vs. TVBox Configured Sources);
- **Multi-Warehouse Parsing**: High-performance JSON/M3U rule parsing with offline DataStore caching and instant cold starts;
- **Zero-Intrusion Dialog Management**: Eliminated all aggressive modal popups—prompts and guides appear strictly upon explicit user interaction.

---

## 🏗️ Architecture Overview

```
com.damon.mobilebox
├── data
│   ├── tmdb         # TMDB API client, smart matcher, poster cache, direct DNS
│   ├── tvbox        # TVBox parser, crawler network layer, warehouse state management
│   └── watch        # Playback settings, watch history, watchlist DataStore
├── ui
│   ├── category     # Category browsing and dual-tier filter chips
│   ├── components   # 3D poster card, custom pull-to-refresh, wallpaper ambiance, dialogs
│   ├── detail       # Immersive detail sheet, in-place player, cast & crew wall
│   ├── main         # Root Pager navigation, home scraping, live TV preview
│   ├── player       # Media3 player component, gesture HUD, landscape cutout padding
│   ├── profile      # Watch history, watchlist management, preference settings
│   ├── search       # Dual-source integrated search and source filtering
│   └── theme        # Material 3 dynamic color theming, dark/light modes, aurora glow
```

- **Presentation Layer**: 100% Jetpack Compose with Material Design 3 and Coil for async image loading;
- **Domain & Data Layer**: Kotlin Coroutines & Flow following Clean Architecture principles;
- **Dependency Injection**: Fully wired with Google Hilt.

---

## 🛠️ Build & Setup Guide

### 1. Prerequisites
- Android Studio Iguana / Ladybug or newer;
- JDK 17 (Eclipse Temurin 17 recommended);
- Android SDK 34 (Android 14) and build tools.

### 2. Injecting Local Credentials (Optional)
To bake personal configurations into your build, create or edit `local.properties` in the project root (gitignored, will never be committed):

```properties
sdk.dir=/path/to/your/android/sdk

# Default TVBox subscription URL (optional, leave blank for clean build)
DEFAULT_SUB_URL=https://your-domain.com/tvbox.json

# TMDB v4 Read Access Token (optional, leave blank for user manual setup)
TMDB_TOKEN=eyJhbGciOi...
```

### 3. Build APKs
```bash
# Build Debug APK
./gradlew assembleDebug

# Build Release APK (R8 code & resource shrinking enabled)
./gradlew assembleRelease
```

Output APK path: `app/build/outputs/apk/release/app-release.apk`.

---

## 📄 License & Disclaimer

This project is open-sourced strictly for personal mobile architecture study, Jetpack Compose UI exploration, and Android media player research. All movie metadata and streaming media are fetched from public third-party sources or configured directly by the end-user. This repository does not host or distribute any copyrighted video content.
