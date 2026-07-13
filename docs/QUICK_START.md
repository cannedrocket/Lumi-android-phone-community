# Quick Start

This guide gets a new contributor or self-hosted user from a fresh checkout to a
debug APK installed on a phone, tablet, or emulator.

## 1. Prepare A LUMI Server

The Android app is a client. It needs a running LUMI Community server.

Before launching the app, make sure:

1. The server is reachable from the Android device or emulator.
2. The server health endpoint responds at `<server-url>/health`.
3. The server has at least one user account, or registration is enabled.
4. The server has scanned media if you want to test browsing and playback.
5. Live TV, DVR, conversion, subtitle, and skin features are configured on the
   server if you want to test those surfaces.

For an emulator, `localhost` means the emulator itself. Use a LAN address, DNS
name, or emulator host mapping that the Android runtime can reach.

## 2. Install Tooling

Install:

- JDK 17.
- Android SDK 35.
- Android NDK `26.3.11579264`.
- CMake `3.22.1`.
- Android platform tools for `adb`.

Android Studio can install the SDK, NDK, CMake, emulator images, and platform
tools from the SDK Manager.

## 3. Clone And Build

```bash
git clone <repo-url> Lumi-android-community
cd Lumi-android-community
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
```

If Gradle cannot find the Android SDK, set `ANDROID_HOME` or create
`local.properties`:

```properties
sdk.dir=/path/to/Android/sdk
```

Do not commit `local.properties`.

## 4. Build And Install A Debug APK

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug application id has the `.debug` suffix because the debug build type
sets `applicationIdSuffix = ".debug"`.

## 5. Connect To A Server

On first launch:

1. Use discovered servers if your server advertises `_lumi-server._tcp.` on the
   same network.
2. Or open the advanced login flow and enter the server URL manually.
3. Sign in with username and password, or use PIN/QR login when the server
   exposes a client-login code.

The app stores server URL and auth tokens in Android DataStore preferences.
When a session expires, the auth interceptor clears local auth state and returns
the app to login.

## 6. Optional Debug Defaults

For local debug-only convenience:

```bash
./gradlew :app:assembleDebug \
  -PDEBUG_SERVER_URL=http://your-server:3000 \
  -PDEBUG_USERNAME=your-username \
  -PDEBUG_PASSWORD=your-password
```

These properties are read by Gradle and compiled into `BuildConfig` for debug
builds. They are not appropriate for release builds.

## 7. Recommended Validation

Run this before sending changes:

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
git diff --check
```

Run this when playback, native code, Gradle config, resources, or packaging
changes:

```bash
./gradlew :app:assembleDebug
```

## Common First-Run Issues

| Symptom | Likely cause | Fix |
| --- | --- | --- |
| The server cannot be reached. | Device cannot access the configured host. | Open `<server-url>/health` from the same device network or use a reachable LAN URL. |
| Discovery finds no server. | NSD is unavailable or the server is not advertising `_lumi-server._tcp.`. | Enter the server URL manually. |
| Login succeeds then returns to login later. | Access token expired and refresh failed. | Sign in again and verify server auth settings. |
| Playback starts but tracks or quality look wrong. | Server playback decision or file probe metadata is incomplete. | Check the server's media probe and streaming logs. |
| Offline download never starts. | Android DownloadManager cannot reach the URL or write destination. | Check network, storage permissions, and server auth. |
