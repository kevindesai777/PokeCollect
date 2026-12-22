package com.pixel.pokecollect.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pixel.pokecollect.model.AiPackModelDelivery
import org.koin.compose.koinInject

@Composable
actual fun rememberDownloadConfirmation(onResult: (DownloadConfirmation) -> Unit): () -> Unit {
    val delivery = koinInject<AiPackModelDelivery>()
    val currentOnResult by rememberUpdatedState(onResult)
    // Only reported: the download itself goes on through pack state updates.
    val launcher = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        val failedToOpen = result.data?.hasExtra(StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) == true
        currentOnResult(downloadConfirmation(result.resultCode, failedToOpen))
    }
    return remember(delivery, launcher) {
        { if (!delivery.confirm(launcher)) currentOnResult(DownloadConfirmation.NotShown) }
    }
}

/** [failedToOpen]: Android couldn't start Play's dialog, which it reports as a cancelled one. */
internal fun downloadConfirmation(resultCode: Int, failedToOpen: Boolean): DownloadConfirmation = when {
    resultCode == Activity.RESULT_OK -> DownloadConfirmation.Accepted
    failedToOpen -> DownloadConfirmation.NotShown
    else -> DownloadConfirmation.Declined
}
