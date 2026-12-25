package com.pixel.pokecollect.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the model file reaches the phone, before [LocalModel.load] can use it.
 *
 * Android ships its own model: Google Play downloads it as an AI pack the first time Ask opens.
 * iOS has nothing to deliver, because the OS owns the model ([NothingToDeliver]).
 */
interface ModelDelivery {
    val state: StateFlow<DeliveryState>

    /**
     * Starts or resumes the download if the model isn't on the phone yet. Safe to call again. After a
     * [DeliveryState.Failed] it's [DeliveryState.Checking] again until the store answers.
     */
    fun request()
}

sealed interface DeliveryState {
    /** Not known yet. */
    data object Checking : DeliveryState

    data object Delivered : DeliveryState

    /** [totalBytes] is 0 while the size isn't known. */
    data class Downloading(val bytes: Long, val totalBytes: Long) : DeliveryState

    /** Too big for mobile data without asking: the download waits for Wi-Fi unless the person agrees. */
    data class WaitingForWifi(val totalBytes: Long) : DeliveryState

    /** The store has to confirm the download, e.g. for an app that wasn't installed from it. */
    data object NeedsConfirmation : DeliveryState

    /** [reason] is for the person; [problem] is the same in one word, for the usage stats. */
    data class Failed(val reason: String, val problem: DownloadProblem) : DeliveryState
}

/** Why the model didn't come. The names go into the usage stats, so renaming one splits its history. */
enum class DownloadProblem {
    /** The store hasn't said anything. It still can: then the download goes on from there. */
    NoAnswer,
    NoConnection,
    NoSpace,

    /** The store has no such pack for this version of the app. */
    PackUnavailable,

    /** The store doesn't have this version of the app, or not for this person (a release mistake, or a test track). */
    AppUnavailable,

    /** This copy of the app isn't from the store, or the phone has no store that can deliver it. */
    NotFromPlay,

    /** The store won't download it now, e.g. with the app in the background. */
    AccessDenied,

    /** Something went wrong in the store itself. */
    StoreError,
    Cancelled,

    /** It came, without the model in it. */
    FileMissing,
    Other,
}

/** iOS: Apple's Foundation Models is part of the OS. */
object NothingToDeliver : ModelDelivery {
    override val state: StateFlow<DeliveryState> = MutableStateFlow(DeliveryState.Delivered).asStateFlow()

    override fun request() {}
}
