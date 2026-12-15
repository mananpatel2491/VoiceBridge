package com.mananpatel.voicebridge.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** One case per row of research R6. */
class FailureCategoriesTest {

    private fun category(
        e: Throwable? = null,
        status: Int? = null,
        errorStatus: String? = null,
        reasons: List<String> = emptyList(),
        stage: Stage? = Stage.TRANSCRIBE,
    ) = FailureCategories.categorize(e, status, errorStatus, reasons, stage).category

    @Test
    fun ioExceptionsAreNetwork() {
        assertEquals(FailureCategory.NETWORK, category(e = IOException("x")))
        assertEquals(FailureCategory.NETWORK, category(e = UnknownHostException("speech.googleapis.com")))
        assertEquals(FailureCategory.NETWORK, category(e = SocketTimeoutException()))
    }

    @Test
    fun androidAppBlockedIsBlockedKey() {
        val f = FailureCategories.categorize(
            null, 403, "PERMISSION_DENIED", listOf("API_KEY_ANDROID_APP_BLOCKED"), Stage.TRANSCRIBE,
        )
        assertEquals(FailureCategory.BLOCKED_KEY, f.category)
        assertEquals(403, f.httpStatus)
        assertEquals("API_KEY_ANDROID_APP_BLOCKED", f.errorReason)
    }

    @Test
    fun serviceBlockedIsBlockedKey() {
        assertEquals(
            FailureCategory.BLOCKED_KEY,
            category(status = 403, errorStatus = "PERMISSION_DENIED", reasons = listOf("API_KEY_SERVICE_BLOCKED")),
        )
    }

    @Test
    fun otherForbiddenIsOther() {
        assertEquals(FailureCategory.OTHER, category(status = 403, errorStatus = "PERMISSION_DENIED"))
    }

    @Test
    fun rateLimitAndExhaustedAreQuota() {
        assertEquals(FailureCategory.QUOTA, category(status = 429))
        assertEquals(FailureCategory.QUOTA, category(status = 403, errorStatus = "RESOURCE_EXHAUSTED"))
    }

    @Test
    fun invalidArgumentFromSttIsBadAudio() {
        assertEquals(FailureCategory.BAD_AUDIO, category(status = 400, errorStatus = "INVALID_ARGUMENT"))
        assertEquals(
            FailureCategory.OTHER,
            category(status = 400, errorStatus = "INVALID_ARGUMENT", stage = Stage.TRANSLATE),
        )
    }

    @Test
    fun serverErrorsAreServer() {
        assertEquals(FailureCategory.SERVER, category(status = 500, errorStatus = "INTERNAL"))
        assertEquals(FailureCategory.SERVER, category(status = 503))
    }

    @Test
    fun anythingElseIsOther() {
        assertEquals(FailureCategory.OTHER, category(e = IllegalStateException("parse")))
        assertEquals(FailureCategory.OTHER, category(status = 404))
    }

    @Test
    fun reasonFallsBackToStatus() {
        val f = FailureCategories.categorize(null, 500, "INTERNAL", emptyList(), Stage.TRANSLATE)
        assertEquals("INTERNAL", f.errorReason)
    }

    @Test
    fun freeTextReasonIsDropped() {
        val f = FailureCategories.categorize(
            null, 400, "Bad request", listOf("api key not valid", "lowercase_reason"), Stage.TRANSLATE,
        )
        assertNull(f.errorReason)
        val g = FailureCategories.categorize(null, 400, null, listOf("API KEY INVALID"), Stage.TRANSLATE)
        assertNull(g.errorReason)
    }
}
