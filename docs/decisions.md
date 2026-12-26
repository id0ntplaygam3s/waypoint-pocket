# Decisions

Durable design decisions for Waypoint Pocket. Each entry: context, decision,
trade-off. Add an entry whenever a choice had two plausible outcomes; the
autonomy rule is to decide and record, not to ask.

## D1 - Stack: platform WebView, four dependencies

**Context.** The app shows the live Waypoint dashboard; the spec asks for
Kotlin and few dependencies.

**Decision.** Kotlin + platform `WebView` + `HttpURLConnection` + the
framework `org.json`. Dependencies: androidx core-ktx, appcompat,
swiperefreshlayout; junit for tests. No OkHttp, no Retrofit, no Compose, no
Room, no security-crypto library.

**Trade-off.** Hand-rolled HTTP and Keystore code (~150 lines) instead of
battle-tested libraries; accepted because the surface is small (two
endpoints, one cipher) and the dependency list stays auditable.

## D2 - Auto sign-in through the dashboard's own auth flow

**Context.** Waypoint auth = `POST /admin/login` with a JSON password; the
response sets an HttpOnly `wp_session` cookie and returns a CSRF token the
dashboard keeps in `localStorage` (`wp.admin_csrf`) and sends as
`X-CSRF-Token` on mutations. Sessions live in server memory, so a server
restart expires them while the cookie survives.

**Decision.** The app performs the same `POST /admin/login` natively, then
copies the returned cookie into the WebView `CookieManager` and the CSRF
token into the dashboard's `localStorage` key, then reloads the dashboard.
On every load with a saved password it first probes `GET /admin/api/dashboard`
with the stored cookie; a 401 (restart/expiry) triggers exactly one re-login.
Login failure asks the user; it never loops.

**Trade-off.** Native code mirrors part of the dashboard's session handling
instead of driving the page's sign-in form through JS injection. Chosen
because `evaluateJavascript` cannot await the page's async fetch reliably
and a JS bridge was excluded by the spec.

## D3 - Open mode (no password server) with a saved password

**Context.** Waypoint's `login_required` defaults to false: the admin API is
open and `/admin/login` answers 401 when no password is set server-side.

**Decision.** If login 401s but an unauthenticated `GET /admin/api/dashboard`
succeeds, the server is in open mode: proceed unsigned and keep the saved
password (the server may flip to `login_required` later).

**Trade-off.** A wrong password on an open-mode server is silently tolerated.
Accepted: the dashboard works either way, and the settings screen can clear
it.

## D4 - URL handling

**Decision.** A URL with an explicit scheme is used as given. A bare
`host:port` is tested with HTTP first, then HTTPS; the winner is stored with
its scheme. The stored value is normalised to `scheme://host[:port]` (no
trailing slash, no path) - the dashboard is always loaded from `/`.

**Trade-off.** Double-probe on first test of a bare host; accepted because
LAN servers are usually plain HTTP and Tailscale often HTTPS.

## D5 - Cleartext HTTP

**Context.** The spec allows cleartext for LAN and Tailscale. Network
security-config domains cannot express IP ranges (LAN IPs, Tailscale's
100.64.0.0/10).

**Decision.** Cleartext permitted app-wide (`network_security_config.xml`),
with a warning on the setup screen whenever the configured scheme is `http`.

**Trade-off.** Cleartext is allowed to any host, not just LAN/Tailscale; the
setup-screen warning is the guard rail.

## D6 - Password storage

**Decision.** The admin password is encrypted with an AES-256-GCM key
generated once in the Android Keystore (`AndroidKeystore`-backed), stored as
base64 ciphertext in a dedicated SharedPreferences file that is excluded
from cloud backup and device-to-device transfer. The password is never
logged, never leaves the configured origin, and is cleared (with cookies)
when the server URL changes.

**Trade-off.** A hand-rolled cipher wrapper instead of
androidx security-crypto; same reasoning as D1. Keystore keys do not survive
a reinstall-from-scratch backup restore - the password is simply re-entered.

## D7 - App icon from the dashboard favicon

**Context.** The dashboard favicon is an SVG: dark tile (`#0b0e14`, rx 7) +
accent circle-W (`#60a5fa`).

**Decision.** Adaptive icon: same dark tile as background colour, foreground
a vector drawing of the circle + W (the monospace glyph re-drawn as strokes,
since vector drawables cannot carry text). Colours and radii for native
screens come from the dashboard's CSS custom properties.

**Trade-off.** The W is an approximation of the favicon's font glyph;
accepted for a one-colour stroke icon.

## D8 - Fixed debug keystore via CI secret

**Context.** No release keystore yet; debug builds must install over each
other on the same phone (different signing keys force an uninstall).

**Decision.** One keystore generated once with `keytool`
(`scripts/gen-debug-keystore.sh`), gitignored locally, base64-encoded into
the `KEYSTORE_BASE64` GitHub Actions secret. The release workflow decodes
it and writes `keystore.properties` (the fixed `android` alias and
password), so CI signs debug builds with the same identity local builds
use via a local `keystore.properties`.

**Trade-off.** "Debug" APKs are not signed with the Android debug key;
accepted - the point is stable signing identity, and a future release
keystore replaces both.

## D9 - App-settings entry point: overflow menu on a slim toolbar

**Context.** The product invariant makes the main screen the WebView.
The settings screen (server URL, password, clear all data) needs an
entry point; the offline panel carries a Settings button, but while the
dashboard is online nothing native does.

**Decision.** A 48dp Toolbar above the WebView, title hidden, carrying
one overflow item ("Settings"). The dashboard header sits untouched
below it.

