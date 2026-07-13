# Repository Map

This page maps the repository to the app's runtime responsibilities.

## Root

| Path | Purpose |
| --- | --- |
| `README.md` | Project overview and quick entrypoint. |
| `LICENSE` | MIT license for LUMI-authored code. |
| `NOTICE` | Third-party notices and bundled native dependency notes. |
| `build.gradle.kts` | Root Gradle plugin versions. |
| `settings.gradle.kts` | Repository and module configuration. |
| `gradle.properties` | Gradle and Android defaults. |
| `docs/` | Long-form documentation and wiki source. |

## App Module

| Path | Purpose |
| --- | --- |
| `app/build.gradle.kts` | Android module config, SDK versions, dependencies, ABI filters, CMake config. |
| `app/src/main/AndroidManifest.xml` | Permissions, application class, main activity, MediaRouter receiver. |
| `app/src/main/java/com/lumi/app/MainActivity.kt` | Compose entrypoint, skin bundle load, notification permission. |
| `app/src/main/java/com/lumi/app/LumiApp.kt` | Hilt application and global Coil image loader. |

## Source Packages

| Package | Purpose |
| --- | --- |
| `core/config` | Debug defaults and Appium-only test overrides. |
| `core/di` | Hilt modules for network and repository dependencies. |
| `core/network` | API configuration, auth interceptor, tRPC client, connection probing, NSD discovery, WebSocket helpers. |
| `core/storage` | DataStore-backed user preferences and auth state. |
| `core/util` | Logging, image URLs, resources, extensions. |
| `data/remote/api` | tRPC and REST API wrappers. |
| `data/remote/dto` | Serialized DTOs matching the server contract. |
| `data/repository` | Feature repositories consumed by ViewModels. |
| `player` | Playback capabilities and native playback integration. |
| `presentation` | Compose UI, ViewModels, navigation, theme, and feature screens. |

## Native Files

| Path | Purpose |
| --- | --- |
| `app/src/main/cpp/CMakeLists.txt` | Native build entrypoint for JNI code. |
| `app/src/main/cpp/ffmpeg_jni.c` | JNI bridge for FFmpeg-backed playback helpers. |
| `app/src/main/cpp/ffmpeg-include/` | Bundled FFmpeg headers. |
| `app/src/main/jniLibs/` | Prebuilt Android shared libraries by ABI. |

## Tests

| Path | Purpose |
| --- | --- |
| `app/src/test/java/com/lumi/app/core` | Core networking and connection tests. |
| `app/src/test/java/com/lumi/app/data` | API, DTO, and repository tests. |
| `app/src/test/java/com/lumi/app/presentation` | App root, auth, and skin-runtime tests. |
| `app/src/test/java/com/lumi/app/repository` | Playback URL construction tests. |
| `app/src/test/resources/skin-contract` | Skin runtime fixture JSON. |
