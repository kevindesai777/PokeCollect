package com.pixel.pokecollect.analytics

import com.posthog.kmp.PostHogContext
import platform.Foundation.NSBundle

/**
 * Reads `PostHogToken` and `PostHogHost` from Info.plist (set from Config.xcconfig). A missing or empty
 * token leaves analytics off.
 */
fun startAnalyticsFromInfoPlist() {
    val info = NSBundle.mainBundle
    val token = info.objectForInfoDictionaryKey("PostHogToken") as? String ?: return
    val host = info.objectForInfoDictionaryKey("PostHogHost") as? String ?: return
    startAnalytics(token, host, PostHogContext())
}
