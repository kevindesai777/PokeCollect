package com.pixel.pokecollect.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import coil3.Image
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ConnectivityChecker
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MainServerFailure
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.SetKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Path
import kotlin.time.Clock

/**
 * Card images and set logos, fetched from TCGdex and cached on the phone (128 MB on disk, Kevin
 * 2026-12-03). Never bundled. Anything that fails shows the design system's placeholder and blocks
 * nothing. Off in the benchmark build, so UI snapshots and store screenshots carry no card art.
 *
 * When TCGdex's image server fails a picture, a backup server is asked for the same one ([ImageServers]). When no server
 * can load them, [trouble] says why, for the screens' note (Kevin, 2026-12-16), until a picture arrives again.
 */
class CardImages internal constructor(
    val enabled: Boolean,
    private val context: PlatformContext,
    private val loader: ImageLoader?,
    private val analytics: Analytics,
    now: () -> Long,
) {
    /**
     * URLs TCGdex has no image for this session (~8% of cards): not asked for again. Only those: a
     * failure without a connection is tried again the next time the row is composed.
     */
    private val missing = mutableSetOf<String>()
    private val servers = ImageServers(now)
    private val lock = Mutex()

    /**
     * Coil's own check (Android's ConnectivityManager; always online elsewhere). Offline, Coil asks only for a cached
     * copy, and OkHttp answers a 504 when there's none: an HTTP error that isn't the server's (Pixel 8, 2026-12-16).
     */
    private val connectivity by lazy { ConnectivityChecker(context) }

    private val troubleNow = MutableStateFlow<ImageTrouble?>(null)

    /** Why pictures aren't loading, while they aren't: null once one arrives from the network. */
    val trouble: StateFlow<ImageTrouble?> = troubleNow.asStateFlow()

    private val failuresNow = MutableStateFlow(0)

    /** Every picture no server could load, counted from the start: a screen shows the note only after one of its own. */
    internal val failures: StateFlow<Int> = failuresNow.asStateFlow()

    private val reloadsNow = MutableStateFlow(0)

    /** Goes up when pictures load again after failing: [rememberRemoteImage]'s placeholders ask once more. */
    internal val reloads: StateFlow<Int> = reloadsNow.asStateFlow()

    private var backupReported = false
    private val troubleReported = mutableSetOf<ImageTrouble>()

    /** Already in memory: shown in the first frame, so a scrolled-back row doesn't flash its placeholder. */
    fun cached(url: String): ImageBitmap? =
        loader?.memoryCache?.get(MemoryCache.Key(url))?.image?.toImageBitmap()

    /**
     * The picture at [url] (always on the main server), from the memory or disk cache, else from the network: the main
     * server, then the backups (or the other way round, see [ImageServers]). Cached under [url] whichever server sent it.
     */
    suspend fun load(url: String): ImageBitmap? {
        val loader = loader ?: return null
        // Offline, only the cache can answer, and the main URL is its key: no backups to try.
        val online = connectivity.isOnline()
        val sources = lock.withLock {
            if (url in missing) return null
            if (online) servers.sources(url) else listOf(url)
        }
        var mainFailure: ImageFailure? = null
        var worst = ImageFailure.Unreachable
        for (source in sources) {
            val request = ImageRequest.Builder(context)
                .data(source)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .size(Size.ORIGINAL)
                .build()
            val result = try {
                loader.execute(request)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return null
            }
            when (result) {
                is SuccessResult -> {
                    // A cached picture says nothing about the servers: no lock while scrolling a set already seen.
                    if (result.dataSource == DataSource.NETWORK) {
                        record { loaded(fromNetwork = true, mainFailed = mainFailure != null) }
                        mainFailure?.let { reportBackup(it) }
                    }
                    return result.image.toImageBitmap()
                }
                is ErrorResult -> {
                    val failure = if (online) imageFailure(result.throwable) else ImageFailure.Unreachable
                    if (failure == ImageFailure.Missing) {
                        lock.withLock { missing += url }
                        return null
                    }
                    if (servers.isMain(source)) mainFailure = failure
                    if (failure == ImageFailure.ServerError) worst = failure
                }
            }
        }
        record { failed(url, worst) }
        failuresNow.update { it + 1 }
        return null
    }

    /** Asks again for the last picture no server could load. If it arrives, [trouble] clears and the placeholders reload. */
    suspend fun retry() {
        lock.withLock { servers.lastFailed }?.let { load(it) }
    }

    /** Applies [change], then publishes what it did, and reports a new kind of [trouble] once a session. */
    private suspend fun record(change: ImageServers.() -> Unit) = lock.withLock {
        servers.change()
        val trouble = servers.trouble
        if (trouble != null && trouble != troubleNow.value && troubleReported.add(trouble)) {
            analytics.track(AnalyticsEvent.CardImagesUnavailable(trouble))
        }
        troubleNow.value = trouble
        reloadsNow.value = servers.reloads
    }

    private suspend fun reportBackup(mainFailure: ImageFailure) = lock.withLock {
        if (backupReported) return@withLock
        backupReported = true
        val how = if (mainFailure == ImageFailure.ServerError) MainServerFailure.Error else MainServerFailure.Unreachable
        analytics.track(AnalyticsEvent.ImageBackupUsed(how))
    }

    companion object {
        private const val DISK_CACHE_BYTES = 128L * 1024 * 1024

        fun build(enabled: Boolean, context: PlatformContext, cacheDirectory: Path, analytics: Analytics): CardImages {
            val now = { Clock.System.now().toEpochMilliseconds() }
            if (!enabled) return CardImages(enabled = false, context, loader = null, analytics, now)
            val loader = ImageLoader.Builder(context)
                .components { add(KtorNetworkFetcherFactory()) }
                .diskCache { DiskCache.Builder().directory(cacheDirectory).maxSizeBytes(DISK_CACHE_BYTES).build() }
                .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
                .build()
            return CardImages(enabled = true, context, loader, analytics, now)
        }
    }
}

