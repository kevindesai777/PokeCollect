package com.pixel.pokecollect.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.SetKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.Path
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/**
 * Card images and set logos, fetched from TCGdex and cached on the phone (128 MB on disk, Kevin
 * 2026-12-03). Never bundled. Anything that fails shows the design system's placeholder and blocks
 * nothing. Off in the benchmark build, so UI snapshots and store screenshots carry no card art.
 *
 * When TCGdex's image server fails a picture, a backup server is asked for the same one ([ImageServers]). When no server
 * can load them, [trouble] says why, for the screens' note (Kevin, 2026-12-16), and [retryWhileFailing] asks again every
 * 30 s until a server answers. Coil sits behind [ImageFetch], so the tests can play the servers.
 */
class CardImages internal constructor(
    val enabled: Boolean,
    private val fetch: ImageFetch?,
    private val inMemory: (url: String) -> ImageBitmap?,
    /** Offline, only the phone's cache can answer: a failure then is the connection's, never the server's. */
    private val isOnline: () -> Boolean,
    private val analytics: Analytics,
    now: () -> Long,
) {
    /**
     * Addresses with no picture this session, by a server's 404: not asked for again. Only those: a failure without a
     * connection is tried again the next time the row is composed. 575 of the 20,837 cards had none at any of their
     * addresses on 2026-12-30.
     */
    private val missing = MutableStateFlow<Set<String>>(emptySet())
    private val servers = ImageServers(now)
    private val lock = Mutex()

    private val troubleNow = MutableStateFlow<ImageTrouble?>(null)

    /** Why pictures aren't loading, while they aren't: null once a server answers again. */
    val trouble: StateFlow<ImageTrouble?> = troubleNow.asStateFlow()

    private val failuresNow = MutableStateFlow(0)

    /** Every picture no server could load, counted from the start: a screen shows the note only after one of its own. */
    internal val failures: StateFlow<Int> = failuresNow.asStateFlow()

    private val reloadsNow = MutableStateFlow(0)

    /** Goes up when a server answers after pictures failed: [rememberRemoteImage]'s placeholders ask once more. */
    internal val reloads: StateFlow<Int> = reloadsNow.asStateFlow()

    private var backupReported = false
    private val troubleReported = mutableSetOf<ImageTrouble>()

    /** Already in memory: shown in the first frame, so a scrolled-back row doesn't flash its placeholder. */
    fun cached(url: String): ImageBitmap? {
        inMemory(url)?.let { return it }
        if (url !in missing.value) return null
        for (address in TcgdexAssets.addresses(url)) {
            inMemory(address)?.let { return it }
            if (address !in missing.value) return null
        }
        return null
    }

    /** The picture at [url] (always on the main server), or null while there's none. See [picture]. */
    suspend fun load(url: String): ImageBitmap? = picture(url)?.image?.invoke()

    /**
     * The picture at [url] ([ask]), or where TCGdex has none there, at the next of its [TcgdexAssets.addresses]: the
     * English card (the same artwork) or the card's other size, so the row shows the card rather than a placeholder.
     */
    internal suspend fun picture(url: String): Fetched.Picture? {
        for (address in TcgdexAssets.addresses(url)) {
            ask(address, standIns = TcgdexAssets.standIns(url))?.let { return it }
            // No server answered: nobody knows whether there's a picture here, and the next address would fail too.
            if (address !in missing.value) return null
        }
        return null
    }

    /**
     * Whether a server has said there's no picture at any address of [url]: what a screen's "No picture yet" needs.
     * False while that isn't known, so never while loading, offline or with the servers down.
     */
    internal fun hasNone(url: String): Boolean =
        enabled && url in missing.value && TcgdexAssets.addresses(url).all { it in missing.value }

    /** Whether none of [urls] has a picture ([hasNone]), now and as the servers' answers come in. */
    internal fun noneOf(urls: List<String>): Flow<Boolean> = missing.map { urls.all(::hasNone) }.distinctUntilChanged()

    /**
     * Asks for the rest of [urls] once the first turns out to have no picture, a few at a time and until one has: only
     * then can a screen say that none of them does. The first card's row asks for its own, so cards with pictures cost
     * nothing more. Only the first: on a small phone there's no room for a second row under a set's header (2026-12-30
     * review). From the last one back: those rows aren't on screen asking too, and where only a set's newest cards have
     * none (the promos, newest first), the last ones have.
     */
    internal suspend fun askForTheRest(urls: List<String>) {
        val first = urls.firstOrNull() ?: return
        missing.first { hasNone(first) }
        for (few in urls.drop(1).asReversed().chunked(ASK_AT_ONCE)) {
            val none = coroutineScope { few.map { async { hasNone(it) || (picture(it) == null && hasNone(it)) } }.awaitAll() }
            if (false in none) return
        }
    }

    /**
     * The first of [addresses] whose picture is on the phone. For when no server answers: this session can't know then
     * whether TCGdex has the one asked for. The phone alone is asked, whatever [isOnline] says (on iOS it's always
     * true), and like any cached picture it's no failure: a set seen before says nothing offline.
     */
    private suspend fun onThePhone(addresses: List<String>): Fetched.Picture? {
        val fetch = fetch ?: return null
        for (address in addresses) {
            try {
                if (fetch.isOnThePhone(address)) (fetch.fetch(address, key = address) as? Fetched.Picture)?.let { return it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Not readable: the next one may be.
            }
        }
        return null
    }

    /**
     * The picture at [url] from the phone's caches, else from the network: the main server, then the backups (or the
     * other way round, see [ImageServers]). Offline, only the cache is asked: it's keyed by [url]. When no server answers,
     * the first of [standIns] on the phone.
     */
    private suspend fun ask(url: String, standIns: List<String>): Fetched.Picture? {
        val fetch = fetch ?: return null
        val online = isOnline()
        val sources = lock.withLock {
            if (url in missing.value) return null
            if (online) servers.sources(url) else listOf(url)
        }
        var mainFailure: ImageFailure? = null
        var worst = ImageFailure.Unreachable
        for (source in sources) {
            val fetched = try {
                fetch.fetch(source, key = url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Fetched.Failed(ImageFailure.Unreachable)
            }
            when (fetched) {
                is Fetched.Picture -> {
                    // A cached picture says nothing about the servers: no lock while scrolling a set already seen.
                    if (fetched.fromNetwork) {
                        record { answered(mainFailed = mainFailure != null) }
                        mainFailure?.let { reportBackup(it) }
                    }
                    return fetched
                }
                is Fetched.Failed -> {
                    val failure = if (online) fetched.failure else ImageFailure.Unreachable
                    if (failure == ImageFailure.Missing) {
                        missing.update { it + url }
                        // TCGdex has no such picture, but that's an answer: the server works again.
                        record { answered(mainFailed = mainFailure != null) }
                        return null
                    }
                    if (servers.isMain(source)) mainFailure = failure
                    if (failure == ImageFailure.ServerError) worst = failure
                }
            }
        }
        onThePhone(standIns)?.let { return it }
        record { failed(url, worst) }
        failuresNow.update { it + 1 }
        return null
    }

    /** Asks again for the last picture no server could load. If a server answers, [trouble] clears and the placeholders reload. */
    internal suspend fun retry() {
        lock.withLock { servers.lastFailed }?.let { picture(it) }
    }

    /**
     * While pictures fail, asks again for the last one every [RETRY_EVERY]. Returns once a server answers and [trouble]
     * clears, by a retry or by any other picture. A screen runs it while it shows the note; leaving the screen stops it.
     */
    suspend fun retryWhileFailing() {
        while (troubleNow.value != null) {
            delay(RETRY_EVERY)
            if (troubleNow.value == null) return
            retry()
        }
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
        internal val RETRY_EVERY = 30.seconds

        /** How many cards [askForTheRest] asks for together: OkHttp sends one server five requests at a time. */
        private const val ASK_AT_ONCE = 4

        fun build(enabled: Boolean, context: PlatformContext, cacheDirectory: Path, analytics: Analytics): CardImages {
            val now = { Clock.System.now().toEpochMilliseconds() }
            if (!enabled) return CardImages(enabled = false, fetch = null, inMemory = { null }, isOnline = { true }, analytics, now)
            val loader = ImageLoader.Builder(context)
                .components { add(KtorNetworkFetcherFactory()) }
                .diskCache { DiskCache.Builder().directory(cacheDirectory).maxSizeBytes(DISK_CACHE_BYTES).build() }
                .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
                .build()
            // Coil's own check: Android's ConnectivityManager, always online elsewhere. Offline, Coil asks only for a
            // cached copy, and OkHttp answers a 504 when there's none, which looked like the server (Pixel 8, 2026-12-16).
            val connectivity = ConnectivityChecker(context)
            return CardImages(
                enabled = true,
                fetch = CoilFetch(context, loader),
                inMemory = { url -> loader.memoryCache?.get(MemoryCache.Key(url))?.image?.toImageBitmap() },
                isOnline = connectivity::isOnline,
                analytics = analytics,
                now = now,
            )
        }
    }
}

/** One request through Coil: its memory cache, its disk cache, then [source]. Cached under [key] whichever server sent it. */
private class CoilFetch(private val context: PlatformContext, private val loader: ImageLoader) : ImageFetch {
    override suspend fun fetch(source: String, key: String): Fetched {
        val request = ImageRequest.Builder(context)
            .data(source)
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .size(Size.ORIGINAL)
            .build()
        return when (val result = loader.execute(request)) {
            is SuccessResult -> Fetched.Picture(fromNetwork = result.dataSource == DataSource.NETWORK) { result.image.toImageBitmap() }
            is ErrorResult -> Fetched.Failed(imageFailure(result.throwable))
        }
    }

    // Asked of the caches themselves: with its network policy off, Coil still sends the request, and only OkHttp
    // knows to answer it from the phone.
    override suspend fun isOnThePhone(key: String): Boolean = withContext(Dispatchers.IO) {
        loader.memoryCache?.get(MemoryCache.Key(key)) != null || loader.diskCache?.openSnapshot(key)?.use { true } == true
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

/**
 * True once a server has said there's no picture of the card at [url] (its small one's address), in any size or language.
 * Never while it loads, offline, with the servers down, or with images off.
 */
@Composable
fun rememberNoPicture(url: String?): Boolean = rememberNoneOf(listOfNotNull(url))

/**
 * True once a server has said that of every card in [urls], two or more: it asks for the ones no row has asked for yet,
 * if the first has none ([CardImages.askForTheRest]).
 */
@Composable
fun rememberNoPictures(urls: List<String>): Boolean {
    val cards = if (urls.size < 2) emptyList() else urls
    val images = LocalCardImages.current
    if (images != null && images.enabled && cards.isNotEmpty()) {
        // Pictures load again after failing: whatever wasn't answered is asked for once more.
        val reloads by images.reloads.collectAsState()
        LaunchedEffect(images, cards, reloads) { images.askForTheRest(cards) }
    }
    return rememberNoneOf(cards)
}

@Composable
private fun rememberNoneOf(urls: List<String>): Boolean {
    val images = LocalCardImages.current
    if (images == null || !images.enabled || urls.isEmpty()) return false
    // Known already on the first frame when the list has asked, so a card's page doesn't move as it opens.
    // Keyed, so one set of cards never answers for another.
    return key(images, urls) { remember { images.noneOf(urls) }.collectAsState(urls.all(images::hasNone)).value }
}

/** TCGdex's asset URLs follow from the IDs, so the catalogue stores none. */
object TcgdexAssets {
    private const val LOW = "/low.webp"
    private const val HIGH = "/high.webp"

    /**
     * The sets whose pictures TCGdex keeps under another name than their ID, by set ID. Shining Legends and Dragon
     * Majesty have 76 and all 78 of their English pictures here, and their English logos; their French logos, and two
     * English pictures that are in both, are in the ID's own folder (checked 2026-12-30). So [addresses] has that one too.
     */
    private val PICTURE_FOLDERS = mapOf("sm3.5" to "sm35", "sm7.5" to "sm75")

    private val CardSet.pictureFolder: String get() = PICTURE_FOLDERS[id] ?: id

    private fun base(language: CardLanguage) = "${ImageHosts.MAIN}/${language.code}"

    /** [url]'s picture of the English card, or null when it's that one already. */
    private fun inEnglish(url: String): String? = CardLanguage.entries.filter { it != CardLanguage.English }
        .firstOrNull { url.startsWith(base(it) + "/") }
        ?.let { base(CardLanguage.English) + url.removePrefix(base(it)) }

    /** The card's other size: six English cards have only the large picture, and four French ones only the small (2026-12-30). */
    private fun otherSize(url: String): String? = when {
        url.endsWith(LOW) -> url.removeSuffix(LOW) + HIGH
        url.endsWith(HIGH) -> url.removeSuffix(HIGH) + LOW
        else -> null
    }

    private fun inTheIdsFolder(url: String): String? = PICTURE_FOLDERS.entries
        .firstOrNull { (_, folder) -> "/$folder/" in url }
        ?.let { (id, folder) -> url.replace("/$folder/", "/$id/") }

    /**
     * Everywhere the picture at [url] may be, best first. Each is asked for only after a 404 for the ones before it, and
     * 404s are forgotten between launches, so the order is also about how many a card without a French picture costs:
     * - a small picture: in English next, as before (520 French cards have neither size), then the large ones;
     * - a large one: the small one in its own language, which the list has shown already, then English;
     * - a logo: its own language in both folders, then English.
     *
     * Then, for a card, all of those in the folder named after the set's ID ([PICTURE_FOLDERS]).
     */
    fun addresses(url: String): List<String> {
        val other = otherSize(url)
            ?: return listOfNotNull(url, inEnglish(url)).flatMap { listOfNotNull(it, inTheIdsFolder(it)) }
        val inFolder = if (url.endsWith(LOW)) {
            listOfNotNull(url, inEnglish(url), other, inEnglish(other))
        } else {
            listOfNotNull(url, other, inEnglish(url), inEnglish(other))
        }
        return inFolder + inFolder.mapNotNull(::inTheIdsFolder)
    }

    /**
     * Which of [addresses] may stand in for [url] from the phone while no server answers. Not a smaller picture than the
     * one asked for: the card page shows the small one by itself, and has to keep asking for the large one.
     */
    fun standIns(url: String): List<String> = addresses(url).drop(1).filter { url.endsWith(LOW) || !it.endsWith(LOW) }

    /** [card]'s image in [folder], the set [imageFolder] picks. */
    fun card(folder: CardSet, card: CatalogueCard, high: Boolean = false, language: CardLanguage = CardLanguage.English): String =
        "${base(language)}/${folder.serie}/${folder.pictureFolder}/${card.number}${if (high) HIGH else LOW}"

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
    fun logo(set: CardSet, language: CardLanguage = CardLanguage.English): String = "${base(language)}/${set.serie}/${set.pictureFolder}/logo.webp"
}
