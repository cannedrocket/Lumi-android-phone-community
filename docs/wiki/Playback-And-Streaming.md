# Playback And Streaming

Playback is a collaboration between the Android client and the LUMI Community
server. The server owns stream authorization and playback decisions; the client
owns capability reporting, player UI, local control state, and playback
execution.

## Playback Flow

```mermaid
sequenceDiagram
  participant UI as PlayerScreen
  participant VM as PlayerViewModel
  participant Repo as PlaybackRepository
  participant Server as LUMI Server
  participant Player as Media3 or FFmpeg runtime

  UI->>VM: open media item
  VM->>Repo: load media, stream info, tracks, quality menu
  Repo->>Server: tRPC queries
  Server-->>Repo: DTOs
  VM->>Repo: request stream token and playback decision
  Repo->>Server: streaming.getStreamToken and getPlaybackDecision
  Server-->>Repo: token and decision
  VM->>Player: build URL and start playback
  VM->>Server: progress and selected-track updates
```

## Server-Authoritative Decisions

The Android app asks the server for a playback decision instead of assuming that
a file can be played directly. The decision can account for:

- selected quality
- audio track
- subtitle track
- audio output mode
- client audio capabilities
- client video capabilities
- server-side probe information
- server-side transcode/remux support

## Stream URLs

`PlaybackRepository` builds tokenized URLs for:

- HLS master playlists
- direct or remux stream paths returned by the server
- subtitle VTT files

Tokens are obtained from the server and attached to the stream URL. The client
does not hard-code stream secrets.

## Tracks And Quality

The app can load:

- audio tracks
- subtitle tracks
- legacy quality options
- server-normalized quality menu options

The selected audio track, subtitle track, playback position, duration, playback
speed, and completion state can be synced back to the server through playback
progress APIs.

## Extras, Trailers, And No-Progress Playback

The player route supports flags for extra media and no-progress playback. These
are used for local extras, trailers, samples, or other media that should not
overwrite normal watch progress.

## Native FFmpeg Boundary

The app includes JNI code and bundled native libraries for FFmpeg-backed support
where needed. Native changes should be validated with:

```bash
./gradlew :app:assembleDebug
```

This validates CMake and JNI packaging in addition to Kotlin compilation.
