# Contributing

Thanks for considering a contribution!

## Ground rules

- **One WebView, few dependencies.** The app is a shell around the live
  Waypoint dashboard: androidx core-ktx, appcompat, swiperefreshlayout, and
  junit for tests. Keep it that way unless there is a strong case.
- **Kotlin**, minSdk 26, target/compileSdk 36, Java 17 bytecode (the
  Android equivalent of upstream's "Python 3.12+, stdlib + three pinned
  packages").
- **No secrets in the repo.** The debug keystore is generated once and lives
  in `local.properties` / GitHub Actions secrets, never in git. Committed
  files carry only env-var names or neutral placeholders (`192.0.2.x`).
- **No personal data.** No real IPs, hostnames, usernames or machine names
  in code, comments, tests or docs.
- **ASCII-only source.**

## Dev setup

- Android SDK (platform-tools, build-tools, platform 36) via `sdkmanager`;
  point `local.properties` at it (`sdk.dir=...`). `local.properties` is
  gitignored.
- The Gradle wrapper downloads its own Gradle; no system Gradle needed.
- First build needs network (dependency download); after that it works
  offline.

## Tests

```sh
./gradlew testDebugUnitTest
```

Pure JVM unit tests (URL handling, login logic) - no emulator needed. UI
changes get an emulator smoke pass against a local Waypoint; see
`docs/testing.md`. Target: keep it green, and add a regression test with
every bug fix.

## Documentation

User-facing docs live in `docs/` (index: `docs/README.md`) and in the
README. When a change touches a screen, a setting or the build, update the
matching page in the same PR: behaviour in `README.md`, trade-offs in
`docs/decisions.md`, procedure changes in `docs/testing.md`, upstream
dashboard problems in `docs/upstream-needs.md`.

## Commits and pull request titles

Subject line: `<area>: <what>`, imperative, 72 characters or fewer - the
release version for shipped changes (`0.1.0: ...`), otherwise a type such as
`docs:`, `fix:` or `chore:`. The `(#NN)` suffix on `main` comes from the
squash merge; do not type it yourself.

Keep the body to what and why, with durable detail. Leave out local
test-run counts, ephemeral state ("at ship time", branch hashes) and real
machine names or IPs; verification evidence belongs in the pull request
description. AI agents: `AGENTS.md` at the repo root carries the same
conventions plus a documentation routing table and the pre-PR checks.

## Pull requests

1. Fork + branch from `main`.
2. Keep changes focused; one concern per PR.
3. `./gradlew testDebugUnitTest assembleDebug lintDebug` must pass.
4. Update `docs/` when behaviour, settings or the build changed (the PR
   template has a checkbox for it).
5. Describe what and why in the PR; link any issue.
6. The maintainer reviews and merges - every change lands through a PR.