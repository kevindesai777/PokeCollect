package com.pixel.pokecollect.model

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.play.core.aipacks.AiPackManagerFactory
import com.google.android.play.core.aipacks.AiPackState
import com.google.android.play.core.aipacks.AiPackStateUpdateListener
import com.google.android.play.core.aipacks.model.AiPackErrorCode
import com.google.android.play.core.aipacks.model.AiPackStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Gets the Gemma file from Google Play: the on-demand AI pack `gemma_pack` (module :gemma_pack),
 * which Play downloads when [request] first asks for it (the first time Ask opens) and unpacks to
 * internal storage, where LiteRT-LM can open it by path.
 *
 * Debug builds use a file pushed with adb first, so development never waits for Play. Release
 * builds only use the pack, so a phone that has the adb file still shows the real download.
 */
class AiPackModelDelivery(private val context: Context) : ModelDelivery {
    private val manager = AiPackManagerFactory.getInstance(context)
    private val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val _state = MutableStateFlow<DeliveryState>(DeliveryState.Checking)
    override val state: StateFlow<DeliveryState> = _state.asStateFlow()

    private val updates = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val listener = AiPackStateUpdateListener { pack ->
        if (pack.name() == PACK) {
            update(pack)
            updates.tryEmit(Unit)
        }
    }
    private var listening = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Counts the calls to Play: an older one that fails late says nothing about the newest. */
    private var asked = 0

    /** The model file, or null while it isn't on the phone. Don't cache it: app updates move the pack. */
    fun modelFile(): File? = (if (debuggable) developerModelFile(context) else null) ?: packFile()

    override fun request() {
        if (modelFile() != null) {
            _state.value = DeliveryState.Delivered
            return
        }
        if (!listening) {
            manager.registerListener(listener)
            listening = true
            scope.launch { _state.giveUpWaiting() }
        }
        // "Try again": looking for it once more, not still the old failure.
        _state.update { if (it is DeliveryState.Failed) DeliveryState.Checking else it }
        val request = ++asked
        // On-demand: nothing downloads until this call. fetch() starts the download, or resumes
        // one that stopped (the app closed, or the connection dropped).
        manager.fetch(listOf(PACK))
            .addOnSuccessListener { states -> states.packStates()[PACK]?.let(::update) }
            .addOnFailureListener { e ->
                Log.w(TAG, "fetch($PACK) failed", e)
                if (request == asked) _state.value = failed((e as? ApiException)?.statusCode)
            }
    }

    /**
     * Play's dialog: download over mobile data now, or get the app from Play first. Play sends the dialog with a pack
     * state update, so without one yet this asks Play again and waits a moment. False when it still didn't open, or
     * the app wasn't [visible] when it could have: it never opens over another app, and Play's dialog keeps for the
     * next try.
     */
    suspend fun confirm(launcher: ActivityResultLauncher<IntentSenderRequest>, visible: () -> Boolean): Boolean =
        openDialog(show = { visible() && manager.showConfirmationDialog(launcher) }, askAgain = ::request, updates = updates)

    private fun update(pack: AiPackState) {
        val next = deliveryState(pack.status(), pack.errorCode(), pack.bytesDownloaded(), pack.totalBytesToDownload())
        Log.i(TAG, "$PACK: status ${pack.status()}, ${pack.bytesDownloaded()} / ${pack.totalBytesToDownload()} bytes, error ${pack.errorCode()}")
        _state.value = when {
            // Completed only counts once the file is really there.
            next == DeliveryState.Delivered && packFile() == null ->
                DeliveryState.Failed("The model downloaded, but $MODEL_FILE isn't in it.", DownloadProblem.FileMissing)
            else -> next
        }
    }

    private fun packFile(): File? =
        manager.getPackLocation(PACK)?.assetsPath()?.let { File(it, MODEL_FILE) }?.takeIf { it.canRead() }

    private companion object {
        const val TAG = "PokeCollect.Delivery"
        const val PACK = "gemma_pack"
    }
}

/**
 * Opens the store's dialog with [show], which is false while there's none to open. Then it asks the store again
 * ([askAgain]) and tries at each of its [updates], for as long as [patience]: someone is waiting on their tap.
 */
