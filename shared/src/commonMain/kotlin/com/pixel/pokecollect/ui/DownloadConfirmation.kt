package com.pixel.pokecollect.ui

import androidx.compose.runtime.Composable

/** What became of the store's own question about the model download. */
enum class DownloadConfirmation {
    Accepted,

    /** Turned down, or closed without an answer. */
    Declined,

    /** The store had no question to show, so the tap did nothing. */
    NotShown,
}

/**
 * Opens the store's own confirmation for the model download: over mobile data, or for an app that
 * wasn't installed from the store. [onResult] gets what became of it. A no-op where the platform
 * delivers nothing (iOS).
 */
@Composable
expect fun rememberDownloadConfirmation(onResult: (DownloadConfirmation) -> Unit): () -> Unit
