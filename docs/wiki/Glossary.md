# Glossary

## API Wrapper

A class under `data/remote/api` that knows server procedure names or REST
endpoint shapes and returns serialized DTOs.

## App Root

The Compose root and ViewModel that decide the initial route, observe login
state, monitor connection state, and handle session expiry.

## Direct Connection

A connection from the Android app directly to a configured LUMI server URL. This
can be a LAN URL, VPN URL, reverse proxy URL, or another user-managed route.

## DTO

A data transfer object under `data/remote/dto` that mirrors the public server
contract.

## HLS

HTTP Live Streaming. LUMI can serve HLS playlists for playback paths that need
segmented streaming, remuxing, or transcoding.

## NSD

Android Network Service Discovery. The app uses it to discover local
`_lumi-server._tcp.` services.

## Playback Decision

A server response that tells the client how a file should be played for the
current device, selected tracks, quality, and capabilities.

## Repository

A feature-facing data class under `data/repository` used by ViewModels.
Repositories combine API calls, local Android services, and small transformations
needed by one feature area.

## Skin Bundle

A server-provided UI description and token bundle that can customize selected
surfaces while native Compose screens remain the fallback.

## Stream Token

A server-issued token used to authorize stream URLs. The client requests stream
tokens from the server and attaches them to playback URLs.

## tRPC

The typed RPC protocol used by much of the LUMI server API. The Android app uses
`TrpcClient` plus Kotlin DTOs to call these server procedures.
