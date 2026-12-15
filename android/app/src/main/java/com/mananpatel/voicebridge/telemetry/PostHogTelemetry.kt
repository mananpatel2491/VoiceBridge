package com.mananpatel.voicebridge.telemetry

import android.app.Application
import com.mananpatel.voicebridge.BuildConfig
import com.posthog.PersonProfiles
import com.posthog.PostHog
import com.posthog.PostHogEvent
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig

/**
 * The only file that imports com.posthog (spec 008, research R2-R4). Everything else
 * reports through [Telemetry]. Every event, the SDK's own crash events included, passes
 * [TelemetrySchema.sanitize] before it is queued.
 */
class PostHogTelemetry private constructor() : Telemetry {

    override fun stageCompleted(report: StageReport) = send(TelemetrySchema.STAGE_COMPLETED, report)

    override fun stageFailed(report: StageReport) = send(TelemetrySchema.STAGE_FAILED, report)

    private fun send(event: String, report: StageReport) {
        // Telemetry never breaks the app (FR-010).
        runCatching { PostHog.capture(event = event, properties = report.toProperties()) }
    }

    companion object {
        private const val HOST = "https://us.i.posthog.com"

        fun create(app: Application, token: String): PostHogTelemetry {
            val config = PostHogAndroidConfig(projectToken = token, host = HOST).apply {
                personProfiles = PersonProfiles.NEVER
                captureApplicationLifecycleEvents = false
                captureScreenViews = false
                captureDeepLinks = false
                capturePushNotificationSubscriptions = false
                capturePushNotificationOpened = false
                sessionReplay = false
                // The logcat reader only feeds replay, which is off; don't start it at all.
                sessionReplayConfig.captureLogcat = false
                // Note: the project's "Exception autocapture" setting (Error tracking) acts as a
                // remote kill switch for crash capture: it must stay on in both projects.
                errorTrackingConfig.autoCapture = true
                errorTrackingConfig.inAppIncludes += "com.mananpatel.voicebridge"
                errorTrackingConfig.exceptionSteps.enabled = false
                addBeforeSend(::sanitize)
            }
            PostHogAndroid.setup(app, config)
            PostHog.register("build_type", BuildConfig.BUILD_TYPE)
            PostHog.register("release_tag", BuildConfig.RELEASE_TAG)
            PostHog.register("git_sha", BuildConfig.GIT_SHA)
            return PostHogTelemetry()
        }

        /** Drops the event if sanitizing fails for any reason: fail closed. */
        private fun sanitize(event: PostHogEvent): PostHogEvent? = runCatching {
            when (val result = TelemetrySchema.sanitize(event.event, event.properties.orEmpty())) {
                is TelemetrySchema.Result.Keep ->
                    event.copy(properties = result.properties.toMutableMap())
                is TelemetrySchema.Result.Reject ->
                    event.copy(
                        event = TelemetrySchema.TELEMETRY_REJECTED,
                        properties = result.properties.toMutableMap(),
                    )
            }
        }.getOrNull()
    }
}
