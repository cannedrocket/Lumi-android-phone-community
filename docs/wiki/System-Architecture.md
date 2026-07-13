# System Architecture

LUMI Android Community is one client inside the LUMI ecosystem.

```mermaid
flowchart TB
  Android["Android phone/tablet app"] --> Server["LUMI Community server"]
  Android --> Images["Image endpoints"]
  Android --> Streams["Stream endpoints"]
  Android --> TRPC["tRPC API"]
  Android --> WS["WebSocket API"]
  Server --> Libraries["Media libraries"]
  Server --> Jobs["Scan, metadata, conversion, DVR, subtitle jobs"]
  Server --> Runtime["Native server runtime"]
```

## Responsibility Split

| Android client owns | Server owns |
| --- | --- |
| Native phone/tablet UI | Media scanning and metadata |
| Local auth state and token storage | User accounts and auth decisions |
| Server URL selection and connection probe | Public API contracts |
| Playback controls and client capability reporting | Stream tokens and playback decisions |
| Offline download tracking through Android APIs | Conversion, DVR, and downloadable outputs |
| Skin bundle rendering | Skin bundle generation and publishing |

The Android app should not duplicate server behavior such as scanning media,
probing files, transcoding, metadata matching, or plugin execution.

## Main Data Paths

### Library Browsing

```text
Compose screen -> ViewModel -> MediaRepository -> MediaItemApi -> tRPC -> server
```

### Playback

```text
PlayerScreen -> PlayerViewModel -> PlaybackRepository
  -> StreamingApi / PlaybackApi
  -> server playback decision and stream token
  -> Media3 or FFmpeg-backed player
```

### Offline Downloads

```text
OfflineDownloadsScreen -> OfflineDownloadsViewModel -> ConvertRepository
  -> ConvertApi for downloadable items
  -> Android DownloadManager for local download
```

### Skin Runtime

```text
MainActivity -> SkinBundleStore -> TrpcClient -> server skin bundle
  -> LocalLumiSkin -> Compose surfaces
```

## Direct Connection Boundary

The community Android client connects directly to a user-provided LUMI server.
It does not include a hosted relay, Portal tunnel, paid licensing check, or
hosted remote-access flow.

Use a direct LAN URL, direct DNS name, VPN address, reverse proxy address, or
another user-managed route that the Android device can reach.
