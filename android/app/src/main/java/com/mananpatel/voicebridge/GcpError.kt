package com.mananpatel.voicebridge

import com.mananpatel.voicebridge.telemetry.Failure
import com.mananpatel.voicebridge.telemetry.FailureCategories
import com.mananpatel.voicebridge.telemetry.Stage
import org.json.JSONObject

/**
 * Reads a Google API error response (`{"error": {"code", "message", "status", "details": [...]}}`).
 * [failure] uses only the machine-readable fields; [message] is for the error card only and
 * never goes to telemetry.
 */
internal class GcpError(httpStatus: Int, body: String, stage: Stage) {

    private val error: JSONObject? = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()

    /** As before v0.2.0: the error's message ("" when it has none), or null when there is no error object. */
    val message: String? = error?.optString("message")

    val failure: Failure = run {
        val status = error?.optString("status")?.takeIf { it.isNotEmpty() }
        val details = error?.optJSONArray("details")
        val reasons = buildList {
            if (details != null) {
                for (i in 0 until details.length()) {
                    details.optJSONObject(i)?.optString("reason")?.takeIf { it.isNotEmpty() }?.let(::add)
                }
            }
        }
        FailureCategories.categorize(null, httpStatus, status, reasons, stage)
    }
}
