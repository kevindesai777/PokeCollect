package com.pixel.pokecollect.analytics

/** Keeps every event, for tests. */
class RecordingAnalytics : Analytics {
    val events = mutableListOf<AnalyticsEvent>()
    var sharingOn = true
        private set

    override fun track(event: AnalyticsEvent) {
        events += event
    }

    override fun setSharing(on: Boolean) {
        sharingOn = on
    }
}
