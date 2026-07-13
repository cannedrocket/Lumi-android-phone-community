# Development Guide

This guide describes the working conventions for contributors.

## Project Shape

The repository is a single Android application module:

```text
.
+-- app/
|   +-- src/main/java/com/lumi/app/
|   +-- src/main/cpp/
|   +-- src/main/jniLibs/
|   +-- src/test/
+-- build.gradle.kts
+-- settings.gradle.kts
+-- gradle.properties
```

Keep changes scoped to the layer that owns the behavior.

## Layering Rules

- Compose screens render state and send user events.
- ViewModels coordinate UI state and call repositories.
- Repositories aggregate server calls, local Android services, and small
  feature-specific transformations.
- API wrappers know tRPC procedure names and REST endpoint shapes.
- DTOs mirror the public LUMI Community server contract.
- Core services own cross-cutting runtime state such as auth, server URL,
  discovery, connection probing, preferences, and dependency injection.

Avoid moving HTTP details into screens. Avoid putting UI state in API wrappers.

## Naming And Structure

- Feature UI lives under `presentation/<feature>/`.
- Feature repository classes live under `data/repository/`.
- Server DTOs live under `data/remote/dto/`.
- tRPC and REST wrappers live under `data/remote/api/`.
- Shared UI components live under `presentation/common/`.
- Theme and icon helpers live under `presentation/theme/`.
- Native playback code lives under `player/` and `app/src/main/cpp/`.

## Local Validation

Default validation:

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
git diff --check
```

Native or packaging validation:

```bash
./gradlew :app:assembleDebug
```

Run `assembleDebug` when touching:

- `app/src/main/cpp/`
- `app/src/main/jniLibs/`
- Gradle or manifest files
- playback engine code
- resources that affect packaging

## Unit Tests

Current unit-test coverage includes:

- auth interceptor behavior
- connection strategy behavior
- subtitle API behavior
- DTO serialization
- search preset repository behavior
- app root startup state
- QR login parsing
- skin runtime behavior
- playback URL construction

Add focused tests when changing server contract parsing, token behavior,
repository URL builders, startup routing, or skin-runtime parsing.

## Appium And Accessibility Hooks

Several screens expose stable `contentDescription` values for Appium and other
UI automation. When changing login, server config, player, or Live TV controls,
preserve existing stable hooks or update tests in the same change.

## Internationalization

User-visible strings should prefer Android resources when practical. English is
the default resource language. `app/src/main/res/values-zh-rCN` contains Chinese
localization and is intentionally allowed to contain Chinese text.

Code comments, test descriptions, logs, README files, and docs should be in
English.

## Security And Privacy Review

Before publishing or accepting a contribution, check for:

- real server URLs or private LAN addresses
- local filesystem paths
- usernames, passwords, tokens, API keys, seeds, and signing files
- Portal-only, licensing-only, or hosted relay behavior
- machine-specific Gradle files such as `local.properties`

Debug defaults may be passed through Gradle properties, but they should never be
committed with real values.

## Native Dependencies

The FFmpeg headers and shared libraries are part of the Android playback
runtime. Treat them as third-party/native assets:

- keep ABI directories aligned with Gradle `abiFilters`
- validate with `:app:assembleDebug`
- update `NOTICE` when dependency obligations change
- do not add native build intermediates to source control

## Review Checklist

Before opening a pull request:

1. The app builds with `:app:compileDebugKotlin`.
2. Unit tests pass with `:app:testDebugUnitTest`.
3. `:app:assembleDebug` passes when packaging or native code changed.
4. Documentation is updated when behavior or setup changes.
5. No private infrastructure, real credentials, local paths, or generated build
   outputs are included.
6. The change keeps server/web/Portal responsibilities out of this Android
   client repository.
