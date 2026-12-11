package com.pixel.pokecollect.analytics

import com.posthog.kmp.PersonProfiles
import com.posthog.kmp.PostHog
import com.posthog.kmp.PostHogConfig
import com.posthog.kmp.PostHogContext

/**
 * Usage analytics through PostHog (spike). Nothing is set up, and nothing is sent, when [token] is
 * blank, so builds without a token behave as before.
 *
 * Off on purpose: screen views (Compose screens aren't Activities), feature flags, surveys, push
 * capture, session replay (no `sessionReplay {}` block) and person profiles. Left on: app
 * lifecycle events (installed, updated, opened, backgrounded).
 */
fun startAnalytics(token: String, host: String, context: PostHogContext, debug: Boolean = false) {
    if (token.isBlank()) return
    PostHog.setup(
        config = PostHogConfig(token) {
            this.host = host
            this.debug = debug
            captureApplicationLifecycleEvents = true
            captureScreenViews = false
            captureDeepLinks = false
            preloadFeatureFlags = false
            sendFeatureFlagEvent = false
            surveys = false
            personProfiles = PersonProfiles.NEVER
        },
        context = context,
    )
}
