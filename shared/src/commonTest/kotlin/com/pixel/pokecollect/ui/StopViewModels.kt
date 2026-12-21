package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

/**
 * Stops [viewModels] and waits until their coroutines have finished, before a test puts Dispatchers.Main back. Only
 * cancelled, one could still be running on Main when the next test set it, which fails that test ("Dispatchers.Main
 * is used concurrently with setting it"; seen on the JVM, 2026-12-21).
 */
fun stopViewModels(viewModels: List<ViewModel>) = runBlocking {
    viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
}
