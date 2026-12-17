package com.pixel.pokecollect.analytics

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Keeps every event, for tests. [events] is a snapshot, safe to read while a ViewModel on another thread adds to it
 * (a plain list could throw while it's being read).
 */
@OptIn(ExperimentalAtomicApi::class)
class RecordingAnalytics : Analytics {
    private val recorded = AtomicReference(emptyList<AnalyticsEvent>())

    val events: List<AnalyticsEvent> get() = recorded.load()

    var sharingOn = true
        private set

    override fun track(event: AnalyticsEvent) {
        while (true) {
            val before = recorded.load()
            if (recorded.compareAndSet(before, before + event)) return
        }
    }

    /** Forgets what was recorded so far. */
    fun clear() = recorded.store(emptyList())

    override fun setSharing(on: Boolean) {
        sharingOn = on
    }
}
