package com.mananpatel.voicebridge

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mananpatel.voicebridge.telemetry.Failure
import com.mananpatel.voicebridge.telemetry.FailureCategories
import com.mananpatel.voicebridge.telemetry.FailureCategory
import com.mananpatel.voicebridge.telemetry.InputSource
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

    // Whether the transcript field was filled by speech recognition in this run
    // (translate's input_source; later edits are not tracked).
    private var transcriptFromStt = false

    private fun reportCompleted(
        run: String,
        stage: Stage,
        provider: Provider,
        startedAt: Long,
        audioMs: Long? = null,
        bytesSent: Long? = null,
        charsSent: Long? = null,
        inputSource: InputSource? = null,
    ) {
        telemetry.stageCompleted(
            StageReport(
                run, stage, provider,
                durationMs = clock() - startedAt,
                audioMs = audioMs, bytesSent = bytesSent, charsSent = charsSent,
                inputSource = inputSource,
            )
        )
    }

    /** Reports a failed stage. The error card is unchanged; only the category is sent. */
    private fun reportFailure(
        run: String,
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
            StageReport(run, stage, provider, durationMs = clock() - startedAt, failure = f)
        )
    }

    fun startRecording(outputFile: File) {
        val startedAt = clock()
        val run = newRun()
        transcriptFromStt = false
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
            reportFailure(run, Stage.RECORD, Provider.DEVICE_MIC, startedAt, e)
            _uiState.update { it.copy(errorMessage = e.message ?: "Failed to start recording.") }
        }
    }

    fun stopRecording() {
        val stoppedAt = clock()
        val run = currentRun()
        val ready = recorder.stop()
        // Record stage: Stop -> WAV header written. Audio length from the data size.
        if (ready != null) {
            viewModelScope.launch {
                runCatching { ready.await() }.fold(
                    onSuccess = { pcmBytes ->
                        reportCompleted(
                            run, Stage.RECORD, Provider.DEVICE_MIC, stoppedAt,
                            audioMs = pcmBytes / AudioRecorder.BYTES_PER_MS,
                        )
                    },
                    onFailure = { e -> reportFailure(run, Stage.RECORD, Provider.DEVICE_MIC, stoppedAt, e) },
                )
            }
        }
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
        val run = currentRun()
        if (apiKey.isBlank()) {
            reportFailure(
                run, Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt, null, Failure(FailureCategory.NO_KEY)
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
        transcriptFromStt = false
        // What SttService uploads: the PCM after the 44-byte WAV header.
        val pcmBytes = (file.length() - 44).coerceAtLeast(0)
        viewModelScope.launch {
            SttService.transcribe(file, apiKey).fold(
                onSuccess = { text ->
                    if (text.isBlank()) {
                        reportFailure(
                            run, Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt, null,
                            Failure(FailureCategory.NO_SPEECH),
                        )
                    } else {
                        transcriptFromStt = true
                        reportCompleted(
                            run, Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt,
                            audioMs = pcmBytes / AudioRecorder.BYTES_PER_MS,
                            bytesSent = pcmBytes,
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
                    reportFailure(run, Stage.TRANSCRIBE, Provider.GCP_STT_V1, startedAt, e)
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
        val run = currentRun()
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
                    reportCompleted(
                        run, Stage.TRANSLATE, Provider.GCP_TRANSLATE_V2, startedAt,
                        charsSent = text.length.toLong(),
                        inputSource = if (transcriptFromStt) InputSource.TRANSCRIPT else InputSource.TYPED,
                    )
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            translatedText = translated,
                            statusMessage = "Translation complete.",
                        )
                    }
                },
                onFailure = { e ->
                    reportFailure(run, Stage.TRANSLATE, Provider.GCP_TRANSLATE_V2, startedAt, e)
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
