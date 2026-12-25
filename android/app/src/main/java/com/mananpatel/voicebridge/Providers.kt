package com.mananpatel.voicebridge

import kotlinx.coroutines.Deferred
import java.io.File

// The pipeline stages behind interfaces (PATTERNS.md §2), so a provider can be swapped
// (for example a cloned voice behind TtsProvider) and the ViewModel tested without a phone.

interface AudioCapture {
    fun start(outputFile: File)

    /** Completes with the PCM byte count when the WAV is ready; null if nothing was recording. */
    fun stop(): Deferred<Long>?
}

interface SttProvider {
    /** Success with an empty string means no speech was detected. */
    suspend fun transcribe(audioFile: File, language: Language, apiKey: String): Result<String>
}

interface TranslationProvider {
    suspend fun translate(text: String, direction: Direction, apiKey: String): Result<String>
}

enum class SpeechResult { SPOKEN, VOICE_MISSING, FAILED }

interface TtsProvider {
    /** Speaks [text] and returns when it ends. Cancelling the coroutine stops the speech. */
    suspend fun speak(text: String, language: Language): SpeechResult

    fun shutdown()
}
