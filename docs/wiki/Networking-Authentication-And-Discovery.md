# Networking, Authentication, And Discovery

This page describes how the Android client finds and connects to a LUMI
Community server.

## Server URL

`ApiConfig` stores the normalized base URL. It derives:

- `trpcBaseUrl`: `<base>/trpc`
- `streamBaseUrl`: `<base>/stream`
- `imageBaseUrl`: `<base>/api/v1/images`
- `wsUrl`: `<base>/ws`, translated to `ws://` or `wss://`

The app accepts cleartext HTTP because many self-hosted LAN installations use
local HTTP. Production users can still put the server behind HTTPS.

## Discovery

`ServerDiscoveryService` uses Android NSD to discover local DNS-SD services:

```text
_lumi-server._tcp.
```

Discovery is a convenience feature. Manual server URL entry remains the fallback
and should always work when the device can reach the server.

## Health Probe

`ConnectionStrategy` checks:

```text
GET <server-url>/health
```

It accepts a JSON response with `status: "ok"` or a plain `OK` response. After a
successful probe, the app enters direct connection mode and starts periodic
monitoring.

## Authentication

The app stores tokens in `UserPreferences`. `AuthInterceptor` adds bearer tokens
to authenticated requests and handles session-expired events.

Supported user flows include:

- username and password login
- registration when the server allows it
- client PIN login
- QR login

When refresh fails or the server returns an unauthenticated state, the app clears
auth and navigates back to login.

## Direct Connection Only

Community Android supports direct connection to the configured server. It does
not include:

- hosted Portal account login
- paid-plan license checks
- hosted media relay
- hosted HTTP tunnel
- bundled Cloudflare Tunnel or FRP setup

Users who need remote access should provide their own network path, such as VPN,
reverse proxy, direct DNS, or another self-managed route to the LUMI server.

## Debug And Test Overrides

Debug builds can receive temporary Gradle defaults for server URL, username, and
password. Appium-specific overrides exist for automated test setup and should not
be treated as product configuration.
