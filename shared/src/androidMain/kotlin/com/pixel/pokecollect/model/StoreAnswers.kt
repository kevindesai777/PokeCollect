package com.pixel.pokecollect.model

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Where the model is, from a store that can be asked more than once and answers each time late, out of order or never.
 * Main thread only, where Play's callbacks come. Without Play's types, so it's tested without Play.
 */
internal class StoreAnswers(private val patience: Duration = 15.seconds) {
    private val _state = MutableStateFlow<DeliveryState>(DeliveryState.Checking)
    val state: StateFlow<DeliveryState> = _state.asStateFlow()

    private var newest = 0

    /** The store is asked, or asked again: looking for it once more, not still the old failure. Returns the request's number. */
    fun asked(): Int {
        _state.update { if (it is DeliveryState.Failed) DeliveryState.Checking else it }
        return ++newest
    }

    /** The store said where the model is. A request from before that says nothing new by failing, unless it's still not known. */
    fun answered(answer: DeliveryState) {
        if (answer != DeliveryState.Checking) newest++
        _state.value = answer
    }

    /**
     * This [request] failed. An older one doesn't speak for a newer that's still being waited for, but once that wait is
     * over too, any reason is better than "isn't answering".
     */
    fun failed(request: Int, failure: DeliveryState.Failed) {
        val gaveUp = (_state.value as? DeliveryState.Failed)?.problem == DownloadProblem.NoAnswer
        if (request == newest || gaveUp) _state.value = failure
    }

    /**
     * Play can take minutes to say anything (a phone on Wi-Fi, 2026-12-24: almost four). After [patience] in
     * [DeliveryState.Checking] this says so, which brings "Try again". The request itself isn't given up: when Play does
     * answer, the state follows. Never returns.
     */
    suspend fun giveUpWaiting() {
        _state.collectLatest { state ->
            if (state == DeliveryState.Checking) {
                delay(patience)
                _state.compareAndSet(
                    DeliveryState.Checking,
                    DeliveryState.Failed("Google Play isn't answering. Check your connection, then try again.", DownloadProblem.NoAnswer),
                )
            }
        }
    }
}