**Trade-off.** One strip of native chrome above the dashboard - a small
visual seam - instead of hiding settings behind a long-press gesture or
the offline screen alone. Rejected alternative: intercepting the
dashboard's own Settings tab via JS, but that tab configures the
gateway, not the app, and the spec excludes a JS bridge.

## D10 - Back-to-tab: observe fragments, walk a recorded trail

**Context.** Dashboard tab switches call `history.replaceState`
(docs/upstream-needs.md), so `WebView.canGoBack()` stays false and the
first back press exits instead of returning to the previous tab. The
owner wants back to return to the last tapped tab - and to keep working
for any future dashboard, since the app must not drive tabs through
JS (no bridge by spec).

**Decision.** `MainActivity` records every URL fragment the WebView
reports through `WebViewClient.doUpdateVisitedHistory` into a
`TabTrail` (deduped; the top entry is the current tab). The bare load
URL is seeded as a trail entry: the dashboard's first paint writes no
hash (its init calls `setTab` without pushing), so back from the first
tapped tab must return to it, not toast. The back chain is: pop the
trail -> `WebView.goBack()` only while the dashboard has produced no
fragment at all -> `ExitGate` (toast, then exit within a 2 s window).
Once a fragment has been seen the trail owns back - the loadUrl
entries the trail pops would otherwise cause a jump-forward loop. Tab
restore: while the same origin is loaded the live fragment wins;
otherwise `Prefs.lastTabHash` covers process death; a server change or
clear-all clears it. The fragment is captured on pause.

**Trade-off.** Observation-only: the app learns nothing about tab
names and treats fragments as opaque strings, which is exactly what
makes it future-compatible - any dashboard whose tabs live in the URL
hash works, and one that does not degrades to plain WebView history.
The cost is a dashboard that switched tabs without touching the URL
would never feed the trail (none does today). Rejected alternative: a
JS bridge asking the page for its tab state - it breaks the no-bridge
invariant and the "any dashboard" promise.

## D11 - Dashboard-matched controls; system bar insets on the roots

**Context.** Native buttons and inputs kept the stock AppCompat look
(all caps, system accent, filled grey) beside a dark dashboard whose
own buttons are raised panels with hairline borders. On Android 15+
enforced edge-to-edge the 48dp toolbar also sat under the status bar
icons.

**Decision.** Buttons, inputs and dialog buttons take the dashboard's
CSS tokens verbatim: default = raised fill, 1px border2 stroke, 6dp
corners; accent and danger variants are outline styles (no fill,
accent/red text and border); the input gets the input fill with an
accent border while focused. No caps; a ripple stands in for `:hover`
(touch-first). Primary actions (Save and open / Save) use the accent
variant, Clear all data the danger one. The roots of all layouts set
`fitsSystemWindows`, so the toolbar clears the status bar and the
WebView ends above the gesture bar.

**Trade-off.** The colour-mix borders are precomputed hex values
(accent 55% = #8C60A5FA), so a dashboard palette change would need a
manual redraw - the same coupling D7 already accepted for the palette.
Ripple is not hover: on touch there is nothing else to stand in.

## D12 - Launch splash: a short branded beat, toggleable

**Context.** Cold start went straight to setup or dashboard. The owner
asked for a quick branded splash, toggleable off.

**Decision.** `SplashActivity` becomes the launcher: the circle-W on
the app background for ~450 ms, then it routes to setup (first run) or
the dashboard. `Prefs.splashEnabled` defaults on; Settings carries the
toggle, saved with Save. With the splash off the launcher routes
straight through - the window background is the same colour as both
targets, so the route is invisible.

**Trade-off.** An extra Activity and a fraction of a second on every
cold start, for a beat the launcher icon already provides. Off by
default was the alternative; rejected because the beat was asked for.
A theme-attribute splash screen (API 31+) was the other option;
rejected because it cannot be toggled per-user and minSdk 26 would
need a second code path anyway.

## D13 - Pull-to-refresh: gate on inner scrollers, reload the document

**Context.** Pull-to-refresh armed whenever the WebView's window scroll
was at the top. The dashboard scrolls its tables inside the page
(`.tablewrap` overflow, `.tall` max-height), so a pull on a scrolled
table refreshed the page instead of scrolling the table. On tab pages
the refresh itself was also a no-op: the tab lives in the URL fragment,
so loading the same URL was a fragment-only, same-document navigation
that reloaded nothing - the spinner spun and the page stayed.

**Decision.** The gesture arms only when the window and every scroller
under the touch are at their top: `SwipeRefreshLayout` gets a
`canChildScrollUp` callback combining `WebView` window scroll with a
probed inner state (`RefreshGate`). A read-only capture-phase probe
(`InnerScrollProbe`, installed on every page load) records, on each
touch and scroll, whether the scroller at the last touch point - or any
of its ancestors - is scrolled away from its top; the native side reads
it with `evaluateJavascript` on touch events. A user-initiated refresh
(swipe or Retry) reloads the document instead of re-loading the URL,
which keeps the current tab; the automatic load keeps the
fragment-first `loadUrl` semantics (D10).

**Trade-off.** A scoped exception to the no-JS-bridge rule (D2, D10):
the probe reads scroll geometry, never dashboard state or data, and the
page stays the source of truth - it is re-probed on every touch, so a
frame of lag only delays a drag, and a stale flag self-corrects on the
next scroll or touch. Gating on the window alone cannot see inner
scrollers; a JS bridge owning refresh decisions would invert the
invariant. The probe assumes touch-driven scrolling (the dashboard's
own tables are); a wheel-only scroll would leave the flag stale between
touches until the next one.
