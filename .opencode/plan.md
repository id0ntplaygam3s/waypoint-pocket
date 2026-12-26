# Plan: waypoint-pocket v0.1.0

## Current state
- Repo `Coding/waypoint-pocket` is an empty scaffold (AGENTS.md + .opencode/memory only).
- Waypoint (upstream, read-only clone at `../waypoint/upstream`): Python/Starlette gateway;
  dashboard at `wp/dashboard/index.html` (single file, dark theme `--bg #0b0e14`, accent
  `#60a5fa`, radius 8px, favicon = dark tile + circle-W SVG); auth = POST `/admin/login`
  JSON {password} -> `{ok, csrf}` + HttpOnly `wp_session` cookie (7d sliding, in-memory
  sessions so restart expires them); CSRF token kept in localStorage `wp.admin_csrf`, sent
  as `X-CSRF-Token` on mutations; `login_required` default false (open mode).
- Toolchain proven by siblings (PassTidy): Gradle 8.11.1 wrapper, AGP 8.9.2, Kotlin 2.0.21,
  Java 17, minSdk 26, compile/target 36; KVM + AVDs available; local gradle 9.9.3 present.

## Goal / non-goals
- Goal: private repo `waypoint-pocket`, Android WebView companion app "Waypoint Pocket"
  showing the real Waypoint dashboard, v0.1.0 pre-release with debug APK.
- Non-goals: no Compose, no release keystore, no Play Store, no changes to Waypoint repo,
  no rebuilding the dashboard UI.

## Decisions (recorded in docs/decisions.md as made)
- D1 Stack: Kotlin + platform WebView + HttpURLConnection + org.json; deps limited to
  androidx core-ktx, appcompat, swiperefreshlayout + junit. No OkHttp/Retrofit/Compose.
- D2 Auto-login: native POST to the dashboard's own `/admin/login` endpoint, then copy the
  returned `wp_session` cookie into WebView CookieManager and the csrf into localStorage
  `wp.admin_csrf` (dashboard restores it), then reload. Try once; on 401 ask, never loop.
  Re-login check on each load: GET `/admin/api/dashboard` with cookie -> 401 means restart.
- D3 Open mode: if login 401s but unauthenticated GET succeeds (login_required=false),
  proceed unsigned; keep saved password (server may flip later).
- D4 Bare host:port without scheme -> try http then https on Test connection; store winner.
- D5 Cleartext: app-wide allowed via network security config (LAN IPs + Tailscale 100.64/10
  are not expressible as domains) + setup-screen warning when scheme is http.
- D6 Password storage: AES-GCM key in Android Keystore, ciphertext in a dedicated prefs
  file excluded from cloud backup + device transfer; never logged.
- D7 Icon: adaptive icon, background #0b0e14, foreground = circle + W vectorised from the
  dashboard favicon SVG.
- D8 Fixed debug keystore: generated once with keytool, committed nowhere; local copy
  gitignored, base64 as GH Actions secret; CI signs debug builds with it.
- D9 App-settings entry: 48dp Toolbar above the WebView with an overflow "Settings" item
  (only native chrome; the offline panel also carries Settings).

## Milestones
1. M1 Repo scaffold: gh repo create (private), initial commit on main (README, AGENTS,
   CONTRIBUTING, CHANGELOG, LICENSE MIT+CC, .gitignore, docs/, .github/ PR template +
   ci.yml + release.yml), protect main if plan allows. Verify: CI green on scaffold.
2. M2 App skeleton builds: gradle wrapper + modules + theme/colors/icon + manifest;
   UrlUtil + Prefs; unit tests. Verify: ./gradlew testDebugUnitTest assembleDebug.
3. M3 Features: SetupActivity (URL + test + password + cleartext warn), MainActivity
   (WebView, auto-login, external links, offline, swipe-refresh, back), SettingsActivity
   (URL/pw change, clear data), SecretStore. Verify: unit tests + emulator E2E against
   local Waypoint with and without password.
4. M4 Polish loop (<=5 passes, stop after 2 clean): first run, wrong URL, wrong pw,
   server restart, network loss, wifi->mobile, rotation, back, keyboard, small/large
   screens; splash/loading/errors/spacing; README screenshots; upstream-needs list.
5. M5 Release: versionName 0.1.0 + CHANGELOG, tag v0.1.0 -> release workflow builds APK,
   pre-release with APK attached; final report.

## Risks / rollback
- CI billing hold (memory: repo-specific; check runs before assuming) - fallback: local
  gate as verification of record (PassTidy pattern).
- Emulator flakiness - AVD per repo (`waypoint-pocket-smoke`), headless, snapshots off.
- Everything is additive; rollback = git revert.

## Follow-up: 0.1.1 (2026-12-26)

