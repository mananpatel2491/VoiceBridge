# Tasks: Two-Way Spoken Translation

- [X] T001 `Languages.kt`: `Language`, `Direction`, direction from typed text (+ `DirectionTest`)
- [X] T002 `Providers.kt`: interfaces for recording, STT, translation and speech
- [X] T003 `SttService.kt`, `TranslationService.kt`: language and direction parameters
- [X] T004 `AudioRecorder.kt`: `stop()` returns "WAV ready" (taken from `v0.2.0`; a write error is
      now a failed recording instead of a crash)
- [X] T005 `AndroidTts.kt`: the phone's text-to-speech; `<queries>` in the manifest (Android 11+)
- [X] T006 `MainViewModel.kt`: one automatic turn, retry, 55 s limit (+ `MainViewModelTest`)
- [X] T007 `MainActivity.kt`: one button per speaker, translation card, missing-voice card
- [X] T008 Docs, release checklist
- [ ] T009 Owner: `.github/release-checklist.md` on the phone with the release candidate
- [ ] T010 Later: compare Google Translate with Gemini on real family phrases (own spec)
