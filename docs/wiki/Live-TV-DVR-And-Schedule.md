# Live TV, DVR, And Schedule

The Android client exposes Live TV, schedule, and DVR surfaces backed by the
LUMI Community server.

## Live TV Responsibilities

The server owns:

- channel configuration
- tuner integration
- stream proxying
- EPG ingestion
- timeshift support when available
- DVR scheduling and recording files

The Android client owns:

- channel list UI
- live player UI
- selected channel state
- quality and stream URL selection based on server responses
- schedule and DVR screens

## Main Client Modules

| Area | Files |
| --- | --- |
| Live TV list | `presentation/livetv/LiveTvScreen.kt`, `LiveTvViewModel.kt` |
| Live player | `presentation/livetv/LivePlayerScreen.kt`, `LivePlayerViewModel.kt` |
| Schedule | `presentation/schedule/ScheduleScreen.kt`, `ScheduleViewModel.kt` |
| DVR | `presentation/dvr/DvrScreen.kt`, `DvrViewModel.kt` |
| API and repository | `data/remote/api/LiveTvApi.kt`, `data/repository/LiveTvRepository.kt` |

## Channel Playback

The live player builds server-backed live stream URLs using the configured base
URL, channel id, and server-issued streaming token. The server remains the
source of truth for whether a channel can be proxied, transcoded, timeshifted,
or recorded.

## DVR

DVR screens depend on the server's DVR module. If the server does not expose
recordings or schedules, the client should display empty or error states rather
than pretending that DVR is local-only.

## Timeshift

Timeshift support depends on server and tuner capability. The Android client
should represent unsupported states honestly. Do not invent client-only
timeshift controls unless the server contract provides the required URLs and
state.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| No channels appear. | Verify channels on the server and confirm the user has access. |
| Playback fails. | Check the server live stream URL, tuner status, and server streaming logs. |
| DVR actions fail. | Confirm DVR is configured and the server can write to the recording directory. |
| Schedule is empty. | Confirm EPG data is loaded on the server. |