internal suspend fun openDialog(
    show: () -> Boolean,
    askAgain: () -> Unit,
    updates: SharedFlow<Unit>,
    patience: Duration = 5.seconds,
): Boolean {
    // Kept apart from the wait's own result: running out of patience just as it opens doesn't close it.
    var opened = show()
    if (!opened) {
        // Listening before asking, so an answer that comes at once isn't missed.
        withTimeoutOrNull(patience) { updates.onSubscription { askAgain() }.first { show().also { opened = it } } }
    }
    return opened
}

/**
 * Play can take minutes to say anything, or never do (a phone on Wi-Fi without internet, 2026-12-24: almost four
 * minutes). After [patience] in [DeliveryState.Checking] this says so, which brings "Try again". The request itself
 * isn't given up: when Play does answer, the state follows.
 */
internal suspend fun MutableStateFlow<DeliveryState>.giveUpWaiting(patience: Duration = 15.seconds) {
    collectLatest { state ->
        if (state == DeliveryState.Checking) {
            delay(patience)
            compareAndSet(
                DeliveryState.Checking,
                DeliveryState.Failed("Google Play isn't answering. Check your connection, then try again.", DownloadProblem.NoAnswer),
            )
        }
    }
}

/** Play's pack status, in the app's words. */
internal fun deliveryState(status: Int, errorCode: Int, bytes: Long, totalBytes: Long): DeliveryState = when (status) {
    AiPackStatus.COMPLETED -> DeliveryState.Delivered
    AiPackStatus.NOT_INSTALLED, AiPackStatus.PENDING, AiPackStatus.DOWNLOADING -> DeliveryState.Downloading(bytes, totalBytes)
    // Downloaded; Play is unpacking it.
    AiPackStatus.TRANSFERRING -> DeliveryState.Downloading(totalBytes, totalBytes)
    AiPackStatus.WAITING_FOR_WIFI -> DeliveryState.WaitingForWifi(totalBytes)
    AiPackStatus.REQUIRES_USER_CONFIRMATION -> DeliveryState.NeedsConfirmation
    AiPackStatus.CANCELED -> DeliveryState.Failed("The download was cancelled.", DownloadProblem.Cancelled)
    AiPackStatus.FAILED -> failed(errorCode)
    else -> DeliveryState.Checking
}

/** Play's error, as what the person can do about it and what the usage stats say. Null: it gave no code. */
internal fun failed(errorCode: Int?): DeliveryState.Failed = when (errorCode) {
    AiPackErrorCode.NETWORK_ERROR ->
        DeliveryState.Failed("No connection. The model comes from Google Play once; connect and try again.", DownloadProblem.NoConnection)
    AiPackErrorCode.INSUFFICIENT_STORAGE ->
        DeliveryState.Failed("Not enough storage for the model (about 600 MB). Free some space and try again.", DownloadProblem.NoSpace)
    AiPackErrorCode.PACK_UNAVAILABLE -> DeliveryState.Failed(NOT_FROM_PLAY, DownloadProblem.PackUnavailable)
    AiPackErrorCode.APP_UNAVAILABLE, AiPackErrorCode.APP_NOT_OWNED, AiPackErrorCode.UNRECOGNIZED_INSTALLATION,
    AiPackErrorCode.API_NOT_AVAILABLE -> DeliveryState.Failed(NOT_FROM_PLAY, DownloadProblem.NotFromPlay)
    null -> DeliveryState.Failed("The model download didn't start. Try again.", DownloadProblem.Other)
    else -> DeliveryState.Failed(
        "The model download failed (error $errorCode). Try again.",
        when (errorCode) {
            AiPackErrorCode.ACCESS_DENIED -> DownloadProblem.AccessDenied
            AiPackErrorCode.INTERNAL_ERROR -> DownloadProblem.StoreError
            else -> DownloadProblem.Other
        },
    )
}

private const val NOT_FROM_PLAY = "This copy of PokeCollect can't get the model from Google Play. Install it from Play. " +
    "Development build: adb push $MODEL_FILE /data/local/tmp/llm/"
