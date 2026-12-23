package com.pixel.pokecollect.voice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import org.koin.mp.KoinPlatform

/** What a test's person says when asked for the microphone. */
class MicrophoneAnswer(var granted: Boolean)

/** The JVM only runs tests, with a fake recognizer: granted, as on iOS, unless a test's [MicrophoneAnswer] says no. */
@Composable
actual fun rememberMicrophonePermission(onResult: (granted: Boolean) -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onResult)
    return remember { { latest(KoinPlatform.getKoin().getOrNull<MicrophoneAnswer>()?.granted ?: true) } }
}
