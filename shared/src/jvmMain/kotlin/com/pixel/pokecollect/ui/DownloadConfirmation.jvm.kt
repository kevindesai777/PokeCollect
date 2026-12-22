package com.pixel.pokecollect.ui

import androidx.compose.runtime.Composable
import org.koin.mp.KoinPlatform

/**
 * The JVM only runs tests: the store answers whatever a test put in Koin, or nothing. Read at the tap, from the Koin
 * that's running: Compose's getKoin() keeps the first test's, closed since.
 */
@Composable
actual fun rememberDownloadConfirmation(onResult: (DownloadConfirmation) -> Unit): () -> Unit =
    { KoinPlatform.getKoin().getOrNull<DownloadConfirmation>()?.let(onResult) }
