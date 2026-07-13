# Offline Downloads

Offline downloads let the Android client save server-prepared media files into
app-managed storage.

## Design

The Android app does not transcode or convert media locally. The server prepares
conversion outputs, DVR outputs, or downloadable files. The client lists those
items and downloads them through Android `DownloadManager`.

```mermaid
sequenceDiagram
  participant UI as OfflineDownloadsScreen
  participant VM as OfflineDownloadsViewModel
  participant Repo as ConvertRepository
  participant Server as LUMI Server
  participant DM as Android DownloadManager

  UI->>VM: open downloads
  VM->>Repo: listOfflineDownloads(kind)
  Repo->>Server: ConvertApi
  Server-->>Repo: downloadable items
  UI->>VM: download item
  VM->>Repo: enqueueDownload(url, fileName, key)
  Repo->>DM: enqueue request with auth header
  VM->>Repo: poll download states
```

## Local Storage

Downloads are stored under the app-specific external downloads directory:

```text
<external app files>/Downloads/LUMI Downloads
```

The app records Android download ids and local paths in private shared
preferences. This allows the UI to show:

- idle
- queued
- downloading
- paused
- completed
- failed

## Auth

When available, `ConvertRepository` adds the current bearer token to
`DownloadManager` requests. This allows protected server download URLs to work
without exposing permanent credentials.

## Supported Download Kinds

The UI currently distinguishes conversion-style downloads and DVR-style
downloads. The exact downloadable items depend on what the connected server has
prepared.

## Contributor Notes

- Keep local download keys stable.
- Sanitize filenames before passing them to `DownloadManager`.
- Do not write files to arbitrary public paths.
- Do not assume a conversion or DVR output exists until the server reports it.
- Test status mapping when changing DownloadManager query code.
