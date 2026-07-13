# Troubleshooting

## Gradle Cannot Find The Android SDK

Set `ANDROID_HOME`:

```bash
export ANDROID_HOME=/path/to/Android/sdk
```

Or create an uncommitted `local.properties`:

```properties
sdk.dir=/path/to/Android/sdk
```

## NDK Or CMake Is Missing

Install NDK `26.3.11579264` and CMake `3.22.1` from Android Studio's SDK
Manager. Then rerun:

```bash
./gradlew :app:assembleDebug
```

## Device Cannot Reach The Server

Check:

- The server URL is reachable from the Android device network.
- `<server-url>/health` returns a healthy response.
- Emulator networking is not using host-only `localhost`.
- The server allows cleartext HTTP if using `http://`.
- Reverse proxy or VPN rules allow the device to reach the server.

## Discovery Finds No Server

Discovery depends on Android NSD and the server advertising:

```text
_lumi-server._tcp.
```

If discovery fails, manually enter the server URL.

## Login Returns To The Login Screen

The session may have expired or token refresh may have failed. Sign in again and
check the server auth configuration.

## Playback Fails

Check:

- The media item has a playable file on the server.
- Server probe metadata exists.
- Stream token requests succeed.
- The playback decision matches the Android client capability.
- The selected subtitle or audio track exists.
- Server streaming and transcoding logs do not show an error.

## Offline Download Fails

Check:

- The server reports a downloadable item.
- The download URL is reachable from the Android device.
- The current bearer token is valid.
- Android DownloadManager is enabled on the device.
- The app-specific external files directory is available.

## APK Builds But Native Playback Fails

Validate:

- ABI directories exist under `app/src/main/jniLibs`.
- Gradle `abiFilters` match the bundled ABIs.
- FFmpeg headers match the shared libraries and JNI bridge expectations.
- `:app:assembleDebug` succeeds after native changes.
