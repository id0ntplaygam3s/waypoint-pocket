# Changelog

All notable changes to this project are documented here.
Format follows [Keep a Changelog](https://keepachangelog.com/); versions follow semver.

## 0.2.0 - 2026-12-26

- **Added: server profiles.** Settings lists the saved servers: tap
  one to make it active, add another, or remove one. Each server
  keeps its own admin password and its own remembered dashboard tab.
  A single-server install migrates over on first launch.
- **Added: rename keeps the sign-in.** Changing a server's URL in
  settings renames that profile - the password and the remembered tab
  move with it - instead of clearing the server, the password, the
  tab and every cookie.
- **Added: haptic tick on pull-to-refresh.** When a pull drags far
  enough that releasing would refresh, the device ticks once (if the
  system haptics setting allows).
- **Fixed: tab lost on process death.** The current tab is persisted
  on every tab change, not only when the app pauses; a kill that
  skips pause (swiped from recents, low memory) no longer loses it.
- **Changed: the refresh gate sees the whole page.** A pull on the
  sticky header no longer arms the refresh while a table elsewhere on
  the page is scrolled: the gate now blocks whenever any scroller on
  the page is scrolled, so a pull anywhere arms only when everything
  is at its top.

## 0.1.2 - 2026-12-26

- **Fixed: pull-to-refresh on scrolled tables.** The dashboard scrolls
  its tables inside the page, and the refresh gate only saw the window
  scroll: a pull on a scrolled table refreshed instead of scrolling the
  table. The gesture now arms only when the window and the scroller
  under the touch are at their top; a pull on a scrolled table scrolls
  that table back to its top.
- **Fixed: refresh on tab pages.** On a tab (e.g. the routing table,
  which keeps its tab in the URL) the refresh reloaded nothing - the
  same-fragment URL made the navigation a no-op. A user-initiated
  refresh now reloads the document and keeps the current tab.

## 0.1.1 - 2026-12-26

- **Added: launch splash.** A short branded splash on start, toggleable
  in settings (on by default; off makes the launch instant).
- **Added: tab restore.** Relaunching on the same server returns to the
  last visited dashboard tab; changing the server URL or clearing all
  data clears it.
- **Changed: smarter back button.** Back returns to the last dashboard
  tab you tapped - the app records the tabs it observes, no JS
  involved - then asks to confirm exit with a toast instead of closing
  on the first press. Dashboards without tab hashes degrade to plain
  WebView history.
- **Changed: dashboard-themed controls.** Buttons, inputs and dialog
  buttons take the dashboard's own look (raised, accent and danger
  variants, no caps); primary actions use the accent style.
- **Fixed: toolbar under the status bar.** Layout roots consume system
  bar insets, so the toolbar clears the status bar and the dashboard
  ends above the gesture bar on enforced edge-to-edge (Android 15+).

## 0.1.0 - 2026-12-26

- **Added: first-run setup.** Server URL (LAN IP, hostname or Tailscale,
  with port; HTTP or HTTPS) with a Test connection step, an optional admin
  password, and a cleartext-HTTP warning.
- **Added: live dashboard in a full-screen WebView** with auto sign-in
  through the dashboard's own auth flow (cookie + CSRF), an offline screen
  with Retry and Settings, pull to refresh at the top of the page, back
  button and rotation handling, and external links opening in the phone
  browser.
- **Added: native settings screen** to change the server URL or password,
  or clear all app data.
- **Added: encrypted password storage.** Android Keystore AES-GCM; never
  logged, excluded from backups, only sent to the configured origin.
- **Added: CI.** Unit tests, debug build and lint on every PR; debug APK
  built and attached on `v*` tags (fixed debug keystore from a repository
  secret, so updates install over old builds).