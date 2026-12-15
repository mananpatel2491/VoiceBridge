package com.mananpatel.voicebridge

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mananpatel.voicebridge.telemetry.Failure
import com.mananpatel.voicebridge.telemetry.FailureCategories
import com.mananpatel.voicebridge.telemetry.FailureCategory
import com.mananpatel.voicebridge.telemetry.NoOpTelemetry
import com.mananpatel.voicebridge.telemetry.Provider
import com.mananpatel.voicebridge.telemetry.Stage
import com.mananpatel.voicebridge.telemetry.StageException
import com.mananpatel.voicebridge.telemetry.StageReport
import com.mananpatel.voicebridge.telemetry.Telemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class RecordingState { IDLE, RECORDING, STOPPED }

data class UiState(
    val recordingState: RecordingState = RecordingState.IDLE,
    val hasRecording: Boolean = false,
    val isTranscribing: Boolean = false,
    val transcript: String = "",
    val isTranslating: Boolean = false,
    val translatedText: String = "",
    val statusMessage: String = "Tap Record to begin.",
    val errorMessage: String? = null,
)

class MainViewModel(
    private val telemetry: Telemetry = NoOpTelemetry,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    private val recorder = AudioRecorder()
    private val player = AudioPlayer()

    // PipelineRun (spec 008 data model): links the stages of one run in telemetry.
    // New on Record; new on Translate when there is none (typed text); a retry or
    // re-transcribe of the same recording keeps it.
    private var runId: String? = null

    private fun newRun(): String = UUID.randomUUID().toString().also { runId = it }

    private fun currentRun(): String = runId ?: newRun()

    /** Reports a failed stage. The error card is unchanged; only the category is sent. */
    private fun reportFailure(
        stage: Stage,
        provider: Provider,
        startedAt: Long,
        e: Throwable?,
        failure: Failure? = null,
    ) {
        val f = failure
            ?: (e as? StageException)?.failure
            ?: FailureCategories.categorize(e, null, null, emptyList(), stage)
        telemetry.stageFailed(
            StageReport(currentRun(), stage, provider, durationMs = clock() - startedAt, failure = f)
        )
    }

    fun startRecording(outputFile: File) {
        val startedAt = clock()
        newRun()
        try {
            recorder.start(outputFile)
            _uiState.update {
                it.copy(
                    recordingState = RecordingState.RECORDING,
                    statusMessage = "Recording... tap Stop when done.",
                    transcript = "",
                    translatedText = "",
                    errorMessage = null,
                )
            }
        } catch (e: Exception) {
            reportFailure(Stage.RECORD, Provider.DEVICE_MIC, startedAt, e)
            _uiState.update { it.copy(errorMessage = e.message ?: "Failed to start recording.") }
        }
    }

    fun stopRecording() {
        recorder.stop()
        _uiState.update {
            it.copy(
                recordingState = RecordingState.STOPPED,
                hasRecording = true,
                statusMessage = "Recording saved. Tap Play, Transcribe, or type directly.",
            )
        }
    }

    fun playRecording(file: File) {
        player.play(
            file = file,
            onComplete = {
                _uiState.update { it.copy(statusMessage = "Playback complete.") }
            },
            onError = { msg ->
                _uiState.update { it.copy(statusMessage = "Playback error.", errorMessage = msg) }
            },
        )
        _uiState.update { it.copy(statusMessage = "Playing...", errorMessage = null) }
    }

    fun transcribe(file: File, apiKey: String) {
        val startedAt = clock()
        if (apiKey.isBlank()) {
            reportFailure(
                Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt, null, Failure(FailureCategory.NO_KEY)
            )
            _uiState.update {
                it.copy(errorMessage = "GCP_STT_API_KEY is not set. See local.properties.template.")
            }
            return
        }
        _uiState.update {
            it.copy(
                isTranscribing = true,
                transcript = "",
                translatedText = "",
                errorMessage = null,
                statusMessage = "Sending to GCP Speech-to-Text...",
            )
        }
        viewModelScope.launch {
            SttService.transcribe(file, apiKey).fold(
                onSuccess = { text ->
                    if (text.isBlank()) {
                        reportFailure(
                            Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt, null,
                            Failure(FailureCategory.NO_SPEECH),
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isTranscribing = false,
                            transcript = text.ifBlank { "(No speech detected)" },
                            statusMessage = "Transcription complete.",
                        )
                    }
                },
                onFailure = { e ->
                    reportFailure(Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt, e)
                    _uiState.update {
                        it.copy(
                            isTranscribing = false,
                            errorMessage = e.message,
                            statusMessage = "Transcription failed.",
                        )
                    }
                },
            )
        }
    }

    // Called when the user edits the transcript field directly.
    // Clears the translation so stale output doesn't show for the new text.
    fun onTranscriptEdited(text: String) {
        _uiState.update { it.copy(transcript = text, translatedText = "") }
    }

    fun translate(apiKey: String) {
        val text = _uiState.value.transcript.trim()
        if (text.isEmpty()) return
        val startedAt = clock()
        currentRun()
        _uiState.update {
            it.copy(
                isTranslating = true,
                translatedText = "",
                errorMessage = null,
                statusMessage = "Sending to GCP Cloud Translation...",
            )
        }
        viewModelScope.launch {
            TranslationService.translate(text, apiKey).fold(
                onSuccess = { translated ->
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            translatedText = translated,
                            statusMessage = "Translation complete.",
                        )
                    }
                },
                onFailure = { e ->
                    reportFailure(Stage.TRANSLATE, Provider.GCP_TRANSLATE_V2, startedAt, e)
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            errorMessage = e.message,
                            statusMessage = "Translation failed.",
                        )
                    }
                },
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        recorder.stop()
        player.stop()
    }
}
