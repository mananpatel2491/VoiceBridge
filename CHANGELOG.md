# Changelog

All notable changes to VoiceBridge are documented here.
Format: [Keep a Changelog](https://keepachangelog.com/en/1.0.0/) / SemVer.

Each version adds its entry on the vX.Y.Z branch before its first release candidate.
Releases: `scripts/release.py` (rc → final), see PATTERNS.md §4.

---

## [Unreleased]

## [0.2.0] - in progress
### Added
- **Telemetry (spec 008), part 1: crashes and failed stages.** With a PostHog project token
  in `local.properties` (`POSTHOG_TOKEN_DEBUG` / `POSTHOG_TOKEN_RELEASE`), the app reports
  crashes (code location, app version, phone model) and every failed recording, transcription
  or translation with a category (`network`, `blocked_key`, `quota`, `bad_audio`, `no_speech`,
  `server`, `no_key`, `other`), the HTTP status and Google's error code. Numbers and codes
  only: an allowlist removes everything else, exception messages are stripped, and an event
  with Gujarati or Devanagari text is rejected. No token, no telemetry. PostHog Cloud free
  tier, $0/month.
- **Telemetry part 2: stage latency.** Every completed recording, transcription and
  translation reports how long it took (`duration_ms`; record: Stop until the WAV is ready,
  transcribe/translate: tap until the result shows), with the audio length, the bytes sent to
  speech recognition, the characters sent for translation, and whether the translated text
  came from the transcript or was typed.
- Debug builds: long-press the "VoiceBridge" title to crash the app on purpose (crash
  reporting test). Does nothing in release builds.
- Debug APK link: each push to a version branch that changes the app replaces the GitHub
  pre-release `debug-vX.Y.Z` with a new debug APK (no GCP key in it).
- The first JVM unit tests (`TelemetrySchemaTest`, `FailureCategoriesTest`).
### Changed
- Release workflow: adds `POSTHOG_TOKEN_RELEASE` to `local.properties` from the repository
  variable `POSTHOG_TOKEN` (unless `LOCAL_PROPERTIES` sets one). One PostHog project for both
  build types (free plan), told apart by `build_type`.
- PATTERNS.md: threat model for the keys inside the APK, stage 1 cost guardrails (owner,
  in the consoles), and the planned family-only backend relay (stage 2, own spec).
- `AudioRecorder.stop()` returns a `Deferred` that completes when the WAV header is
  written, without cancelling the recording coroutine.
- Agents may run `release.py rc` and hand the APK over through Google Drive; `final` stays
  with the owner.

## [0.1.1] - 2026-10-21
### Fixed
- `.claude/session-setup.sh` installs the Python deps into a project venv (`.venv`)
  instead of the system pip, which Debian 12+ refuses (PEP 668). Re-installs only when
  `requirements.txt` changes.
- `grab_diag.ps1` defaults to the debug package `com.mananpatel.voicebridge.debug`
  (the debug build's id since v0.1.0); its comments no longer point to the removed
  `smoke-test.ps1`.
### Changed
- README, `scripts/README.md`, CLAUDE.md: run `scripts/*.py` with `.venv/bin/python`.
- `specs/007-android-release-track`: all tasks done, including the two template bugs
  found by v0.1.0-rc.1 and rc.2.

## [0.1.0] - 2026-10-21
### Changed
- **Release process**: VoiceBridge adopts the Android track of the shared
  mananutils-platform release process (kit vendored at 42e80af). Version branch →
  `scripts/release.py rc` (signed APK on a GitHub pre-release, emulator smoke test,
  on-phone checklist) → PR merge → `release.py final` (promotes the rc's APK).
  `.github/workflows/android-ci.yml` gates PRs; `android-release.yml` runs on `v*` tags.
- Version comes from the tag (`versionName` X.Y.Z, `versionCode` X*10000+Y*100+Z);
  `RELEASE_TAG` / `GIT_SHA` in `BuildConfig`. Local builds are `0.0.0-dev`.
- Debug build is `com.mananpatel.voicebridge.debug`; release signing happens in CI only.
- Lint errors now fail the build (`abortOnError = true`).
### Added
- STT phrase hints (`speechContexts`, boost 10) for Amdavadi slang, Ahmedabad places,
  foods and festivals. On a 48 s slang test recording, word errors fell from 36% to 22%.
- `X-Android-Package` / `X-Android-Cert` headers on STT and Translation requests
  (`AndroidClientHeaders.kt`), so the API key can be restricted to this app.
- `.github/release-checklist.md`, the vendored release kit, `CLAUDE.md`.
### Fixed
- `AudioRecorder` reports a revoked microphone permission instead of crashing (lint
  `MissingPermission`).
### Removed
- The Windows PowerShell gate: `android/scripts/smoke-test.ps1`,
  `android/scripts/install-hooks.ps1`, `android/scripts/hooks/post-commit` (smoke test +
  auto-merge + push on CHANGELOG commits). See `specs/007-android-release-track/`.

## [0.0.9] - 2026-07-19
### Added
- **Claude Code cloud/session config (dev tooling only, $0/mo)**: committed runtime
  config so any fresh clone — claude.ai/code cloud sandboxes included — reproduces the
  dev environment: `.claude/settings.json` (SessionStart hook wiring),
  `.claude/session-setup.sh` (idempotent per-session bootstrap: generates the gitignored
  `android/local.properties` from `ANDROID_HOME`/`GCP_STT_API_KEY` env vars ONLY when
  absent — never touches an existing one — then `pip install -r requirements.txt`),
  `.claude/cloud-setup.sh` (one-time cloud environment setup: JDK 17 + Android SDK 35
  cmdline-tools + licenses + Gradle wrapper pre-warm; header documents the required
  network allowlist)
- `.gitattributes`: `*.sh text eol=lf` so shell scripts always check out Linux-safe
### Decisions
- Cloud sandboxes verify **build + lint only** — the emulator smoke test / release gate
  stays a local-machine step by design (`.git/hooks` is untracked, so a cloud session
  can never trigger the auto-merge)
### Note
- No app source changes. Verified before release: `assembleDebug` + `lintDebug` green
  (lint: 1 pre-existing MissingPermission error + 10 warnings, non-blocking by config);
  `session-setup.sh` proven a no-op when `local.properties` already exists (checksum
  unchanged, exit 0)

## [0.0.8] - 2026-07-13
### Added
- **Agent skill library (repo-discipline distillation, docs+tooling only, $0/mo)**: 14
  `voicebridge-*` skills under `.claude/skills/` (change-control, debugging-playbook,
  failure-archaeology, architecture-contract, audio-pipeline-reference,
  gcp-speech-apis-reference, config-and-flags, build-and-env, release-gate-runbook,
  diagnostics-and-tooling incl. executable `inspect_wav.py` + `grab_diag.ps1`,
  validation-and-qa, docs-and-writing, chunk3-voice-clone-tts-campaign incl. dated
  provider survey, research-frontier) — authored by parallel agents, verified by a
  factual/doctrine/usability review panel (30 findings, 19 blocking/important all fixed)
- `specs/006-skill-library-distillation/`: as-built Spec Kit set for the capability
### Fixed
- (within the library, pre-release) purged a PowerShell 5.1 trap from 4 authored recipes:
  `adb exec-out ... > file` corrupts binary pulls (UTF-16LE re-encode + BOM, empirically
  verified); all device-file pulls now use the byte-safe two-step `/sdcard` route
- **AGP 9 built-in-Kotlin migration COMMITTED** (was living uncommitted in the working
  tree since the 2026-07-05 red-gate repair): standalone `org.jetbrains.kotlin.android`
  plugin + `kotlinOptions` removed from both `build.gradle.kts` files. The release gate
  proved committed HEAD unbuildable without it (`Cannot add extension with name
  'kotlin'`) — incident recorded as skill-library INC-6 (006/T028-T029)
- **Smoke test enabled-state assertions fixed** (`Get-EffectiveButtonNode`): Compose
  buttons dump as a clickable parent View (real enabled state) wrapping an
  always-enabled TextView text child; `Assert-Enabled` + two inline checks now resolve
  the nearest clickable self-or-ancestor instead of the text node. App was visually
  correct throughout — the gate was asserting on the wrong node (006/T030)
### Note
- No app source (Kotlin) changes; the fixes above are build config + test gate.

## [0.0.7] - 2026-07-05
### Fixed
- **Docs drift fixes (docs only)**: added the missing historical `[0.0.5]` changelog
  entry (release shipped without one — see 005-release-gate-automation T015);
  `README.md` no longer claims the Gradle wrapper is uncommitted (wrapper jar +
  `gradlew` scripts ARE tracked — copy-from-Saraswati bootstrap instruction removed);
  `Project_Structure.md` ghost map rows removed (`GEMINI_Getting_Started.md`,
  `bootstrap_prompts/` — neither file/dir exists); `Function_Mapping.md` placeholder
  backend rows annotated as reserved-for-future-backend. No app code changes, $0/mo.

## [0.0.6] - 2026-07-05
### Added
- **retro-spec conversion**: as-built Spec Kit sets for delivered capabilities
  under `specs/001-*` … `specs/005-*` (agentic framework governance, voice capture &
  playback, Gujarati STT, Gujarati→English translation, release gate automation) —
  each with spec/plan/research/data-model/quickstart/tasks/contracts, grounded in
  code with `path:line` citations; docs only (no app code changes, no infra, $0/mo)

## [0.0.5] - 2026-07-05
### Added
- **GitHub Spec Kit adoption (dev tooling, $0/mo)**: initialized Spec Kit (Specify CLI
  v0.12.5) with Claude Code (`/speckit-*` skills) and Gemini CLI (`/speckit.*` TOML
  commands) integrations
- `.specify/memory/constitution.md` seeded as a distillation of `GEMINI.md` +
  `PATTERNS.md` ("VoiceBridge Constitution"); GEMINI.md remains the constitution of
  record and wins on any conflict
- `GEMINI.md`: Spec-Driven Feature Workflow section (specify → clarify → plan → tasks
  → implement as the concrete 80/20 planning phase; durable artifacts in `specs/NNN-*/`)
- `PATTERNS.md`: Spec Kit distillation pattern bullet; `Project_Structure.md`: map rows
  for `.specify/`, `specs/`, `.claude/`, `.gemini/`; `README.md`: Spec-Driven
  Development note in the methodology section
### Changed
- `scripts/verify_structure.py`: exclude Spec Kit dirs (mapped at directory level) and
  gitignored local Android build outputs; gate green (exit 0)
### Note
- *Entry added retroactively in v0.0.7 — the v0.0.5 release (commit 9fdd075) was merged
  manually without a changelog entry, bypassing the documented auto-merge signal.*

## [0.0.4] - 2026-06-15
### Added
- **Chunk 2 -- Translation**: `TranslationService.kt` calls Google Cloud Translation API v2
  (`gu` -> `en`); same GCP project and `GCP_STT_API_KEY` as Chunk 1 STT -- just enable
  the Cloud Translation API in the same project, no new credentials
- `Translate (English)` button in the UI; enabled when transcript field is non-empty
- Transcript card replaced with an editable `OutlinedTextField` -- fills from STT,
  but user can also type or edit directly before translating
- Translation result displayed in a card below the Translate button
- Translation state cleared when transcript field is edited (no stale results)
### Changed
- `MainViewModel`: added `isTranslating`, `translatedText`, `onTranscriptEdited()`,
  `translate()` actions; `startRecording()` now also clears `translatedText`
- Smoke test (`android/scripts/smoke-test.ps1`): added translate flow step -- types
  "hello" into the transcript field if STT produced no text (CI without key), taps
  Translate, asserts translation card or error card appears; initial Translate disabled
  state also verified
### Decisions
- Translation: Google Cloud Translation API v2 (same provider/key as Chunk 1 STT; explicit
  Gujarati support; 500K chars/month free tier; no new credentials)
- Rejected DeepL (no Gujarati), Azure Translator (separate provider/key), OpenAI (no
  natural pairing with GCP STT)

## [0.0.3] - 2026-06-15
### Added
- Smoke test (`android/scripts/smoke-test.ps1`): build, emulator, UIAutomator-driven
  Record/Stop/Play/Transcribe flow, screenshot-per-step, crash scan, auto-merge flag
- Git hook (`android/scripts/hooks/post-commit`): runs smoke test on every commit on
  vX.Y.Z branches; auto-merges to main when CHANGELOG.md is updated in the commit
- Hook installer (`android/scripts/install-hooks.ps1`)
- `CHANGELOG.md` (this file)
- Lint block in `android/app/build.gradle.kts` (abortOnError=false, HTML report)
### Changed
- `PATTERNS.md`: added Git Workflow and Smoke Test patterns

## [0.0.2] - 2026-06-15
### Added
- Android app project (Kotlin + Jetpack Compose, AGP 9.1.1, Gradle 9.3.1, minSdk 24)
- **Chunk 0 -- Skeleton**: `AudioRecord` -> WAV (PCM 16-bit, 16 kHz, mono) recording
  pipeline; runtime `RECORD_AUDIO` permission with graceful deny message;
  Record / Stop / Play UI
- **Chunk 1 -- STT**: GCP Cloud Speech-to-Text v1 REST integration (`gu-IN`); WAV
  header stripped before upload; API key injected via `buildConfigField` from gitignored
  `local.properties`; full error surfacing (network, auth, empty audio, no speech)
### Decisions
- Framework: Kotlin native (raw PCM access, zero bridge latency for Chunk 4+)
- STT: Google Cloud STT `gu-IN` (explicit Gujarati acoustic model)
- Audio: WAV / LINEAR16 (no conversion between record and STT; same PCM format for
  the future real-time pipeline)

## [0.0.1] - 2026-06-15
### Added
- AVF framework scaffold: `GEMINI.md` constitution, `PATTERNS.md` pattern registry,
  `Project_Structure.md` architecture map, `Function_Mapping.md`
- Agentic skills: `generate_bootstrap_prompt.py`, `verify_structure.py`,
  `optimize_changelog.py`, `update_getting_started.py`
- Visual docs: `docs/architecture_overview.html`
- `README.md`, `LICENSE`, `requirements.txt`, `bruno/`, `terraform/`
