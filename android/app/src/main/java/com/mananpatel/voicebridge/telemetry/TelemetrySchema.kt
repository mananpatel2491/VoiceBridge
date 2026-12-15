package com.mananpatel.voicebridge.telemetry

/**
 * The allowlist of specs/008-posthog-telemetry/contracts/telemetry-events.md, enforced on
 * every event just before it is queued (PostHog `beforeSend`). It fails closed: an unknown
 * event is rejected, an unknown property is removed, exception messages are removed, and
 * any Gujarati or Devanagari character anywhere rejects the whole event.
 *
 * A change here needs the same change in the contract, and the reverse.
 * Pure Kotlin, no PostHog or Android types, so the JVM unit tests cover it.
 */
object TelemetrySchema {

    const val STAGE_COMPLETED = "stage_completed"
    const val STAGE_FAILED = "stage_failed"
    const val EXCEPTION = "\$exception"
    const val TELEMETRY_REJECTED = "telemetry_rejected"

    const val REASON_SCRIPT = "script_characters"
    const val REASON_UNKNOWN_EVENT = "unknown_event"

    /** Properties allowed on every event: ours, then the SDK's context and internals. */
    val COMMON_PROPERTIES: Set<String> = setOf(
        "build_type", "release_tag", "git_sha",
        "\$app_build", "\$app_name", "\$app_namespace", "\$app_version",
        "\$device_manufacturer", "\$device_model", "\$device_name", "\$device_type",
        "\$is_emulator", "\$lib", "\$lib_version", "\$os_name", "\$os_version",
        "\$screen_density", "\$screen_height", "\$screen_width",
        "distinct_id", "\$session_id", "\$insert_id", "uuid", "timestamp",
        "\$process_person_profile",
    )

    private val STAGE_COMMON = setOf("run_id", "stage", "provider", "duration_ms")

    val EVENT_PROPERTIES: Map<String, Set<String>> = mapOf(
        STAGE_COMPLETED to STAGE_COMMON + setOf(
            "audio_ms", "bytes_sent", "chars_sent",
            "stt_word_count", "stt_conf_mean", "stt_conf_min", "stt_low_conf_words",
            "stt_phrase_hints", "input_source",
        ),
        STAGE_FAILED to STAGE_COMMON + setOf("category", "http_status", "error_reason"),
        EXCEPTION to setOf("\$exception_list", "\$exception_level"),
        TELEMETRY_REJECTED to setOf("rejected_event", "reason"),
    )

    sealed interface Result {
        val properties: Map<String, Any>

        /** Send the event under its own name with these properties. */
        data class Keep(override val properties: Map<String, Any>) : Result

        /** Send `telemetry_rejected` with these properties instead. */
        data class Reject(val reason: String, override val properties: Map<String, Any>) : Result
    }

    private val EVENT_NAME = Regex("^[\$a-z][a-z0-9_]{0,63}$")

    fun sanitize(name: String, props: Map<String, Any?>): Result {
        val allowed = EVENT_PROPERTIES[name]
            ?: return reject(name, REASON_UNKNOWN_EVENT, props)

        val kept = LinkedHashMap<String, Any>()
        for ((key, value) in props) {
            if (value == null || (key !in COMMON_PROPERTIES && key !in allowed)) continue
            kept[key] = if (key == "\$exception_list") stripExceptionValues(value) else value
        }
        if (kept.values.any(::containsScript)) return reject(name, REASON_SCRIPT, props)
        return Result.Keep(kept)
    }

    /** `telemetry_rejected` keeps only the common properties, never the rejected content. */
    private fun reject(name: String, reason: String, props: Map<String, Any?>): Result.Reject {
        val kept = LinkedHashMap<String, Any>()
        for ((key, value) in props) {
            if (value != null && key in COMMON_PROPERTIES && !containsScript(value)) kept[key] = value
        }
        kept["rejected_event"] = if (EVENT_NAME.matches(name)) name else "invalid"
        kept["reason"] = reason
        return Result.Reject(reason, kept)
    }

    /**
     * Each `$exception_list` entry loses `value` (the exception message); frames stay.
     * Anything that isn't a list of maps is replaced by an empty list: fail closed.
     */
    private fun stripExceptionValues(list: Any): Any =
        if (list is List<*>) {
            list.filterIsInstance<Map<*, *>>().map { entry -> entry.filterKeys { it != "value" } }
        } else {
            emptyList<Any>()
        }

    /** True if any string inside [value] has a Devanagari or Gujarati character. */
    fun containsScript(value: Any?): Boolean = when (value) {
        is CharSequence -> value.any { it in 'ऀ'..'ॿ' || it in '઀'..'૿' }
        is Map<*, *> -> value.keys.any(::containsScript) || value.values.any(::containsScript)
        is Iterable<*> -> value.any(::containsScript)
        is Array<*> -> value.any(::containsScript)
        else -> false
    }
}
