# Project Structure: VoiceBridge

This document provides a functional map of the codebase, enabling the Lead Agent (Gemini) to navigate and implement features with full architectural context.

## Core Framework (The 'Director' Layer)

| Path | Purpose |
| :--- | :--- |
| `GEMINI.md` | **Constitution**: The central nervous system and non-negotiable operating procedures. |
| `Project_Structure.md` | **Architecture Map**: This document. Functional mapping of the codebase. |
| `requirements.txt` | **Dependencies**: Python package requirements for the project. |
| `PATTERNS.md` | **Pattern Registry**: Living document for established engineering patterns and design decisions. |
| `scripts/` | **Agentic Skills**: Maintenance and hygiene scripts accessible to agents. |
| `bruno/` | **API Validation**: Bruno collections and documentation for contract testing. |
| `terraform/` | **Infrastructure-as-Code**: GCP/Terraform configuration for cost-gated deployments. |
| `.specify/` | **Spec Kit Core**: GitHub Spec Kit toolkit — constitution distillation (`memory/constitution.md`), spec/plan/tasks templates, PowerShell helpers, workflow registry. |
| `specs/` | **Feature Specs**: Durable per-feature artifacts (`NNN-feature/spec.md`, `plan.md`, `tasks.md`) produced by the Spec Kit chain. (Created on first `/speckit-specify` run.) |
| `.claude/` | **Claude Code Integration**: Spec Kit skills (`/speckit-*` dash-form commands) + the 14-skill `voicebridge-*` repo-discipline library (v0.0.8; see `specs/006-*`) + session/cloud config (`settings.json` SessionStart hook, `session-setup.sh`, `cloud-setup.sh`; v0.0.9) for Claude Code sessions. |
| `.gitattributes` | **Git attributes**: forces LF line endings on `*.sh` so shell scripts check out Linux-safe (cloud sandboxes). |
| `.gemini/` | **Gemini CLI Integration**: Spec Kit commands (`/speckit.*` dot-form TOML) for Gemini CLI sessions. |

## Application Layer

