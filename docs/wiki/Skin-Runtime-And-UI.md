# Skin Runtime And UI

The Android client can render native Compose surfaces and selected
server-provided skin surfaces.

## Startup

`MainActivity` creates `SkinBundleStore`, loads a default bundle, then attempts
to refresh the bundle from the server with the current app version.

```text
MainActivity
  -> SkinBundleStore.loadOrDefault()
  -> SkinBundleStore.refreshOrDefault(trpcClient, appVersion)
  -> CompositionLocalProvider(LocalLumiSkin)
  -> LumiTheme(tokens = skinBundle.tokens)
```

## Native Fallback

Skin support should be additive. When a skin surface is unavailable or not
enabled, the app should fall back to native Compose UI.

Examples:

- Home can use `HomeSkinSurface` when enabled.
- Feature surfaces such as search can use `FeatureSkinSurface` when enabled.
- Native screens remain the baseline behavior.

## Module Map

| File | Purpose |
| --- | --- |
| `presentation/skin/SkinBundleStore.kt` | Loads and refreshes skin bundles. |
| `presentation/skin/LocalLumiSkin.kt` | Composition local for active skin state. |
| `presentation/skin/SkinTokens.kt` | Token model used by Android theme rendering. |
| `presentation/skin/SkinTokenMapper.kt` | Maps server tokens into Android UI tokens. |
| `presentation/skin/FeatureSkinSurface.kt` | Renders enabled feature surfaces. |
| `presentation/home/HomeSkinSurface.kt` | Skin-rendered home surface. |

## Testing

Skin runtime tests and fixtures live under:

```text
app/src/test/java/com/lumi/app/presentation/skin/
app/src/test/resources/skin-contract/
```

Update fixtures when the server skin contract changes.

## Design Principle

The community Android app should remain usable without a custom skin bundle.
Skin rendering can customize layout and presentation, but it should not become
the only route to core workflows such as login, server setup, playback, or
downloads.
