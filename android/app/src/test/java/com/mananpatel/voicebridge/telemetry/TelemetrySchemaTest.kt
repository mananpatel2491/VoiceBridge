package com.mananpatel.voicebridge.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-005 / FR-006: only the contract's events and properties leave the phone. */
class TelemetrySchemaTest {

    private val context = mapOf(
        "build_type" to "debug",
        "release_tag" to "dev",
        "git_sha" to "local",
        "\$app_version" to "0.0.0-dev",
        "\$device_model" to "CPH2449",
        "\$os_version" to "16",
        "\$process_person_profile" to false,
    )

    private fun keep(result: TelemetrySchema.Result): Map<String, Any> {
        assertTrue("expected Keep, got $result", result is TelemetrySchema.Result.Keep)
        return result.properties
    }

    @Test
    fun unlistedPropertyIsRemoved() {
        val props = keep(
            TelemetrySchema.sanitize(
                "stage_completed",
                context + mapOf("stage" to "transcribe", "transcript" to "hello", "file" to "/x.wav"),
            )
        )
        assertFalse("transcript" in props)
        assertFalse("file" in props)
        assertEquals("transcribe", props["stage"])
    }

    @Test
    fun identifyingSdkContextIsRemoved() {
        val dropped = listOf("\$locale", "\$timezone", "\$network_carrier", "\$user_agent", "\$raw_user_agent")
        val props = keep(
            TelemetrySchema.sanitize("stage_completed", context + dropped.associateWith { "x" })
        )
        dropped.forEach { assertFalse("$it should be removed", it in props) }
        assertEquals("CPH2449", props["\$device_model"])
    }

    @Test
    fun exceptionValueIsRemovedAndFramesKept() {
        val frame = mapOf(
            "module" to "com.mananpatel.voicebridge.MainActivity",
            "function" to "onCreate",
            "filename" to "MainActivity.kt",
            "lineno" to 42,
            "in_app" to true,
            "platform" to "java",
        )
        val entry = mapOf(
            "type" to "IllegalStateException",
            "module" to "java.lang",
            "value" to "VoiceBridge crash test",
            "mechanism" to mapOf("handled" to false, "type" to "generic"),
            "stacktrace" to mapOf("type" to "raw", "frames" to listOf(frame)),
        )
        val props = keep(
            TelemetrySchema.sanitize(
                "\$exception",
                context + mapOf(
                    "\$exception_list" to listOf(entry),
                    "\$exception_level" to "fatal",
                    "\$exception_steps" to listOf(mapOf("message" to "tapped")),
                ),
            )
        )
        val kept = (props["\$exception_list"] as List<*>).single() as Map<*, *>
        assertFalse("value" in kept)
        assertEquals("IllegalStateException", kept["type"])
        assertEquals(listOf(frame), (kept["stacktrace"] as Map<*, *>)["frames"])
        assertFalse("\$exception_steps" in props)
        assertEquals("fatal", props["\$exception_level"])
    }

    @Test
    fun gujaratiExceptionMessageIsRemovedNotRejected() {
        val entry = mapOf("type" to "IllegalStateException", "value" to "કેમ છો")
        val props = keep(
            TelemetrySchema.sanitize("\$exception", mapOf("\$exception_list" to listOf(entry)))
        )
        assertFalse(TelemetrySchema.containsScript(props))
    }

    @Test
    fun exceptionListThatIsNotAListIsEmptied() {
        val props = keep(
            TelemetrySchema.sanitize(
                "\$exception",
                mapOf("\$exception_list" to arrayOf(mapOf("type" to "X", "value" to "secret"))),
            )
        )
        assertEquals(emptyList<Any>(), props["\$exception_list"])
    }

    @Test
    fun gujaratiStringRejectsTheEvent() {
        val result = TelemetrySchema.sanitize("stage_failed", context + mapOf("stage" to "કેમ છો"))
        assertRejected(result, "stage_failed", "script_characters")
    }

    @Test
    fun devanagariStringRejectsTheEvent() {
        val result = TelemetrySchema.sanitize("stage_failed", context + mapOf("error_reason" to "नमस्ते"))
        assertRejected(result, "stage_failed", "script_characters")
    }

    @Test
    fun scriptInsideNestedExceptionFrameRejectsTheEvent() {
        val entry = mapOf("type" to "X", "stacktrace" to mapOf("frames" to listOf(mapOf("function" to "ક"))))
        val result = TelemetrySchema.sanitize("\$exception", mapOf("\$exception_list" to listOf(entry)))
        assertRejected(result, "\$exception", "script_characters")
    }

    @Test
    fun unknownEventIsRejected() {
        val result = TelemetrySchema.sanitize("\$screen", context + mapOf("\$screen_name" to "Main"))
        assertRejected(result, "\$screen", "unknown_event")
        assertFalse("\$screen_name" in result.properties)
    }

    @Test
    fun rejectionNeverCarriesTheContent() {
        val result = TelemetrySchema.sanitize(
            "stage_completed",
            context + mapOf("stage" to "transcribe", "run_id" to "ક-1"),
        )
        assertRejected(result, "stage_completed", "script_characters")
        assertFalse("run_id" in result.properties)
        assertFalse("stage" in result.properties)
        assertEquals("debug", result.properties["build_type"])
    }

    @Test
    fun everyContractPropertySurvives() {
        val completed = StageReport(
            runId = "0b7c6f1e-2a51-4f8e-9c1d-5a7f3e2b9d10",
            stage = Stage.TRANSCRIBE,
            provider = Provider.GCP_STT_V1,
            durationMs = 1840,
            audioMs = 12000,
            bytesSent = 384000,
            charsSent = 120,
            sttQuality = SttQuality(18, 0.86, 0.41, 2, 62),
            inputSource = InputSource.TRANSCRIPT,
        ).toProperties()
        assertEquals(completed, keep(TelemetrySchema.sanitize("stage_completed", completed)))

        val failed = StageReport(
            runId = "0b7c6f1e-2a51-4f8e-9c1d-5a7f3e2b9d10",
            stage = Stage.TRANSLATE,
            provider = Provider.GCP_TRANSLATE_V2,
            durationMs = 310,
            failure = Failure(FailureCategory.BLOCKED_KEY, 403, "API_KEY_ANDROID_APP_BLOCKED"),
        ).toProperties()
        assertEquals(failed, keep(TelemetrySchema.sanitize("stage_failed", failed)))
        assertEquals(context, keep(TelemetrySchema.sanitize("stage_failed", context)))
    }

    @Test
    fun reportPropertiesAreAllInTheContract() {
        val all = StageReport(
            runId = "r", stage = Stage.RECORD, provider = Provider.DEVICE_MIC, durationMs = 1,
            audioMs = 1, bytesSent = 1, charsSent = 1, sttQuality = SttQuality(1, 0.5, 0.5, 1, 1),
            inputSource = InputSource.TYPED, failure = Failure(FailureCategory.OTHER, 500, "INTERNAL"),
        ).toProperties().keys
        val contract = TelemetrySchema.EVENT_PROPERTIES.getValue("stage_completed") +
            TelemetrySchema.EVENT_PROPERTIES.getValue("stage_failed")
        assertTrue("not in contract: ${all - contract}", contract.containsAll(all))
    }

    private fun assertRejected(result: TelemetrySchema.Result, event: String, reason: String) {
        assertTrue("expected Reject, got $result", result is TelemetrySchema.Result.Reject)
        assertEquals(event, result.properties["rejected_event"])
        assertEquals(reason, result.properties["reason"])
        assertFalse(TelemetrySchema.containsScript(result.properties))
    }
}
