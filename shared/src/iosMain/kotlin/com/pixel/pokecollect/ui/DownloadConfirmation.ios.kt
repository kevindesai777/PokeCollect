package com.pixel.pokecollect.ui

import androidx.compose.runtime.Composable

@Composable
actual fun rememberDownloadConfirmation(onResult: (DownloadConfirmation) -> Unit): () -> Unit = {}
