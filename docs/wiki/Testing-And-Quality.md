# Testing And Quality

Use this page as the quality checklist for Android client changes.

## Required Local Checks

For most changes:

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
git diff --check
```

For native, packaging, Gradle, manifest, or playback changes:

```bash
./gradlew :app:assembleDebug
```

## What The Current Unit Tests Cover

| Area | Examples |
| --- | --- |
| Core network | Auth interceptor and connection strategy behavior. |
| API wrappers | Subtitle API behavior and DTO parsing. |
| Repositories | Search preset repository and playback URL construction. |
| App root | Startup state and route decisions. |
| Auth UI support | Client login QR parsing. |
| Skin runtime | Skin contract fixtures and rendering assumptions. |

## When To Add Tests

Add tests when changing:

- tRPC procedure names or DTO shapes
- stream URL construction
- token refresh or session-expiry behavior
- app root route selection
- server discovery and connection state
- offline download state mapping
- skin contract parsing
- playback decision parameter construction

## Manual Smoke Test

After installing a debug APK:

1. Configure a server URL.
2. Sign in.
3. Open Home, Movies, TV Shows, Search, and a detail page.
4. Start playback and test pause, seek, track selection, subtitles, and quality.
5. Open Live TV if channels are configured.
6. Open Offline Downloads if the server has downloadable outputs.
7. Kill and relaunch the app to confirm saved server and auth state.

## Hygiene Checks

Before publishing:

- No generated build outputs are tracked.
- No local paths or private server names are present.
- No real credentials, tokens, API keys, signing files, or seeds are present.
- Documentation stays in English.
- Chinese localized strings remain confined to Android localization resources.
- Portal-only, relay-only, and hosted remote-access assumptions are not added.
