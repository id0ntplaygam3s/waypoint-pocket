# Changelog

All notable changes to this project are documented here.
Format follows [Keep a Changelog](https://keepachangelog.com/); versions follow semver.

## 0.1.0 - unreleased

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