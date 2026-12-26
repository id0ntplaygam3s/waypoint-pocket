# Testing

## Unit tests (CI)

```sh
./gradlew testDebugUnitTest                                  # all
./gradlew testDebugUnitTest --tests "*UrlUtilTest"            # one class
```

Pure JVM tests, no emulator: URL handling (`core/UrlUtilTest`) and the login
state machine (`core/LoginTest`). Results land in
`app/build/test-results/testDebugUnitTest/*.xml`.

## Emulator smoke (verification of record for UI changes)

Prerequisites:

- An AVD (x86_64 Google APIs image; `waypoint-pocket-smoke` is the
  convention - see `scripts/make-avd.sh`).
- A local Waypoint to point the app at. From the upstream clone:

```sh
cd /path/to/waypoint
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
.venv/bin/python -m wp config.json waypoint.db    # serves the dashboard on :4010
```

(For a password-protected run set `admin_password_hash` via
`python -m wp.passwd` and `WP_LOGIN_REQUIRED=true`; for open mode leave both
out. See the upstream `docs/config-reference.md`.)

Run the app against it:

```sh
./gradlew installDebug
adb shell am start -n com.waypointpocket/.MainActivity
# point the app at http://10.0.2.2:4010 (emulator -> host loopback)
```

Smoke checklist (each item is a regression-test candidate when it breaks):

1. First run: splash, then setup screen, Test connection, save.
2. Wrong URL: clear error, stays on setup.
3. Dashboard renders full screen; the toolbar sits clear of the status
   bar; external link opens in the browser.
4. Wrong password: sign-in prompt asks once, no loop.
5. Server restart (kill + relaunch Waypoint): auto re-login works.
6. Network loss: offline screen with Retry and Settings.
7. Pull to refresh works only at the very top and keeps the current
   tab: a pull on a scrolled table (expand the routing decisions,
   scroll the table, pull inside it) scrolls the table back to its top
   instead of refreshing; a pull at the top reloads the page.
8. Back chain: tap a dashboard tab, back returns to it, the next back
   toasts, a third back exits.
9. Rotation keeps the page, the current tab and sign-in state.
10. Tab restore: restart the app on the same server and it lands on the
    last visited tab; changing the server URL or clearing all data
    clears it.
11. Splash toggle: off in settings makes the next launch instant; on
    again brings the splash back.
12. Settings: change URL (password + cookies cleared), clear all data.

Screenshots for the README come from the same runs
(`adb exec-out screencap -p > docs/screenshot-*.png`).