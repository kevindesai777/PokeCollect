package com.pixel.pokecollect.analytics

import com.posthog.kmp.PersonProfiles
import com.posthog.kmp.PostHog
import com.posthog.kmp.PostHogBeforeSend
import com.posthog.kmp.PostHogConfig
import com.posthog.kmp.PostHogContext
import com.posthog.kmp.PostHogEvent

/**
 * Usage events. ViewModels and repositories see only this; PostHog stays behind [PostHogAnalytics].
 * Every event is an [AnalyticsEvent], so only fixed values and counts can be sent: never what was
 * typed or said, never card names, never what's in the collection.
 */
interface Analytics {
    fun track(event: AnalyticsEvent)

    /** The About screen's "Share usage stats" switch. Off sends nothing, lifecycle events included. */
    fun setSharing(on: Boolean)
}

/** Builds without a PostHog key, and tests. */
object NoAnalytics : Analytics {
    override fun track(event: AnalyticsEvent) {}
    override fun setSharing(on: Boolean) {}
}

/**
 * PostHog, set up once per process by [start]. Lifecycle events (installed, updated, opened,
 * backgrounded) come from the SDK; the rest are [AnalyticsEvent]s. Off on purpose: screen views
 * (Compose screens aren't Activities), feature flags, surveys, deep links, person profiles and
 * session replay (no `sessionReplay {}` block). [TrimEvent] runs on every event, the SDK's own included.
 */
class PostHogAnalytics private constructor() : Analytics {

    override fun track(event: AnalyticsEvent) = PostHog.capture(event.name, properties = event.properties)

    override fun setSharing(on: Boolean) = if (on) PostHog.optIn() else PostHog.optOut()

    companion object {
        /** [NoAnalytics] when [token] is blank, so builds without a key send nothing. */
        fun start(token: String, host: String, context: PostHogContext, sharing: Boolean, debug: Boolean = false): Analytics {
            if (token.isBlank()) return NoAnalytics
            PostHog.setup(
                config = PostHogConfig(token) {
                    this.host = host
                    this.debug = debug
                    optOut = !sharing
                    captureApplicationLifecycleEvents = true
                    captureScreenViews = false
                    captureDeepLinks = false
                    preloadFeatureFlags = false
                    sendFeatureFlagEvent = false
                    surveys = false
                    personProfiles = PersonProfiles.NEVER
                    beforeSend = listOf(TrimEvent)
                },
                context = context,
            )
            return PostHogAnalytics()
        }
    }
}

/**
 * What the privacy policy promises about every event: PostHog doesn't look up a location from the
 * IP address (`$geoip_disable`), and the phone's carrier and device name aren't sent. The rest of
 * the SDK's device properties (model, OS, app version, locale, timezone, screen size) stay.
 */
internal object TrimEvent : PostHogBeforeSend {
    val dropped = setOf("\$network_carrier", "\$device_name")

    override fun run(event: PostHogEvent): PostHogEvent = event.copy {
        properties = properties - dropped + ("\$geoip_disable" to true)
    }
}
