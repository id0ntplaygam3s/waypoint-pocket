# AGENTS.md

Operating rules for AI agents working in this repository. House rules and dev
setup live in [CONTRIBUTING.md](CONTRIBUTING.md); this file is the operational
version: how to commit and describe changes, which docs to update, and what to
run before opening a pull request. Conventions mirror the upstream
[waypoint](https://github.com/id0ntplaygam3s/waypoint) repo; where a rule is
Python-specific there, the Android equivalent is noted.

## The product, in one paragraph

Waypoint Pocket is an Android WebView shell around the live Waypoint
dashboard. The main screen MUST be a WebView loading the dashboard from the
configured server URL. Never recreate dashboard panels or charts natively,
never bundle a copy of index.html, never call Waypoint's APIs to build custom
views. The only native screens are splash, first-run setup, settings, the
sign-in prompt, and offline/error. Connection tests and sign-in may use the
API.

## Commits and pull request titles

- Subject: `<area>: <what>`, imperative, 72 characters or fewer. Areas in
  use: the release version for shipped changes (`0.1.0: ...`), plus
  `docs:`, `fix:` and `chore:`. The `(#NN)` suffix on commits on `main` is
  added by the squash merge; never type it yourself.
- Body (when needed): what changed and why, durable technical detail only.
- Never write: local test-run narration or counts, ephemeral state ("at ship
  time", branch hashes), or real machine names, IPs or hostnames. Use
  `gpu-box-1`, `192.0.2.x` examples.
- Verification evidence belongs in the pull request description, phrased
  durably (what was measured, before/after), not in the commit message.

## Pull request description

Fill in `.github/pull_request_template.md`. For behaviour changes add root
cause, the fix, and verification with concrete numbers. List anything you
could not verify instead of guessing.

## Documentation routing

Docs describe the code. Update the matching page in the same PR as the
change:

| Change | Update |
| --- | --- |
| App behaviour, screens, permissions | `README.md` |
| Decision with a real trade-off behind it | `docs/decisions.md` |
| Test procedure or prerequisites | `docs/testing.md` |
| A dashboard problem that only Waypoint upstream can fix | `docs/upstream-needs.md` |
| User-visible feature | `README.md` |
| Any release | `CHANGELOG.md` and `versionCode`/`versionName` in `app/build.gradle.kts` |

Every claim about a default, endpoint or behaviour must be verified against
the code or by running it. If you cannot verify it, leave it out and list it
in the PR description.

## Checks before opening a PR

Android equivalents of the upstream Python checks (`python -m pytest -q` ->
Gradle; `docs_coverage.py` -> none, docs are checked by hand):

```sh
./gradlew testDebugUnitTest    # unit tests (required CI check)
./gradlew assembleDebug        # debug APK builds
./gradlew lintDebug            # Android lint clean
```

Emulator smoke tests (real dashboard against a local Waypoint) follow
`docs/testing.md`; they are the verification of record for UI changes, run
locally when CI cannot.

## Releases

- Fixes ship as patch releases: version bump plus CHANGELOG entry in the
  same PR as the fix. Patch bumps (0.1.x) cover fixes and polish;
  reserve minor bumps (0.2+) for large pieces of work.
- A `v*` tag pushed after merge drives the release workflow (build the debug
  APK, create the GitHub Release, attach the APK). `-rc` tags are pre-releases.

## Hard rules

- `main` is protected where the GitHub plan allows: never push to it directly
  after the initial commit, never force-push. Every change lands through a
  pull request.
- No secrets, no personal data: no real IPs, hostnames, usernames or machine
  names in code, comments, tests or docs (`192.0.2.x` style examples).
- ASCII-only source (the upstream rule, kept).
- Few dependencies: androidx core-ktx, appcompat, swiperefreshlayout, and
  junit for tests. Anything new needs a reason in the PR description.
- No Compose, no Room, no work managers - this app is a settings shell around
  one WebView.
- The admin password: encrypted with Android Keystore, never logged, never
  in backups, only sent to the configured origin. See `docs/decisions.md`.

## Pointers

- Repo: `github.com/id0ntplaygam3s/waypoint-pocket` (private). Owner identity
  for commits: `id0ntplaygam3s`.
- Upstream (read-only reference clone): `../waypoint/upstream`.
- `.opencode/plan.md` is the tracked planning document for the milestone;
  `.opencode/memory/` and `opencode.jsonc` are local agent scratch,
  gitignored.