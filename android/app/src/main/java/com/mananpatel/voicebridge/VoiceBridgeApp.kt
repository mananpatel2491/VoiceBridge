package com.mananpatel.voicebridge

import android.app.Application
import com.mananpatel.voicebridge.telemetry.NoOpTelemetry
import com.mananpatel.voicebridge.telemetry.PostHogTelemetry
import com.mananpatel.voicebridge.telemetry.Telemetry

/** Holds the app-wide [Telemetry] (spec 008). */
class VoiceBridgeApp : Application() {

    lateinit var telemetry: Telemetry
        private set

    override fun onCreate() {
        super.onCreate()
        // A blank token (forks, PR builds, a missing local.properties key) means no telemetry,
        // and a setup failure must never stop the app (FR-010, FR-011).
        val token = BuildConfig.POSTHOG_TOKEN
        telemetry = if (token.isBlank()) {
            NoOpTelemetry
        } else {
            runCatching { PostHogTelemetry.create(this, token) }.getOrDefault(NoOpTelemetry)
        }
    }
}