Owner feedback on 0.1.0: buttons look dated, the toolbar sits under the
status bar, back exits too eagerly, and a toggleable quick splash was
requested. Stays a patch release - minor bumps are reserved for large
pieces of work (AGENTS.md Releases).

- [x] A  core: TabTrail (records observed URL fragments, dashboard-
      agnostic), ExitGate (toast-then-exit window), UrlUtil.fragmentOf,
      unit tests for all three
- [x] B  MainActivity: observe fragments via doUpdateVisitedHistory; back
      chain = trail pop -> web history (only while the trail is empty) ->
      toast -> exit; restore the last tab on load (live URL, then prefs);
      capture the fragment on pause; clear-all clears the stored tab
- [x] C  theme: dashboard-matched buttons (raised / accent / danger,
      ripple, no caps) via buttonStyle + dialog-bar styles;
      fitsSystemWindows on the roots so the toolbar clears the status
      bar (edge-to-edge)
- [x] D  splash: SplashActivity launcher (circle-W, ~450 ms), Prefs
      .splashEnabled (default on) toggled in Settings and saved with Save
- [ ] E  docs: README features/settings + fresh screenshots, decisions
      D10-D12, testing.md checklist, upstream-needs update, CHANGELOG
      0.1.1, versionCode 2 / versionName 0.1.1, AGENTS versioning line
- [ ] F  verify: gradle gate green; emulator smoke (back chain, tab
      restore, splash on/off, status bar clearance, button look)
- [ ] G  ship: review-diff, PR, merge, tag v0.1.1, release verified,
      release APK installs over the local build

Future-compat contract for the tab trail (D10): the app only records URL
fragments it observes and returns to previously visited ones - no JS, no
DOM, no tab names. A dashboard without hash tabs yields an empty trail and
back degrades to web history -> toast -> exit.

## Status
- [x] M1  scaffold on main (9d98484), CI green
- [x] M2  skeleton: PR #1 merged (b7a0250), CI green
- [x] M3  screens + auto sign-in: PR #2 merged (74972cc), smoke 2 clean
      passes (31 tests green; offline-panel bug found+fixed+verified)
- [x] M4  polish: 2 clean smoke passes; README gallery + D8 fix (PR #3)
- [x] M5  release: KEYSTORE_BASE64 set, CHANGELOG dated, v0.1.0
      pre-release with APK; release APK installs over local build
- [x] 0.1.1: shipped (4c0df85, PR #5)
- [x] 0.1.2: shipped (165b212, PR #7, tag v0.1.2)

## Follow-up: 0.2.0 (2026-12-26)

Owner feedback on 0.1.2: tab capture loses the current tab on process
death that skips pause; URL change drops sign-in although the password
is in Keystore; a pull on the sticky header arms refresh while a table
is scrolled (probe walks from the touch point); f7's "bottom nav row"
unaccounted. Plus asks: haptic tick when the refresh arms, and server
profiles (multiple origins) in settings. Release = 0.2.0 (minor bump:
profiles change the storage model - AGENTS.md releases).

- [x] M0 f7 thread closed: the "bottom nav row" is the system gesture
      navigation pill at the screenshot bottom - system UI, not app
      chrome. No code.
- [x] M1 storage: pure ServerProfiles (add/remove/rename/nextActive +
      JSON encode/decode) + tests; Prefs profiles/active + per-origin
      last tab + lazy migration; SecretStore per-origin password + lazy
      legacy migration. Verify: ./gradlew testDebugUnitTest green.
- [x] M2 screens: Settings "Saved servers" (add dialog, tap = switch,
      per-row remove w/ confirm; Save = rename active profile keeping
      password+tab; no cookie wipe on rename), Setup saves via
      addProfile, MainActivity per-origin password + tab persisted in
      doUpdateVisitedHistory (pause kept as fallback). Verify: gate green.
- [x] M3 gate semantics: InnerScrollProbe answers "any visible inner
      scroller scrolled" instead of "scroller under the touch"; D13/D10
      amended. Verify: gate + emulator header-pull smoke.
- [x] M4 haptic: HapticSwipeRefreshLayout subclass ticks (VIRTUAL_KEY)
      when drag crosses the protected mTotalDragDistance; layout swap.
      Verify: gate green + emulator pull smoke (no crash; feel = device).
- [x] M5 docs + ship: README/decisions (D13/D10 amend, D14 profiles,
      D15 haptic)/testing.md/CHANGELOG 0.2.0/versionCode 4; review-diff;
      PR #8; squash-merged cecb040; tag v0.2.0; release APK installed
      over the local build, launched signed-in on the saved tab.

Risks / rollback: storage migration is lazy and additive (legacy keys
only read once); rollback = git revert. Emulator smoke needs the
fixture :4011 up (it is) + a second origin for profiles (spin :4012).