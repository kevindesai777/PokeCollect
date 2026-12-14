package com.pixel.pokecollect.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import coil3.Image
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.HttpException
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.SetKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Path

/**
 * Card images and set logos, fetched from TCGdex and cached on the phone (128 MB on disk, Kevin
 * 2026-12-03). Never bundled. Anything that fails shows the design system's placeholder and blocks
 * nothing. Off in the benchmark build, so UI snapshots and store screenshots carry no card art.
 */
class CardImages(
    val enabled: Boolean,
    private val context: PlatformContext,
    private val loader: ImageLoader?,
) {
    /**
     * URLs TCGdex has no image for this session (~8% of cards): not asked for again. Only those: a
     * failure without a connection is tried again the next time the row is composed.
     */
    private val missing = mutableSetOf<String>()
    private val missingLock = Mutex()

    /** Already in memory: shown in the first frame, so a scrolled-back row doesn't flash its placeholder. */
    fun cached(url: String): ImageBitmap? =
        loader?.memoryCache?.get(MemoryCache.Key(url))?.image?.toImageBitmap()

    suspend fun load(url: String): ImageBitmap? {
        val loader = loader ?: return null
        if (missingLock.withLock { url in missing }) return null
        val request = ImageRequest.Builder(context).data(url).memoryCacheKey(url).size(Size.ORIGINAL).build()
        return try {
            when (val result = loader.execute(request)) {
                is SuccessResult -> result.image.toImageBitmap()
                is ErrorResult -> {
                    if (isMissingImage(result.throwable)) missingLock.withLock { missing += url }
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val DISK_CACHE_BYTES = 128L * 1024 * 1024

        fun build(enabled: Boolean, context: PlatformContext, cacheDirectory: Path): CardImages {
            if (!enabled) return CardImages(enabled = false, context, loader = null)
            val loader = ImageLoader.Builder(context)
                .components { add(KtorNetworkFetcherFactory()) }
                .diskCache { DiskCache.Builder().directory(cacheDirectory).maxSizeBytes(DISK_CACHE_BYTES).build() }
                .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
                .build()
            return CardImages(enabled = true, context, loader)
        }
    }
}

/**
 * Whether a failed load means TCGdex has no such image (404, checked with curl 2026-12-03), which
 * won't change this session. No connection, a timeout or a 5xx is worth trying again.
 */
internal fun isMissingImage(error: Throwable): Boolean = error is HttpException && error.response.code == 404

/** A Coil image as Compose's bitmap: the design system takes an already-loaded [ImageBitmap]. */
internal expect fun Image.toImageBitmap(): ImageBitmap

val LocalCardImages = staticCompositionLocalOf<CardImages?> { null }

/** The image at [url], or null while it loads, when it fails, or when images are off. */
@Composable
fun rememberRemoteImage(url: String?): ImageBitmap? {
    val images = LocalCardImages.current
    if (url == null || images == null || !images.enabled) return null
    val cached = remember(url) { images.cached(url) }
    val loaded by produceState(cached, url) { if (value == null) value = images.load(url) }
    return loaded
}

/** TCGdex's asset URLs follow from the IDs, so the catalogue stores none. */
object TcgdexAssets {
    private const val BASE = "https://assets.tcgdex.net/en"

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
