# Waypoint Pocket

**Android companion for the [Waypoint](https://github.com/id0ntplaygam3s/waypoint)
LLM gateway - your fleet's dashboard, in your pocket.**

[![tests](https://github.com/id0ntplaygam3s/waypoint-pocket/actions/workflows/ci.yml/badge.svg)](https://github.com/id0ntplaygam3s/waypoint-pocket/actions/workflows/ci.yml)
[![version](https://img.shields.io/github/v/tag/id0ntplaygam3s/waypoint-pocket?label=version)](https://github.com/id0ntplaygam3s/waypoint-pocket/releases)
[![license: MIT + Commons Clause](https://img.shields.io/badge/license-MIT_+_Commons_Clause-green)](LICENSE)

Waypoint Pocket is a thin Android shell around the live Waypoint dashboard:
the main screen is a WebView loading the real dashboard from your server, so
every panel, chart and admin edit you see is the dashboard itself - nothing
is rebuilt natively. A first-run setup wizard points the app at your
gateway, and an optional admin password signs the dashboard in
automatically.

## Features

- **Live dashboard, full screen.** Loaded from your Waypoint server over
  HTTP(S) on the LAN, Tailscale, or anywhere reachable.
- **First-run setup.** Server URL with port, a Test connection step with
  clear error messages, optional admin password, and a cleartext-HTTP
  warning.
- **Automatic sign-in.** When a password is saved, the app signs in through
  the dashboard's own auth flow - the session cookie and CSRF token both
  work - including after a server restart or session expiry. One attempt;
  on failure it asks, never loops.
- **Offline screen** with Retry and Settings when the server is unreachable.
- **Server profiles.** Save several Waypoint servers and switch between
  them in settings; each server keeps its own admin password and its own
  remembered dashboard tab. Changing a server's URL renames the profile -
  the sign-in and the tab move with it, nothing is dropped.
- **Native settings.** Manage the saved servers, change the active
  server's URL or password, toggle the launch splash, or clear all app
  data - reached from the overflow menu on the main screen, or from the
  offline screen. Each password is encrypted with Android Keystore,
  never logged, excluded from backups, and only ever sent to its own
  origin.
- **Phone-first behaviour.** Pull to refresh (only at the very top - the
  page and every table on it must be at their top - with a haptic tick
  when the pull commits to refreshing), a back button that returns to
  the last dashboard tab you tapped before asking to confirm exit, each
  server's last tab restored across restarts, rotation keeps state, and
  external links open in the phone browser.

## Screenshots

<table>
<tr>
<td><img src="docs/screenshots/setup.png" width="320" alt="First-run setup screen"></td>
<td><img src="docs/screenshots/dashboard.png" width="320" alt="Live dashboard, signed in"></td>
</tr>
<tr>
<td align="center">First-run setup</td>
<td align="center">The live dashboard, signed in</td>
</tr>
<tr>
<td><img src="docs/screenshots/settings.png" width="320" alt="Native settings screen"></td>
<td><img src="docs/screenshots/offline.png" width="320" alt="Offline panel"></td>
</tr>
<tr>
<td align="center">Native settings</td>
<td align="center">Offline panel with Retry and Settings</td>
</tr>
</table>

## Install

Debug-signed APKs are attached to
[releases](https://github.com/id0ntplaygam3s/waypoint-pocket/releases).
All builds share one fixed debug keystore, so a new APK installs over an
old one without uninstalling.

1. Download `waypoint-pocket-debug.apk` from the latest release.
2. Open it on the phone (allow install-from-unknown-apps if prompted).
3. Launch Waypoint Pocket and enter your server URL, e.g.
   `http://192.0.2.10:4010`.

## Requirements

- Android 8.0+ (minSdk 26).
- A reachable Waypoint gateway (any version with the dashboard).

## Docs

- `docs/decisions.md` - design decisions and trade-offs.
- `docs/testing.md` - unit tests and the emulator smoke procedure.
- `docs/upstream-needs.md` - dashboard issues only Waypoint can fix.
- `CONTRIBUTING.md` / `AGENTS.md` - house rules for contributors and agents.