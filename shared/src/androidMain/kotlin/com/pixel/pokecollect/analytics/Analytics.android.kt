package com.pixel.pokecollect.analytics

import android.app.Application
import com.posthog.kmp.PostHogContext

/** Called from the Application, before the first Activity, so the lifecycle events are seen. */
fun startAnalytics(application: Application, token: String, host: String, debug: Boolean) =
    startAnalytics(token, host, PostHogContext(application), debug)
