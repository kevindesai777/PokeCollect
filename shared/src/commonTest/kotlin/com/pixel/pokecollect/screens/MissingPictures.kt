package com.pixel.pokecollect.screens

import androidx.compose.ui.graphics.ImageBitmap
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.images.CardImages
import com.pixel.pokecollect.images.Fetched
import com.pixel.pokecollect.images.ImageFailure
import com.pixel.pokecollect.images.ImageFetch
import kotlinx.coroutines.CompletableDeferred

/**
 * An image server that has no picture for the addresses [without] picks, and a blank one (never card art) for the rest.
 * [failure] is how it says so: a 404, unless a test takes the server down. It answers once [answering] is complete.
 */
internal class BlankPictures(private val without: (String) -> Boolean) : ImageFetch {
    var failure = ImageFailure.Missing
    var answering = CompletableDeferred(Unit)

    override suspend fun isOnThePhone(key: String) = false

    override suspend fun fetch(source: String, key: String): Fetched {
        answering.await()
        return if (without(key)) Fetched.Failed(failure) else Fetched.Picture(fromNetwork = true) { ImageBitmap(63, 88) }
    }

    fun cardImages(analytics: Analytics) =
        CardImages(enabled = true, fetch = this, inMemory = { null }, isOnline = { true }, analytics = analytics, now = { 0L })
}
