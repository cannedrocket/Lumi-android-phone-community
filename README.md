# LUMI Android Community

LUMI Android Community is the open-source Android phone and tablet client for a
self-hosted LUMI Community server. It is a native Jetpack Compose application
for browsing media libraries, watching movies and TV shows, playing Live TV,
managing DVR and offline downloads, signing in with password, PIN, or QR code,
and rendering server-provided skin bundles.

This repository contains the Android client only. It does not contain the LUMI
server, Web UI, Portal source code, hosted relay access, licensing flows, or a
hosted remote-access tunnel.

## What This Repository Contains

| Area | Paths | Purpose |
| --- | --- | --- |
| Android app | `app/` | Single Android application module for phones and tablets. |
| Compose UI | `app/src/main/java/com/lumi/app/presentation/` | Screens, navigation, player controls, Live TV UI, downloads, search, and theme. |
| Data layer | `app/src/main/java/com/lumi/app/data/` | Repository classes plus tRPC and REST API wrappers. |
| Core runtime | `app/src/main/java/com/lumi/app/core/` | Networking, authentication, server discovery, preferences, logging, and dependency injection. |
| Playback runtime | `app/src/main/java/com/lumi/app/player/` | Media3, capability detection, and FFmpeg-backed playback helpers. |
| Native bridge | `app/src/main/cpp/` | JNI bridge and bundled FFmpeg headers used by the Android app. |
| Native binaries | `app/src/main/jniLibs/` | Prebuilt shared libraries for `arm64-v8a`, `armeabi-v7a`, and `x86_64`. |
| Tests | `app/src/test/` | Unit tests for networking, DTOs, repositories, app root state, QR parsing, playback URLs, and skin runtime. |
| Documentation | `docs/` | Architecture, quick start, development guide, and GitHub Wiki source pages. |

## Feature Overview

- Server connection by manual URL or Android NSD discovery.
- Password login, registration, client PIN login, and QR login.
- Movie, TV show, anime, collection, favorite, playlist, search, and person
  browsing.
- Media3-based playback with server-authoritative playback decisions, stream
  tokens, HLS/direct stream URLs, track selection, subtitles, quality options,
  progress sync, playback speed, extras, trailers, and Up Next.
- Live TV channel browsing and playback, with DVR and schedule surfaces exposed
  when the connected server supports them.
- Offline download management through Android `DownloadManager`.
- Server-provided skin runtime for selected home and feature surfaces.
- Localized Android resources, including the Chinese `values-zh-rCN` resource
  directory.

## Architecture Overview

```mermaid
flowchart TB
  User["Android user"] --> Compose["Jetpack Compose UI"]
  Compose --> VM["ViewModels"]
  VM --> Repositories["Repositories"]
  Repositories --> ApiWrappers["tRPC and REST API wrappers"]
  ApiWrappers --> Network["OkHttp, AuthInterceptor, ApiConfig"]
  Network --> Server["LUMI Community server"]
  VM --> Player["Media3 and FFmpeg player runtime"]
  Player --> Server
  Compose --> Skin["Skin runtime"]
  Skin --> Server
  VM --> Downloads["Android DownloadManager"]
```

The app follows a simple client-side layering model:

```text
Activity and Compose screens
  -> ViewModels
  -> Repositories
  -> API wrappers
  -> OkHttp / tRPC / REST
  -> LUMI Community server
```

Read the detailed architecture guide in `docs/ARCHITECTURE.md`.

## Requirements

- JDK 17.
- Android SDK 35.
- Android NDK `26.3.11579264`.
- CMake `3.22.1`.
- Android Studio or command-line Android Gradle tooling.
- A running LUMI Community server reachable from the Android device or emulator.

The Gradle project uses Android Gradle Plugin `8.7.3`, Kotlin `2.1.0`, Jetpack
Compose, Hilt, OkHttp, Kotlin serialization, Media3, Coil, DataStore, Room,
CameraX, ML Kit barcode scanning, and AndroidX MediaRouter.

## Quick Start

Clone and build:

```bash
git clone <repo-url> Lumi-android-community
cd Lumi-android-community
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
```

Create a debug APK:

```bash
./gradlew :app:assembleDebug
```

Install it on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On first launch, choose a discovered LUMI server or open the advanced login flow
and enter the server URL manually.

## Debug Defaults

The app does not ship with a default server URL, username, or password. For a
local debug build, you can pass temporary Gradle properties:

```bash
./gradlew :app:assembleDebug \
  -PDEBUG_SERVER_URL=http://your-server:3000 \
  -PDEBUG_USERNAME=your-username \
  -PDEBUG_PASSWORD=your-password
```

These values are compiled into debug builds only. Do not commit local
credentials, signing material, or machine-specific Gradle property files.

## Native Playback Binaries

This community repository includes the FFmpeg headers and Android prebuilt
shared libraries used by the JNI bridge. It intentionally does not include
FFmpeg build scripts or intermediate build products. Replace the bundled native
files only with builds that match the JNI bridge, target ABIs, and your own
license obligations.

## Documentation

Start here:

- `docs/README.md` for the documentation map.
- `docs/QUICK_START.md` for the first-run guide.
- `docs/ARCHITECTURE.md` for the system and application architecture.
- `docs/DEVELOPMENT.md` for contribution, testing, and coding guidance.
- `docs/wiki/` for GitHub Wiki source pages.

The wiki source includes `docs/wiki/Home.md` and `docs/wiki/_Sidebar.md`, plus
topic pages for architecture, modules, networking, playback, Live TV, offline
downloads, skin runtime, testing, troubleshooting, and glossary terms.

## Common Commands

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
./gradlew :app:assembleDebug
git diff --check
```

When native playback code changes, run `:app:assembleDebug` so CMake, JNI, and
the bundled native libraries are validated, not only Kotlin compilation.

## Release Builds

This repository does not include Android signing keys. Configure release signing
outside source control before producing release APKs or app bundles.

## Community Boundary

Community contributions should keep the Android client aligned with the public
LUMI Community server API. Do not add private infrastructure, local machine
paths, hard-coded credentials, Portal-only flows, paid-plan checks, hosted relay
behavior, or assumptions about a specific private server.

## License

LUMI-authored Android Community code is licensed under the MIT License. See
`LICENSE`.

Third-party dependency and bundled binary notices are summarized in `NOTICE`.
