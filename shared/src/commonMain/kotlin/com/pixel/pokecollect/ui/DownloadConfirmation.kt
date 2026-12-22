package com.pixel.pokecollect.ui

import androidx.compose.runtime.Composable

/** What became of the store's own question about the model download. */
enum class DownloadConfirmation {
    Accepted,

    /** Turned down, or closed without an answer. */
    Declined,

    /** The store's question didn't open: it had none, even asked again, or the one it had no longer worked. */
    NotShown,
}

/** Where the store's question stands on screen, after a tap on the download's own button. */
enum class StoreQuestion { None, Asking, DidNotOpen }

/**
 * Opens the store's own confirmation for the model download: over mobile data, or for an app that
 * wasn't installed from the store. It can take a few seconds, when the store has to be asked for it
 * again. [onResult] gets what became of it. A no-op where the platform delivers nothing (iOS).
 */
@Composable
expect fun rememberDownloadConfirmation(onResult: (DownloadConfirmation) -> Unit): () -> Unit
