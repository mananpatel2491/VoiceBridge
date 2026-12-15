# Full-Stack Function Mapping: VoiceBridge

This document maps client/frontend components to their respective backend pipeline endpoints. Maintain this file to ensure architectural traceability across the voice pipeline.

> **Status (v0.0.7): reserved for future backend.** No backend/API exists yet — the app
> currently calls GCP STT/Translation REST APIs directly from the device. The rows below
> are illustrative placeholders (italicized) reserved for the future backend; none of the
> endpoints or `.bru` contracts exist today. Replace with real rows when the first
> backend/API ships, per the maintenance rules.

| Client / Component | Action | Backend Endpoint / Pipeline Stage | Documentation/Contract |
| :--- | :--- | :--- | :--- |
| *VoiceClient (WebSocket)* | *Stream audio frames* | *POST /api/v1/pipeline/stream (STT → LLM → TTS)* — *reserved (N/A today)* | *bruno/collections/pipeline/stream.bru (reserved)* |
| *VoiceClient (REST)* | *Single-shot transcribe* | *POST /api/v1/stt/transcribe* — *reserved (N/A today)* | *bruno/collections/stt/transcribe.bru (reserved)* |
| *VoiceClient (REST)* | *Single-shot synthesize* | *POST /api/v1/tts/synthesize* — *reserved (N/A today)* | *bruno/collections/tts/synthesize.bru (reserved)* |
| *AdminUI* | *Health check* | *GET /api/v1/health* — *reserved (N/A today)* | *bruno/collections/health/health_check.bru (reserved)* |

## Telemetry calls (v0.2.0, spec 008)

The app reports pipeline stages to PostHog Cloud US through `Telemetry`; the wire format is
`specs/008-posthog-telemetry/contracts/telemetry-events.md`.

| Client / Component | Action | Telemetry event | Contract |
| :--- | :--- | :--- | :--- |
| `MainViewModel.startRecording` | Recording could not start | `stage_failed` (`record`, `device_mic`) | telemetry-events.md |
| `MainViewModel.transcribe` | No key, no speech, or STT error | `stage_failed` (`transcribe`, `gcp_stt_v1`) | telemetry-events.md |
| `MainViewModel.translate` | No key or Translation error | `stage_failed` (`translate`, `gcp_translate_v2`) | telemetry-events.md |
| `MainViewModel.stopRecording` | WAV header written | `stage_completed` (`record`: `duration_ms`, `audio_ms`) | telemetry-events.md |
| `MainViewModel.transcribe` | Transcript shown | `stage_completed` (`transcribe`: `duration_ms`, `audio_ms`, `bytes_sent`) | telemetry-events.md |
| `MainViewModel.translate` | Translation shown | `stage_completed` (`translate`: `duration_ms`, `chars_sent`, `input_source`) | telemetry-events.md |
| PostHog SDK (uncaught exception) | App crash | `$exception` (message removed) | telemetry-events.md |

## Maintenance Rules
1. **Add**: When creating a new endpoint, pipeline stage, or client connection.
2. **Update**: When an endpoint signature, audio format contract, or data structure changes.
3. **Delete**: When a feature is decommissioned.
4. **Audit**: Run regular cross-checks to ensure no "Ghost Endpoints" exist.
