# Getting Started

This page is for a new user or contributor who wants to build and run the
Android client.

## What You Need

- A running LUMI Community server.
- JDK 17.
- Android SDK 35.
- Android NDK `26.3.11579264`.
- CMake `3.22.1`.
- Android platform tools for `adb`.
- An Android phone, tablet, or emulator.

## Build From Source

```bash
git clone <repo-url> Lumi-android-community
cd Lumi-android-community
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
```

If your shell cannot find the Android SDK, set `ANDROID_HOME` or create an
uncommitted `local.properties` file:

```properties
sdk.dir=/path/to/Android/sdk
```

## Install A Debug Build

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## First Login

On first launch the app chooses one of these routes:

- Server configuration when no server URL is stored.
- Login when the server URL exists but no valid auth state exists.
- Home when the user is already logged in.

You can connect by:

- choosing a discovered server on the same network
- manually entering the server URL
- signing in with username and password
- using client PIN or QR login when the server exposes it

## Debug Defaults

Debug builds can receive temporary defaults:

```bash
./gradlew :app:assembleDebug \
  -PDEBUG_SERVER_URL=http://your-server:3000 \
  -PDEBUG_USERNAME=your-username \
  -PDEBUG_PASSWORD=your-password
```

These values are compiled into the debug build. Do not use real production
credentials or commit local property files.

## Next Steps

After the app launches:

1. Confirm the connection banner disappears after a successful server probe.
2. Open Home, Movies, TV Shows, or Search to confirm library data loads.
3. Open a media detail page and start playback.
4. Open Live TV if your server has channels.
5. Open Offline Downloads if your server has conversion or DVR outputs.
6. Run `:app:testDebugUnitTest` before contributing changes.
