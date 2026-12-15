package com.mananpatel.voicebridge.telemetry

/** Debug builds only (spec 008, T017): a deliberate crash to test crash reporting. */
object DebugTools {
    fun crashTest(): Unit = throw IllegalStateException("VoiceBridge crash test")
}
