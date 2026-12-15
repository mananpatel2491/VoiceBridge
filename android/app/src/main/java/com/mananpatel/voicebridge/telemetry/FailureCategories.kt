package com.mananpatel.voicebridge.telemetry

import java.io.IOException

/**
 * Failure categories of research R6, from the exception type, the HTTP status and Google's
 * machine-readable error fields (`error.status`, `error.details[].reason`). Never from
 * `error.message` or any other free text.
 */
object FailureCategories {

    private val REASON = Regex("^[A-Z][A-Z0-9_]{2,63}$")
    private val BLOCKED_REASONS = setOf("API_KEY_ANDROID_APP_BLOCKED", "API_KEY_SERVICE_BLOCKED")

    fun categorize(
        e: Throwable?,
        httpStatus: Int?,
        errorStatus: String?,
        reasons: List<String>,
        stage: Stage? = null,
    ): Failure {
        val category = when {
            e is IOException -> FailureCategory.NETWORK
            httpStatus == 403 && reasons.any { it in BLOCKED_REASONS } -> FailureCategory.BLOCKED_KEY
            httpStatus == 429 || errorStatus == "RESOURCE_EXHAUSTED" -> FailureCategory.QUOTA
            httpStatus == 400 && errorStatus == "INVALID_ARGUMENT" && stage == Stage.TRANSCRIBE ->
                FailureCategory.BAD_AUDIO
            httpStatus != null && httpStatus in 500..599 -> FailureCategory.SERVER
            else -> FailureCategory.OTHER
        }
        val reason = reasons.firstOrNull { REASON.matches(it) }
            ?: errorStatus?.takeIf { REASON.matches(it) }
        return Failure(category, httpStatus, reason)
    }
}
