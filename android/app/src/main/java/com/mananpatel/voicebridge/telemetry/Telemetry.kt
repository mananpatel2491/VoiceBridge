package com.mananpatel.voicebridge.telemetry

/**
 * App telemetry (spec 008). Business logic reports pipeline stages through this
 * interface only; PostHog sits behind it in [PostHogTelemetry] (PATTERNS: provider
 * interface). What may be sent is fixed by specs/008-posthog-telemetry/contracts/
 * telemetry-events.md and enforced by [TelemetrySchema]: numbers and codes only,
 * never audio, transcripts, translations, typed text or messages.
 */
interface Telemetry {
    fun stageCompleted(report: StageReport)
    fun stageFailed(report: StageReport)
}

enum class Stage(val label: String) {
    RECORD("record"),
    TRANSCRIBE("transcribe"),
    TRANSLATE("translate"),
}

enum class Provider(val label: String) {
    DEVICE_MIC("device_mic"),
    GCP_STT_V1("gcp_stt_v1"),
    GCP_TRANSLATE_V2("gcp_translate_v2"),
}

enum class InputSource(val label: String) {
    TRANSCRIPT("transcript"),
    TYPED("typed"),
}

/** Failure categories of research R6. */
enum class FailureCategory(val label: String) {
    NETWORK("network"),
    BLOCKED_KEY("blocked_key"),
    QUOTA("quota"),
    BAD_AUDIO("bad_audio"),
    NO_SPEECH("no_speech"),
    SERVER("server"),
    NO_KEY("no_key"),
    OTHER("other"),
}

data class Failure(
    val category: FailureCategory,
    val httpStatus: Int? = null,
    /** Google's machine-readable reason or status; only `^[A-Z][A-Z0-9_]{2,63}$`. */
    val errorReason: String? = null,
)

/** Word-confidence aggregates of one transcription (never the words themselves). */
data class SttQuality(
    val wordCount: Int,
    val confMean: Double?,
    val confMin: Double?,
    val lowConfWords: Int,
    val phraseHints: Int,
)

data class StageReport(
    val runId: String,
    val stage: Stage,
    val provider: Provider,
    val durationMs: Long,
    val audioMs: Long? = null,
    val bytesSent: Long? = null,
    val charsSent: Long? = null,
    val sttQuality: SttQuality? = null,
    val inputSource: InputSource? = null,
    val failure: Failure? = null,
) {
    /** The event properties of `stage_completed` / `stage_failed`, as named in the contract. */
    fun toProperties(): Map<String, Any> = buildMap {
        put("run_id", runId)
        put("stage", stage.label)
        put("provider", provider.label)
        put("duration_ms", durationMs.coerceAtLeast(0))
        audioMs?.let { put("audio_ms", it.coerceAtLeast(0)) }
        bytesSent?.let { put("bytes_sent", it.coerceAtLeast(0)) }
        charsSent?.let { put("chars_sent", it.coerceAtLeast(0)) }
        sttQuality?.let { q ->
            put("stt_word_count", q.wordCount)
            q.confMean?.let { put("stt_conf_mean", it) }
            q.confMin?.let { put("stt_conf_min", it) }
            put("stt_low_conf_words", q.lowConfWords)
            put("stt_phrase_hints", q.phraseHints)
        }
        inputSource?.let { put("input_source", it.label) }
        failure?.let { f ->
            put("category", f.category.label)
            f.httpStatus?.let { put("http_status", it) }
            f.errorReason?.let { put("error_reason", it) }
        }
    }
}

/** A stage failure that carries its telemetry category next to the user-facing message. */
class StageException(message: String, val failure: Failure) : Exception(message)
