package com.mananpatel.voicebridge.telemetry

/** Telemetry off: used when no PostHog token is configured, or when setup failed (FR-010, FR-011). */
object NoOpTelemetry : Telemetry {
    override fun stageCompleted(report: StageReport) = Unit
    override fun stageFailed(report: StageReport) = Unit
}
