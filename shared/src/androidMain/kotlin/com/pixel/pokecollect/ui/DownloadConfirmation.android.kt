package com.pixel.pokecollect.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pixel.pokecollect.model.AiPackModelDelivery
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
actual fun rememberDownloadConfirmation(onResult: (DownloadConfirmation) -> Unit): () -> Unit {
    val delivery = koinInject<AiPackModelDelivery>()
    val currentOnResult by rememberUpdatedState(onResult)
    // Only reported: the download itself goes on through pack state updates.
    val launcher = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        // androidx's own marker on a dialog it couldn't start. The action, not the extras: reading Play's extras unpacks them.
        val failedToOpen = result.data?.action == StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST
        if (failedToOpen) delivery.request() // that dialog is no good any more: a new one for the next try
        currentOnResult(downloadConfirmation(result.resultCode, failedToOpen))
    }
    // This screen's: leaving it means the dialog shouldn't open any more.
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return remember(delivery, launcher, scope, lifecycle) {
        {
            scope.launch {
                val opened = delivery.confirm(launcher, visible = { lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) })
                if (!opened) currentOnResult(DownloadConfirmation.NotShown)
            }
        }
    }
}

/** [failedToOpen]: Android couldn't start Play's dialog, which it reports as a cancelled one. */
internal fun downloadConfirmation(resultCode: Int, failedToOpen: Boolean): DownloadConfirmation = when {
    resultCode == Activity.RESULT_OK -> DownloadConfirmation.Accepted
    failedToOpen -> DownloadConfirmation.NotShown
    else -> DownloadConfirmation.Declined
}
