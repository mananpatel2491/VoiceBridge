# Feature Specification: Two-Way Spoken Translation (standard voice)

**Feature Branch**: `v0.3.0`

**Created**: 2026-12-25

**Status**: Implemented; phone test pending (light spec: scope chosen by the owner on 2026-12-25)

**Input**: "create v0.3.0 and start two-way translation with standard voice"

## Why

Up to v0.1.1 the app gave English text for Gujarati speech, one button press per step. A
4-year-old can't read it, and there was no way back to Gujarati. This version makes one turn of a
conversation work in both directions: tap, speak, tap, hear the translation.

It is cut from `main`, not from `v0.2.0`: telemetry (spec 008) is parked and ships after this
version under a higher number (Android refuses a lower version over a higher one). The cloned voice
(Chunk 3) and its recordings of the parents are not needed here.

## User stories

1. **Gujarati to English (P1)**: a grandparent taps "ગુજરાતી બોલો", speaks and taps Stop. The app
   shows what it heard and the English translation, and speaks the English.
2. **English to Gujarati (P1)**: the child taps "Speak English", speaks and taps Stop. The app
   shows and speaks the Gujarati.
3. **Correct or type (P2)**: the user edits what was heard, or types without recording. The app
   finds the direction from the script and translates on request.
4. **No voice on the phone (P2)**: the translation still shows as text, and the app says which
   voice is missing and opens the voice installer.

## Requirements

- **FR-001**: Stop starts transcription, translation and speech without another tap.
- **FR-002**: Both directions: `gu-IN` ↔ `en-US` for speech, `gu` ↔ `en` for translation.
- **FR-003**: Speech uses the phone's own text-to-speech engine: no API key, no cost.
- **FR-004**: STT, translation, speech and recording are behind interfaces (`Providers.kt`), so a
  cloned voice can replace the standard one without changing the ViewModel.
- **FR-005**: Transcription starts only when the WAV file is complete.
- **FR-006**: Recording stops by itself after 55 s, because GCP STT v1's synchronous call refuses
  audio of more than about one minute. What was said until then is translated.
- **FR-007**: Starting to record silences speech and playback first.
- **FR-008**: "No speech heard" is a message. It is never translated.
- **FR-009**: Each failure keeps what already succeeded; "Try again" reuses the recording.

## Out of scope

Voice cloning, telemetry, streaming, audio inside a WhatsApp call (Chunk 4), and translation
quality for Amdavadi slang (next: compare Google Translate with Gemini on real phrases).

## Known limits

- Gujarati typed in Latin letters ("kem cho") is treated as English.
- Not confirmed: that the test phone's engine has a Gujarati voice, and how well STT understands
  a 4-year-old. Both are in the phone checklist.

## Success criteria

- **SC-001**: On the test phone, one spoken sentence in each direction gives the translation as
  text and as speech, with two taps.
- **SC-002**: With no network, a clear error shows, and "Try again" works once it is back.
