package com.mananpatel.voicebridge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class RecordingState { IDLE, RECORDING, STOPPED }

data class UiState(
    val direction: Direction = Direction.GUJARATI_TO_ENGLISH,
    val recordingState: RecordingState = RecordingState.IDLE,
    val hasRecording: Boolean = false,
    val isTranscribing: Boolean = false,
    val transcript: String = "",
    val isTranslating: Boolean = false,
    val translatedText: String = "",
    val isSpeaking: Boolean = false,
    /** The language the phone has no voice for, when the last speak needed it. */
    val missingVoice: Language? = null,
    val statusMessage: String = "Tap your language and speak.",
    val errorMessage: String? = null,
) {
    val isBusy: Boolean get() = isTranscribing || isTranslating
    val isRecording: Boolean get() = recordingState == RecordingState.RECORDING
}

/**
 * One turn of the conversation: record -> transcribe -> translate -> speak. Stop starts the
 * rest by itself. Each later step can also be repeated alone (retry, corrected text, speak again).
 */
class MainViewModel(
    private val recordingFile: File,
    private val apiKey: String,
    private val tts: TtsProvider,
    private val recorder: AudioCapture = AudioRecorder(),
    private val stt: SttProvider = SttService,
    private val translator: TranslationProvider = TranslationService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    private val player = AudioPlayer()
    private var speakJob: Job? = null
    private var recordingLimitJob: Job? = null

    fun startRecording(direction: Direction) {
        val state = _uiState.value
        if (state.isBusy || state.isRecording) return
        // Silence first, or the microphone records our own output.
        stopSpeaking()
        player.stop()
        try {
            recorder.start(recordingFile)
        } catch (e: Exception) {
            _uiState.update { it.copy(errorMessage = e.message ?: "Failed to start recording.") }
            return
        }
        _uiState.update {
            it.copy(
                direction = direction,
                recordingState = RecordingState.RECORDING,
                statusMessage = "Listening... tap Stop when done.",
                transcript = "",
                translatedText = "",
                missingVoice = null,
                errorMessage = null,
            )
        }
        recordingLimitJob = viewModelScope.launch {
            delay(MAX_RECORDING_MS)
            stopRecording()
        }
    }

    fun stopRecording() {
        if (!_uiState.value.isRecording) return
        val ready = recorder.stop()
        _uiState.update {
            it.copy(
                recordingState = RecordingState.STOPPED,
                hasRecording = true,
                isTranscribing = true,
                statusMessage = "Writing down what was said...",
            )
        }
        viewModelScope.launch {
            try {
                ready?.await() // the WAV is complete only now
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        hasRecording = false,
                        isTranscribing = false,
                        errorMessage = e.message ?: "The recording could not be saved.",
                        statusMessage = "Recording failed.",
                    )
                }
                return@launch
            }
            transcribeThenTranslate()
        }
        // Last: this may be running inside that job (the time limit).
        recordingLimitJob?.cancel()
    }

    /** Transcribes the last recording again (after a network error, for example). */
    fun retryRecording() {
        val state = _uiState.value
        if (!state.hasRecording || state.isBusy || state.isRecording) return
        stopSpeaking()
        _uiState.update { it.copy(isTranscribing = true) }
        viewModelScope.launch { transcribeThenTranslate() }
    }

    private suspend fun transcribeThenTranslate() {
        val direction = _uiState.value.direction
        _uiState.update {
            it.copy(
                isTranscribing = true,
                transcript = "",
                translatedText = "",
                errorMessage = null,
                statusMessage = "Writing down what was said...",
            )
        }
        stt.transcribe(recordingFile, direction.source, apiKey).fold(
            onSuccess = { text ->
                if (text.isBlank()) {
                    _uiState.update {
                        it.copy(isTranscribing = false, statusMessage = "No speech heard. Try again.")
                    }
                } else {
                    // One update: no moment between the stages when the buttons are enabled.
                    _uiState.update {
                        it.copy(isTranscribing = false, isTranslating = true, transcript = text)
                    }
                    translateThenSpeak(text, direction)
                }
            },
            onFailure = { e ->
                _uiState.update {
                    it.copy(
                        isTranscribing = false,
                        errorMessage = e.message ?: e.toString(),
                        statusMessage = "Transcription failed.",
                    )
                }
            },
        )
    }

    /** The user corrected or typed the text: the old translation no longer belongs to it. */
    fun onTranscriptEdited(text: String) {
        stopSpeaking()
        _uiState.update {
            it.copy(
                transcript = text,
                translatedText = "",
                direction = Direction.ofTypedText(text) ?: it.direction,
            )
        }
    }

    fun translate() {
        val state = _uiState.value
        val text = state.transcript.trim()
        if (text.isEmpty() || state.isBusy || state.isRecording) return
        stopSpeaking()
        _uiState.update { it.copy(isTranslating = true) }
        viewModelScope.launch { translateThenSpeak(text, state.direction) }
    }

    private suspend fun translateThenSpeak(text: String, direction: Direction) {
        _uiState.update {
            it.copy(
                isTranslating = true,
                translatedText = "",
                errorMessage = null,
                statusMessage = "Translating to ${direction.target.displayName}...",
            )
        }
        translator.translate(text, direction, apiKey).fold(
            onSuccess = { translated ->
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        translatedText = translated,
                        statusMessage = "Translation complete.",
                    )
                }
                speakTranslation()
            },
            onFailure = { e ->
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        errorMessage = e.message ?: e.toString(),
                        statusMessage = "Translation failed.",
                    )
                }
            },
        )
    }

    fun speakTranslation() {
        val state = _uiState.value
        if (state.translatedText.isBlank() || state.isRecording) return
        stopSpeaking()
        player.stop()
        val language = state.direction.target
        _uiState.update { it.copy(isSpeaking = true, missingVoice = null) }
        speakJob = viewModelScope.launch {
            val result = tts.speak(state.translatedText, language)
            _uiState.update {
                it.copy(
                    isSpeaking = false,
                    missingVoice = language.takeIf { result == SpeechResult.VOICE_MISSING },
                    statusMessage = when (result) {
                        SpeechResult.SPOKEN -> "Tap your language and speak."
                        SpeechResult.VOICE_MISSING -> "Translated, but not spoken."
                        SpeechResult.FAILED -> "Translated, but the phone could not speak it."
                    },
                )
            }
        }
    }

    fun stopSpeaking() {
        speakJob?.cancel()
        speakJob = null
        _uiState.update { it.copy(isSpeaking = false) }
    }

    fun playRecording() {
        stopSpeaking()
        player.play(
            file = recordingFile,
            onComplete = {
                _uiState.update { it.copy(statusMessage = "Playback complete.") }
            },
            onError = { msg ->
                _uiState.update { it.copy(statusMessage = "Playback error.", errorMessage = msg) }
            },
        )
        _uiState.update { it.copy(statusMessage = "Playing...", errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        recorder.stop()
        player.stop()
        tts.shutdown()
    }

    companion object {
        /** GCP STT v1 rejects audio over about a minute; stop before that and keep the message. */
        const val MAX_RECORDING_MS = 55_000L
    }
}