/** A Coil image as Compose's bitmap: the design system takes an already-loaded [ImageBitmap]. */
internal expect fun Image.toImageBitmap(): ImageBitmap

val LocalCardImages = staticCompositionLocalOf<CardImages?> { null }

/** The image at [url], or null while it loads, when it fails, or when images are off. */
@Composable
fun rememberRemoteImage(url: String?): ImageBitmap? {
    val images = LocalCardImages.current
    if (url == null || images == null || !images.enabled) return null
    // Placeholders ask again when pictures load again after failing (a server came back, or the phone did).
    val reloads by images.reloads.collectAsState()
    val cached = remember(url) { images.cached(url) }
    val loaded by produceState(cached, url, reloads) { if (value == null) value = images.load(url) }
    return loaded
}

/** TCGdex's asset URLs follow from the IDs, so the catalogue stores none. */
object TcgdexAssets {
    private const val BASE = "${ImageHosts.MAIN}/en"

    /** [card]'s image in [folder], the set [imageFolder] picks. */
    fun card(folder: CardSet, card: CatalogueCard, high: Boolean = false): String =
        "$BASE/${folder.serie}/${folder.id}/${card.number}/${if (high) "high" else "low"}.webp"

    /**
     * The set whose TCGdex folder holds [card]'s image, or null if [setsById] doesn't know it.
     * - A card filed from another set is in that set's folder: MEE 009–016 under mee, never 30th
     *   Celebration's (its own 009 is a different card). Hidden Fates' Shiny Vault names itself, as TCGdex
     *   keeps its images in sm/sma rather than its parent's folder (the catalogue build's OWN_IMAGE_FOLDERS).
     * - A subset's card is in its parent's folder (Brilliant Stars' TG01 under swsh9), unless the parent
     *   has its own card with that number: 30th Celebration's Classic Collection is numbered 001–030
     *   too, and me/30th/001 is Exeggcute, not the Classic Collection's Charizard. Those keep their own
     *   folder, which has nothing, so they show the placeholder.
     *
     * [ownNumbers] gives a set's card numbers, without cards filed from another set.
     */
    fun imageFolder(card: CatalogueCard, setsById: Map<String, CardSet>, ownNumbers: (setId: String) -> Set<String>): CardSet? {
        card.fromSetId?.let { return setsById[it] }
        val set = setsById[card.setId] ?: return null
        val parent = set.parentSetId?.let(setsById::get)
        return if (set.kind == SetKind.Subset && parent != null && card.number !in ownNumbers(parent.id)) parent else set
    }

    /** Subsets and McDonald's sets have none on TCGdex; the screen shows the set's code instead. */
    fun logo(set: CardSet): String = "$BASE/${set.serie}/${set.id}/logo.webp"
}