| Path | Purpose |
| :--- | :--- |
| `android/` | Android app project root (Kotlin + Jetpack Compose). |
| `android/app/src/main/java/com/mananpatel/voicebridge/MainActivity.kt` | **Entry point**: Compose UI — Record / Stop / Play / Transcribe buttons + permission flow. |
| `android/app/src/main/java/com/mananpatel/voicebridge/MainViewModel.kt` | **State machine**: recording state, transcript, error messages; launches STT coroutine. Holds the pipeline run id and reports failed stages to `Telemetry`. |
| `android/app/src/main/java/com/mananpatel/voicebridge/VoiceBridgeApp.kt` | **Application**: picks `PostHogTelemetry` when `BuildConfig.POSTHOG_TOKEN` is set, else `NoOpTelemetry` (also on any setup error). |
| `android/app/src/main/java/com/mananpatel/voicebridge/GcpError.kt` | Reads a Google API error body: the user-facing message, and a `Failure` from the machine-readable fields only (`error.status`, `details[].reason`). |
| `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/Telemetry.kt` | **Telemetry interface** + types (`Stage`, `Provider`, `StageReport`, `Failure`, `SttQuality`, `StageException`); `StageReport.toProperties()` names the event properties. |
| `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/TelemetrySchema.kt` | **Allowlist** of `specs/008-posthog-telemetry/contracts/telemetry-events.md`: drops unknown events/properties, strips exception messages, rejects Gujarati/Devanagari text. Pure Kotlin. |
| `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/FailureCategories.kt` | Failure categories (research R6) from exception type, HTTP status and Google's `error.status` / `details[].reason`. |
| `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/PostHogTelemetry.kt` | The only file importing `com.posthog`: SDK config (US host, no person profiles, no replay/lifecycle/screen/push events, crash capture on) and `beforeSend` = `TelemetrySchema.sanitize`. |
| `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/NoOpTelemetry.kt` | Telemetry off (no token, or setup failed). |
| `android/app/src/debug/java/com/mananpatel/voicebridge/telemetry/DebugTools.kt` | Debug builds: `crashTest()` throws (long-press the title) to test crash reporting. |
| `android/app/src/release/java/com/mananpatel/voicebridge/telemetry/DebugTools.kt` | Release builds: `crashTest()` does nothing. |
| `android/app/src/test/java/com/mananpatel/voicebridge/telemetry/TelemetrySchemaTest.kt` | JVM tests: allowlist, exception message strip, script-character rejection, contract coverage (FR-005, FR-006). |
| `android/app/src/test/java/com/mananpatel/voicebridge/telemetry/FailureCategoriesTest.kt` | JVM tests: one case per failure-category rule (research R6). |
| `android/app/src/main/java/com/mananpatel/voicebridge/AudioRecorder.kt` | **AudioRecord wrapper**: captures PCM at 16 kHz/16-bit/mono, writes WAV file with header. |
| `android/app/src/main/java/com/mananpatel/voicebridge/AudioPlayer.kt` | **MediaPlayer wrapper**: plays back the recorded WAV file. |
| `android/app/src/main/java/com/mananpatel/voicebridge/SttService.kt` | **STT client**: strips WAV header, base64-encodes PCM, POSTs to GCP STT v1 (`gu-IN`). |
| `android/app/src/main/java/com/mananpatel/voicebridge/TranslationService.kt` | **Translation client**: POSTs text to GCP Cloud Translation v2 (`gu` -> `en`); same API key as STT. |
| `android/app/src/main/java/com/mananpatel/voicebridge/AndroidClientHeaders.kt` | Adds `X-Android-Package` / `X-Android-Cert` to Google API requests, so the key's Android-app restriction accepts them. |
| `android/app/src/main/AndroidManifest.xml` | Declares `RECORD_AUDIO` + `INTERNET` permissions; `VoiceBridgeApp` application class; launcher activity. |
| `android/app/src/main/res/values/strings.xml` | App string resources. |
| `android/app/src/main/res/values/themes.xml` | Minimal Material Light NoActionBar theme for Compose. |
| `android/app/build.gradle.kts` | App-level build config: `GCP_STT_API_KEY` and per-build-type `POSTHOG_TOKEN` from `local.properties` (empty defaults), version from `RELEASE_TAG`, CI-only release signing, `.debug` suffix, lint as a gate. |
| `android/app/proguard-rules.pro` | Release ProGuard rules (debug builds skip ProGuard). |
| `android/build.gradle.kts` | Root build file; declares AGP 9.1.1 + Kotlin 2.0.21 plugin versions. |
| `android/settings.gradle.kts` | Declares project name and `:app` module. |
| `android/gradle.properties` | JVM heap, AndroidX flag, Kotlin code style. |
| `android/gradle/wrapper/gradle-wrapper.properties` | Pins Gradle 9.3.1 distribution URL. |
| `android/local.properties.template` | Documents `local.properties` keys (`sdk.dir`, `GCP_STT_API_KEY`, `POSTHOG_TOKEN_DEBUG`, `POSTHOG_TOKEN_RELEASE`); gitignored original. |
| `android/.gitignore` | Excludes `local.properties`, build outputs, IDE files. |
| `.github/workflows/android-ci.yml` | **CI gate**: unit tests, lint, debug build and the release-kit pin check on PRs, `main` and `v*` branches. No secrets. |
| `.github/workflows/android-debug-build.yml` | **Debug APK link**: on pushes to `v*` branches that change the app, replaces the pre-release `debug-vX.Y.Z` with a new debug APK. No GCP key. |
| `.github/workflows/android-release.yml` | **Release**: on `v*` tags, signed release APK + emulator smoke test → GitHub pre-release (rc) or promotion of the rc's APK (final). |
| `.github/release-checklist.md` | On-phone checks before `release.py final`; copied into each pre-release's notes. |
| `.github/pull_request_template.md` | PR template (vendored from mananutils-platform). |
| `scripts/release.py`, `scripts/test_release.py` | Release kit (vendored, don't edit): `rc` / `final` / `cleanup` tag commands and their tests. |
| `scripts/release.pin` | Source commit + SHA-256 of the vendored kit; CI checks the copies against it. |
| `CLAUDE.md` | Agent entry point: dev loop, release commands, pointers to GEMINI.md and the runbook. |
| `CHANGELOG.md` | Version history (Keep-a-Changelog format), one entry per version on its branch before the first rc. |
| `docs/architecture_overview.html` | **Visual Guide**: 1-page HTML overview of the framework. (Excluded from `verify_structure.py` checks) |
| `Function_Mapping.md` | **Traceability Map**: Correlates client components with backend pipeline endpoints. (Rows are reserved-for-future-backend placeholders until the first backend ships.) |

## Pipeline Stage Registry

| Stage | Role | Provider Interface | Current Implementation |
| :--- | :--- | :--- | :--- |
| Audio Capture | Microphone input / audio stream ingestion | `AudioCapture` | `AudioRecorder.kt` (PCM 16-bit/16kHz/mono → WAV) |
| STT | Speech-to-Text transcription | `STTProvider` | `SttService.kt` (GCP STT v1, `gu-IN`) |
| Translation | Source-language text → target-language text | `TranslationProvider` | `TranslationService.kt` (GCP Cloud Translation v2, `gu`→`en`) |
| LLM | Language model reasoning & response generation | `LLMProvider` | TBD |
| TTS | Text-to-Speech synthesis | `TTSProvider` | TBD |
| Audio Output | Speaker output / audio stream egress | `AudioOutput` | `AudioPlayer.kt` (MediaPlayer) |
| Telemetry (cross-cutting) | Crash, failure and latency reports, numbers and codes only | `Telemetry` | `PostHogTelemetry.kt` (PostHog Cloud US), `NoOpTelemetry.kt` |

## Latency Budget

Measured, not estimated: every completed stage sends `stage_completed` with `duration_ms`
(spec 008, v0.2.0). Record: Stop → WAV ready; transcribe and translate: tap → result shown.
P50/P95 per stage and version: the "Stage latency" dashboard in the PostHog projects
(`specs/008-posthog-telemetry/contracts/dashboards.md`). Add a stage's numbers here once it
has 20+ runs on the test phone.

| Stage | P50 | P95 | Source |
| :--- | :--- | :--- | :--- |
| Record (Stop → ready) | TBD | TBD | dashboard, first v0.2.0 rc |
| Transcribe (GCP STT v1) | TBD | TBD | dashboard, first v0.2.0 rc |
| Translate (GCP Translation v2) | TBD | TBD | dashboard, first v0.2.0 rc |

## Changelog

| Date | Action | Files Affected | Summary |
| :--- | :--- | :--- | :--- |
| 2026-06-15 | INITIALIZE | `Project_Structure.md`, `GEMINI.md`, `README.md`, `.gitignore`, `LICENSE`, `PATTERNS.md`, `Function_Mapping.md`, `requirements.txt`, `scripts/README.md`, `scripts/generate_bootstrap_prompt.py`, `scripts/optimize_changelog.py`, `scripts/update_getting_started.py`, `scripts/verify_structure.py`, `bruno/README.md`, `bruno/collections/.gitkeep`, `terraform/README.md`, `terraform/environments/.gitkeep`, `terraform/modules/.gitkeep` | **V0.0.1 Baseline**: Director Layer operational. Voice pipeline constitution, pattern registry, and agentic skills scaffolded. Ready for autonomous vibe coding. |
| 2026-06-15 | ADD | `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/gradle.properties`, `android/gradle/wrapper/gradle-wrapper.properties`, `android/gradle/wrapper/gradle-wrapper.jar`, `android/gradlew`, `android/gradlew.bat`, `android/local.properties.template`, `android/.gitignore`, `android/app/build.gradle.kts`, `android/app/proguard-rules.pro`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/java/com/mananpatel/voicebridge/MainActivity.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/MainViewModel.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/AudioRecorder.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/AudioPlayer.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/SttService.kt`, `android/app/src/main/res/values/strings.xml`, `android/app/src/main/res/values/themes.xml` | **V0.0.2 Chunk 0+1**: Android app skeleton (Kotlin/Compose, AGP 9.1.1, Gradle 9.3.1). Chunk 0: AudioRecord->WAV pipeline, mic permission flow, record/stop/play UI. Chunk 1: GCP STT v1 REST integration (gu-IN, LINEAR16), API key injected via buildConfigField, full error surfacing. |
| 2026-06-15 | ADD | `android/scripts/smoke-test.ps1`, `android/scripts/install-hooks.ps1`, `android/scripts/hooks/post-commit`, `CHANGELOG.md` | **V0.0.3 CI/CD**: Saraswati-pattern smoke test (build gate, UIAutomator UI drive, screenshot-per-step, crash scan, auto-merge flag). Post-commit hook auto-merges vX.Y.Z branch to main when CHANGELOG.md is updated and tests pass. `install-hooks.ps1` bootstraps hooks on fresh clone. |
| 2026-06-15 | UPDATE | `android/app/build.gradle.kts`, `PATTERNS.md`, `Project_Structure.md` | Added lint{} block (abortOnError=false, HTML report); added Git Workflow and Smoke Test patterns; updated architecture map with new files. |
| 2026-06-15 | ADD | `android/app/src/main/java/com/mananpatel/voicebridge/TranslationService.kt` | **V0.0.4 Chunk 2**: GCP Cloud Translation v2 REST client (`gu`→`en`); same GCP project/key as STT; editable transcript field in UI; Translate (English) button; translation result card; smoke test translate step. |
| 2026-06-15 | UPDATE | `android/app/src/main/java/com/mananpatel/voicebridge/MainViewModel.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/MainActivity.kt`, `android/app/build.gradle.kts`, `android/scripts/smoke-test.ps1`, `CHANGELOG.md` | v0.0.4: translation state + actions in ViewModel; editable OutlinedTextField + Translate button + translation card in UI; version bump; smoke test translate flow. |
| 2026-07-05 | ADD | `.specify/`, `.claude/`, `.gemini/`, `GEMINI.md`, `PATTERNS.md`, `Project_Structure.md`, `README.md`, `scripts/verify_structure.py` | **v0.0.5 — GitHub Spec Kit adoption (dev tooling, $0/mo).** Initialized Spec Kit (Specify CLI v0.12.5) with Claude Code (skills, `/speckit-*`) and Gemini CLI (commands, `/speckit.*`) integrations. Seeded `.specify/memory/constitution.md` as a distillation of GEMINI.md + PATTERNS.md (GEMINI.md remains supreme). Codified the Spec-Driven Feature Workflow: the specify→clarify→plan→tasks→implement chain is the concrete implementation of the 80/20 planning phase, with durable artifacts in `specs/NNN-*/`. Tooling-only change — no infra, no cost. Also fixed `verify_structure.py` to skip gitignored local Android build outputs (`android/.gradle/`, `android/app/build/`, `android/local.properties`) so the gate passes on machines with local builds. |
| 2026-07-05 | ADD | `specs/001-agentic-framework-governance/`, `specs/002-voice-capture-playback/`, `specs/003-gujarati-stt/`, `specs/004-gujarati-english-translation/`, `specs/005-release-gate-automation/`, `CHANGELOG.md`, `Project_Structure.md` | **v0.0.6 — retro-spec conversion (docs only).** As-built Spec Kit sets for all delivered capabilities: 001 AVF governance + Spec Kit adoption (v0.0.1, v0.0.5), 002 voice capture & playback / Chunk 0 (v0.0.2), 003 Gujarati STT / Chunk 1 (v0.0.2), 004 Gujarati→English translation / Chunk 2 (v0.0.4), 005 release gate automation (v0.0.3 + 88ac97a). Full-7 artifacts per set, tasks marked [X] as-built with shipping versions, open gaps kept [ ]. No app code changes. |
| 2026-07-05 | UPDATE | `CHANGELOG.md`, `README.md`, `Project_Structure.md`, `Function_Mapping.md`, `specs/001-agentic-framework-governance/tasks.md`, `specs/005-release-gate-automation/tasks.md` | **v0.0.7 — docs drift fixes (docs only).** Added missing historical `[0.0.5]` changelog entry (005/T015) + `[0.0.7]` entry; README no longer claims the Gradle wrapper is uncommitted (wrapper IS tracked; copy-from-Saraswati bootstrap removed); ghost map rows removed (`GEMINI_Getting_Started.md`, `bootstrap_prompts/` — 001/T017); `Function_Mapping.md` placeholder rows annotated reserved-for-future-backend (001/T018). No app code changes, $0/mo. |
| 2026-07-13 | ADD | `.claude/skills/voicebridge-*/` (14 skill dirs), `specs/006-skill-library-distillation/`, `CHANGELOG.md`, `Project_Structure.md` | **v0.0.8 — agent skill library (docs+tooling only, $0/mo).** 14 `voicebridge-*` repo-discipline skills under `.claude/skills/` (runbooks for change control, debugging, release gate, build/env, diagnostics with executable `inspect_wav.py`/`grab_diag.ps1`, validation, docs, GCP/audio references, failure archaeology, Chunk-3 voice-clone-TTS campaign, research frontier), authored by parallel agents + 3-lens review (30 findings, all 19 blocking/important fixed — incl. the PowerShell 5.1 `exec-out >` binary-corruption trap). As-built spec set `specs/006-*`. Skill dirs mapped at directory level per the `.claude/` map row. No app code changes. |
| 2026-07-19 | ADD | `.claude/settings.json`, `.claude/session-setup.sh`, `.claude/cloud-setup.sh`, `.gitattributes`, `CHANGELOG.md`, `Project_Structure.md` | **v0.0.9 — Claude Code cloud/session config (dev tooling only, $0/mo).** SessionStart hook + idempotent per-session bootstrap (`session-setup.sh`: generates gitignored `android/local.properties` from env vars only when absent, then pip deps) + one-time cloud environment setup script (`cloud-setup.sh`: JDK 17, Android SDK 35, Gradle pre-warm; network allowlist documented). `.gitattributes` forces LF on `*.sh`. Decision: cloud sandboxes verify build+lint only — the emulator release gate stays local. No app code changes. |
| 2026-07-13 | UPDATE | `android/build.gradle.kts`, `android/app/build.gradle.kts`, `android/scripts/smoke-test.ps1`, `CHANGELOG.md`, `Project_Structure.md`, `specs/006-skill-library-distillation/` | **v0.0.8 (cont.) — gate-surfaced fixes.** Committed the AGP 9 built-in-Kotlin migration (standalone `org.jetbrains.kotlin.android` + `kotlinOptions` removed; committed HEAD was unbuildable without it — `Cannot add extension with name 'kotlin'`). Smoke test: `Get-EffectiveButtonNode` resolves Compose enabled state from the clickable parent node (dump splits buttons into clickable View parent + always-enabled TextView child). Incident INC-6 in `voicebridge-failure-archaeology`; as-built record 006/T028–T031. |
| 2026-10-21 | ADD | `.github/workflows/android-ci.yml`, `.github/workflows/android-release.yml`, `.github/release-checklist.md`, `.github/pull_request_template.md`, `scripts/release.py`, `scripts/test_release.py`, `scripts/release.pin`, `android/app/src/main/java/com/mananpatel/voicebridge/AndroidClientHeaders.kt`, `CLAUDE.md`, `specs/007-android-release-track/` | **v0.1.0 — Android release track.** Adopted the mananutils-platform Android release process (kit at 42e80af): CI on PRs, signed pre-release APKs on rc tags, promotion on final. Version from the tag, `.debug` build, lint as a gate, API key restriction headers, STT phrase hints. |
| 2026-10-21 | REMOVE | `android/scripts/smoke-test.ps1`, `android/scripts/install-hooks.ps1`, `android/scripts/hooks/post-commit` | **v0.1.0 — retired the Windows PowerShell gate** (smoke test + auto-merge + push on CHANGELOG commits), replaced by the CI and release workflows above. |
| 2026-10-21 | UPDATE | `.claude/session-setup.sh`, `.claude/skills/voicebridge-diagnostics-and-tooling/scripts/grab_diag.ps1`, `README.md`, `scripts/README.md`, `CLAUDE.md`, `CHANGELOG.md`, `specs/007-android-release-track/` | **v0.1.1 — housekeeping.** Session setup uses a project `.venv` (no system pip on Debian 12+); `grab_diag.ps1` defaults to the `.debug` package; docs run scripts with `.venv/bin/python`; spec 007 closed. No app code changes. |
| 2026-12-15 | ADD | `android/app/src/main/java/com/mananpatel/voicebridge/VoiceBridgeApp.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/GcpError.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/Telemetry.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/TelemetrySchema.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/FailureCategories.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/PostHogTelemetry.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/telemetry/NoOpTelemetry.kt`, `android/app/src/debug/java/com/mananpatel/voicebridge/telemetry/DebugTools.kt`, `android/app/src/release/java/com/mananpatel/voicebridge/telemetry/DebugTools.kt`, `android/app/src/test/java/com/mananpatel/voicebridge/telemetry/TelemetrySchemaTest.kt`, `android/app/src/test/java/com/mananpatel/voicebridge/telemetry/FailureCategoriesTest.kt` | **v0.2.0 (spec 008, US1) — telemetry: crashes and failed stages.** PostHog behind the `Telemetry` interface; allowlist `beforeSend`; failure categories; debug crash test. First JVM unit tests in the repo. |
| 2026-12-15 | UPDATE | `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`, `android/local.properties.template`, `android/app/src/main/java/com/mananpatel/voicebridge/MainActivity.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/MainViewModel.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/SttService.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/TranslationService.kt`, `PATTERNS.md`, `README.md`, `CLAUDE.md`, `Function_Mapping.md`, `CHANGELOG.md`, `specs/008-posthog-telemetry/tasks.md` | **v0.2.0 (spec 008, US1)**: PostHog dependency + per-build-type token, JUnit; services throw `StageException` with a category; ViewModel run id + `stageFailed`; title long-press crash test (debug). Agents may now run `release.py rc`. |
| 2026-12-15 | UPDATE | `android/app/src/main/java/com/mananpatel/voicebridge/AudioRecorder.kt`, `android/app/src/main/java/com/mananpatel/voicebridge/MainViewModel.kt`, `Project_Structure.md`, `PATTERNS.md`, `Function_Mapping.md`, `CHANGELOG.md`, `specs/008-posthog-telemetry/tasks.md` | **v0.2.0 (spec 008, US2) — stage latency.** `AudioRecorder.stop()` returns a `Deferred` completed when the WAV header is written (no cancel); the ViewModel sends `stage_completed` with `duration_ms`, `audio_ms`, `bytes_sent`, `chars_sent`, `input_source`. Latency Budget section added. |
| 2026-12-16 | UPDATE | `.github/workflows/android-release.yml`, `android/local.properties.template`, `README.md`, `PATTERNS.md`, `CHANGELOG.md`, `specs/008-posthog-telemetry/spec.md`, `specs/008-posthog-telemetry/research.md`, `specs/008-posthog-telemetry/quickstart.md`, `specs/008-posthog-telemetry/tasks.md` | **v0.2.0 (spec 008)**: one PostHog project on the free plan (both build types, `build_type` filter); release workflow reads the token from the repository variable `POSTHOG_TOKEN`. T004 done. |
| 2026-12-16 | UPDATE | `PATTERNS.md`, `CHANGELOG.md` | **v0.2.0**: threat model for keys inside the APK; stage 1 cost guardrails (GCP budget alert, quota caps, PostHog billing) done by the owner in the consoles; stage 2 family-only backend relay planned as its own spec before the family rollout. |
| 2026-12-16 | UPDATE | `PATTERNS.md`, `specs/007-android-release-track/tasks.md` | The "VoiceBridge Android" API key lives in GCP project `manan-karkhana` (007/T011 had recorded "mananutils"). |
| 2026-12-25 | ADD | `.github/workflows/android-debug-build.yml` | **v0.2.0 — debug APK link.** Pushes to a version branch publish the debug APK as the pre-release `debug-vX.Y.Z`, for testing from the phone without adb. |
| 2026-12-25 | UPDATE | `CLAUDE.md`, `PATTERNS.md`, `README.md`, `CHANGELOG.md` | **v0.2.0**: documented the debug APK link. |
