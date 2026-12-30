package com.pixel.pokecollect.images

import androidx.compose.ui.graphics.ImageBitmap
import coil3.network.HttpException

/**
 * TCGdex's image server and its regional servers to fall back on (Kevin, 2026-12-16). assets.tcgdex.net sends the
 * Americas to na-east and everyone else to eu-west. Each server also answers at its own name, which its certificate
 * lists; TCGdex doesn't document them. On 2026-12-16 na-east answered every request with a 503 for hours while eu-west
 * and as-south served the same pictures. `scripts/check_image_servers.sh` reads these names and checks each backup
 * before every release.
 */
internal object ImageHosts {
    const val MAIN = "https://assets.tcgdex.net"
    val backups = listOf("https://assets.eu-west.tcgdex.net", "https://assets.as-south.tcgdex.net")
}

/** Why card pictures aren't loading, for the screens' note. */
enum class ImageTrouble {
    /** The image servers answer, with errors: they're down. */
    ServerDown,

    /** No server answers at all: almost always, the phone is offline. */
    Offline,
}

/** How one server failed one picture. */
internal enum class ImageFailure {
    /** A 404: TCGdex has no such picture (checked with curl 2026-12-03). That won't change this session, on any server. */
    Missing,

    /** Any other HTTP error: the server is there, but failing. */
    ServerError,

    /** No answer: no connection, a timeout, a failed TLS handshake (na-east's expired certificate, 2026-12-02). */
    Unreachable,
}

/** Asks one server for one picture, cached under [key] (its main-server URL). Coil in the app; a fake server in tests. */
internal interface ImageFetch {
    suspend fun fetch(source: String, key: String): Fetched

    /** Whether the picture cached under [key] is on the phone, so that [fetch] answers without the network. */
    suspend fun isOnThePhone(key: String): Boolean
}

/** What one server gave for one picture. */
internal sealed interface Fetched {
    /** The picture, [fromNetwork] or from the phone's caches. [image] makes the bitmap a screen draws. */
    class Picture(val fromNetwork: Boolean, val image: () -> ImageBitmap) : Fetched

    class Failed(val failure: ImageFailure) : Fetched
}

internal fun imageFailure(error: Throwable): ImageFailure = when {
    error is HttpException && error.response.code == 404 -> ImageFailure.Missing
    error is HttpException -> ImageFailure.ServerError
    else -> ImageFailure.Unreachable
}

/**
 * Which server to ask for a picture, and whether pictures are failing. [CardImages] calls it under its lock; it does no
 * loading of its own, so the tests drive it directly.
 * - The main server first. After it fails a picture that a backup then serves, the backups come first for
 *   [BACKUPS_FIRST_MS], so every picture doesn't wait for the main server to fail; then the main one gets another go.
 * - [trouble] after [TROUBLE_AFTER] pictures no server could load, with no answer from a server in between: a picture
 *   from the network, or a 404. Pictures from the phone's cache don't count either way: they load offline too.
 */
internal class ImageServers(
    private val now: () -> Long,
    private val main: String = ImageHosts.MAIN,
    private val backups: List<String> = ImageHosts.backups,
) {
    private var backupsFirstUntil = Long.MIN_VALUE
    private var failures = 0

    var trouble: ImageTrouble? = null
        private set

    /** The last picture no server could load: what a retry asks for again. */
    var lastFailed: String? = null
        private set

    /** Goes up when a server answers after pictures failed: the placeholders ask again. */
    var reloads = 0
        private set

    /** Where to ask for [url], in order. A URL that isn't on the main server has nowhere else to go. */
    fun sources(url: String): List<String> {
        if (!isMain(url)) return listOf(url)
        val path = url.removePrefix(main)
        val others = backups.map { it + path }
        return if (now() < backupsFirstUntil) others + url else listOf(url) + others
    }

    fun isMain(source: String): Boolean = source.startsWith("$main/")

    /**
     * A server answered from the network: a picture, or a 404 (no such picture, but the server works). [mainFailed]:
     * the main server failed it before a backup answered.
     */
    fun answered(mainFailed: Boolean) {
        if (mainFailed) backupsFirstUntil = now() + BACKUPS_FIRST_MS
        if (failures > 0 || trouble != null) reloads++
        failures = 0
        trouble = null
        lastFailed = null
    }

    /** No server could load [url]. [failure] is the most telling answer: an HTTP error over no answer. */
    fun failed(url: String, failure: ImageFailure) {
        failures++
        lastFailed = url
        if (failures >= TROUBLE_AFTER) {
            trouble = if (failure == ImageFailure.ServerError) ImageTrouble.ServerDown else ImageTrouble.Offline
        }
    }

    companion object {
        const val BACKUPS_FIRST_MS = 5 * 60_000L
        const val TROUBLE_AFTER = 3
    }
}
