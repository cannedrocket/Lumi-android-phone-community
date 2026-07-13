# LUMI Android Community Documentation

This directory contains the long-form documentation for the LUMI Android
Community client.

## Documentation Map

| Document | Purpose |
| --- | --- |
| `QUICK_START.md` | First setup, build, install, and login guide. |
| `ARCHITECTURE.md` | System context, application layers, data flow, and module boundaries. |
| `DEVELOPMENT.md` | Development workflow, tests, coding conventions, and review checklist. |
| `wiki/` | Source files intended to be copied or synced into GitHub Wiki. |

## Wiki Source

The `docs/wiki/` directory is organized as GitHub Wiki source content:

- `Home.md` is the wiki landing page.
- `_Sidebar.md` is the wiki sidebar.
- Other files are topic pages. File names use GitHub Wiki-friendly titles.

The wiki content is written for users and contributors who want to understand,
build, run, and extend the Android phone/tablet client. It intentionally avoids
Portal, relay, and hosted remote-access instructions because those are not part
of this community repository.

## Maintenance Rules

- Keep documentation in English.
- Keep user-visible setup commands free of private host names, local paths, and
  real credentials.
- Keep `values-zh-rCN` as localized app content; it is not a documentation
  source.
- Update the wiki pages when module boundaries, login flows, playback contract,
  or build requirements change.
- Re-run the documented validation commands after changing build files, native
  playback code, or generated API DTO assumptions.
