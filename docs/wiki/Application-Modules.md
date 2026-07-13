# Application Modules

The Android project has one Gradle module, `:app`, but the Kotlin packages are
split by responsibility.

## Core Runtime

`app/src/main/java/com/lumi/app/core`

| Component | Responsibility |
| --- | --- |
| `ApiConfig` | Stores the server base URL and derives tRPC, stream, image, and WebSocket URLs. |
| `AuthInterceptor` | Adds bearer auth, refreshes tokens, and emits session-expired events. |
| `ConnectionStrategy` | Probes `/health`, tracks direct/disconnected state, and monitors reachability. |
| `ServerDiscoveryService` | Uses Android NSD to discover `_lumi-server._tcp.` services. |
| `TrpcClient` | Sends tRPC query and mutation requests. |
| `UserPreferences` | Stores server URL, auth tokens, and user preferences in DataStore. |
| `NetworkModule` | Provides OkHttp, API config, tRPC, and API wrappers through Hilt. |
| `RepositoryModule` | Provides feature repositories through Hilt. |

## Data Layer

`app/src/main/java/com/lumi/app/data`

Repositories are feature-facing classes used by ViewModels. API wrappers are
lower-level classes that know server procedure names and endpoint shapes.

Examples:

- `AuthRepository` combines login, registration, token refresh, PIN login, and
  QR authorization.
- `MediaRepository` and `MediaLibraryRepository` load library content.
- `PlaybackRepository` combines progress, stream token, tracks, subtitles,
  quality menu, playback decision, and playback URLs.
- `LiveTvRepository` loads channels, program data, timeshift URLs, and DVR
  actions.
- `ConvertRepository` lists downloadable outputs and uses Android
  `DownloadManager`.
- `SearchPresetRepository` and `SearchRepository` support search workflows.

## Presentation Layer

`app/src/main/java/com/lumi/app/presentation`

Major feature areas:

- `auth`: login, registration, PIN login, QR scanner.
- `server`: manual server configuration and discovered server selection.
- `home`: home feed and optional skin-rendered home surface.
- `browse`: movie and TV show library lists.
- `anime`: anime-specific entrypoint when the server has an anime library.
- `detail`: movie and TV show detail surfaces.
- `player`: media playback UI and controls.
- `livetv`: Live TV list and live player.
- `schedule`: EPG schedule UI.
- `dvr`: DVR recordings and scheduled recordings.
- `offline`: conversion and DVR download UI.
- `search`: full search screen.
- `collections`, `favorites`, `playlists`, `person`, `posterwall`, `explore`,
  `agent`, and `more`: additional library and utility surfaces.
- `skin`: server-provided skin bundle runtime.
- `theme`: colors, typography, icons, and focus animation.

## Player Runtime

`app/src/main/java/com/lumi/app/player`

The player package detects device capabilities and supports playback paths used
by `PlayerViewModel` and `LivePlayerViewModel`.

Important pieces:

- `AudioCapabilityDetector` inspects Android audio output capabilities.
- `VideoCapabilityDetector` and `HardwareDecodeDetector` help decide client
  video support.
- `FFmpegNative`, `FFmpegPlayerEngine`, and related renderers bridge native
  FFmpeg behavior where needed.

## Native Runtime

Native files are kept under `app/src/main/cpp` and `app/src/main/jniLibs`.
The CMake build validates the JNI bridge during `:app:assembleDebug`.

Keep native ABI directories aligned with:

```kotlin
abiFilters += listOf("arm64-v8a", "x86_64", "armeabi-v7a")
```
