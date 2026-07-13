# Architecture

LUMI Android Community is a native Android client for the LUMI Community server.
It is not a standalone media server. It does not scan media, scrape metadata, or
transcode files locally. Instead, it renders the server's library, playback,
Live TV, DVR, subtitle, conversion, search, and skin contracts.

## System Context

```mermaid
flowchart LR
  Device["Android phone or tablet"] --> App["LUMI Android Community"]
  App --> Health["/health"]
  App --> TRPC["/trpc"]
  App --> REST["REST streaming and image endpoints"]
  App --> WS["/ws"]
  TRPC --> Server["LUMI Community server"]
  REST --> Server
  WS --> Server
  Server --> Media["Media libraries and storage"]
  Server --> Runtime["FFmpeg, FFprobe, MKVToolNix, DVR, subtitle, and plugin runtime"]
```

The Android app owns:

- UI rendering and navigation.
- Local login state and token storage.
- Client capability detection.
- Playback engine selection and playback controls.
- Offline file download tracking through Android APIs.
- Local image cache and skin-bundle cache.

The server owns:

- Media library scanning and metadata.
- User accounts and access control.
- Stream tokens and playback decisions.
- Transcoding, remuxing, subtitle extraction, DVR, and conversion jobs.
- Plugin execution and provider integration.

## Application Layers

```text
MainActivity and LumiApp
  -> Compose screens and navigation
  -> ViewModels
  -> Repositories
  -> API wrappers
  -> TrpcClient, REST URL builders, OkHttp
  -> LUMI Community server
```

| Layer | Main paths | Responsibility |
| --- | --- | --- |
| Android entrypoints | `MainActivity.kt`, `LumiApp.kt` | Hilt setup, skin loading, Compose content, notification permission, global image loader. |
| Presentation | `presentation/` | Compose screens, route graph, ViewModels, UI state, navigation, skin surfaces, theme. |
| Data repositories | `data/repository/` | Feature-oriented operations for ViewModels. Repositories aggregate API calls and local Android services. |
| API wrappers | `data/remote/api/` | Typed wrappers around tRPC procedures and REST endpoint URL construction. |
| DTOs | `data/remote/dto/` | Kotlin serialization models aligned with the server contract. |
| Core | `core/` | `ApiConfig`, `AuthInterceptor`, `ConnectionStrategy`, server discovery, preferences, utilities, DI. |
| Player | `player/` | Media3 integration, native FFmpeg engine, audio/video capability detection. |
| Native | `app/src/main/cpp`, `app/src/main/jniLibs` | JNI bridge, FFmpeg headers, and prebuilt shared libraries. |

## Startup Flow

```mermaid
sequenceDiagram
  participant Activity as MainActivity
  participant Skin as SkinBundleStore
  participant Root as AppRootViewModel
  participant Prefs as UserPreferences
  participant Conn as ConnectionStrategy
  participant Server as LUMI Server

  Activity->>Skin: loadOrDefault()
  Activity->>Skin: refreshOrDefault(trpcClient, appVersion)
  Activity->>Root: create ViewModel through Hilt
  Root->>Prefs: read saved server URL and login state
  Root->>Conn: probe saved server URL when present
  Conn->>Server: GET /health
  Root->>Activity: choose ServerConfig, Login, or Home start route
```

Startup chooses one of three main routes:

- `server_config` when there is no usable server URL.
- `login` when a server exists but the user is not authenticated.
- `home` when the user is logged in.

## Connection Design

The community Android client supports direct server connection. It does not ship
a hosted relay or Portal tunnel.

Connection components:

- `ApiConfig` stores the normalized server base URL and derives `/trpc`,
  `/stream`, image, and WebSocket URLs.
- `ConnectionStrategy` probes `<server-url>/health`, stores direct or
  disconnected state, and monitors reachability.
- `ServerDiscoveryService` discovers local servers advertised as
  `_lumi-server._tcp.` through Android NSD.
- `AuthInterceptor` injects bearer tokens and handles session expiry.

## Data Flow

```mermaid
sequenceDiagram
  participant Screen as Compose Screen
  participant VM as ViewModel
  participant Repo as Repository
  participant API as API Wrapper
  participant TRPC as TrpcClient
  participant Server as LUMI Server

  Screen->>VM: user action
  VM->>Repo: feature operation
  Repo->>API: typed method
  API->>TRPC: query or mutate
  TRPC->>Server: HTTP request
  Server-->>TRPC: JSON result
  TRPC-->>API: JsonElement
  API-->>Repo: DTO
  Repo-->>VM: domain state
  VM-->>Screen: StateFlow update
```

The app keeps business logic in ViewModels and repositories. Compose screens
should remain mostly declarative and driven by state.

## Playback Design

Playback is server-authoritative:

1. The client selects a media item and file.
2. The client asks the server for stream token, file info, tracks, quality menu,
   and playback decision.
3. The Android client reports audio/video capabilities where needed.
4. The server decides direct, remux, HLS, or transcode behavior.
5. The app builds stream URLs with the token and selected options.
6. Media3 or the FFmpeg-backed path plays the stream.
7. Progress, selected tracks, and playback speed are synced back to the server.

## Offline Download Design

Offline downloads are app-managed downloads of server-prepared assets. The
server prepares conversion, DVR, or downloadable files; the Android client uses
Android `DownloadManager` to download them into app-specific external storage:

```text
<external app files>/Downloads/LUMI Downloads
```

The app records download ids and file paths in private shared preferences so it
can display queued, downloading, paused, completed, and failed states.

## Skin Runtime Design

The app loads a default skin bundle, then asks the server for an updated bundle
using the app version. `LocalLumiSkin` provides the active bundle to Compose.
Selected home and feature surfaces can render from server-provided skin
definitions; unsupported or unavailable surfaces fall back to native Compose UI.

## Native Binary Boundary

The repository includes the Android FFmpeg headers and prebuilt shared
libraries required by the JNI bridge. It does not include native build scripts
or intermediate FFmpeg build directories. Native binary updates must be reviewed
for ABI compatibility, JNI compatibility, and third-party license obligations.
