package com.pixel.pokecollect.images

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MainServerFailure
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * [CardImages] against TCGdex's servers played by [FakeServers], in virtual time: the backup, the note's trouble, and
 * the 30 s retry while pictures fail, which stops once a server answers (Kevin, 2026-12-16).
 */
class CardImagesRetryTest {

    /** TCGdex's servers and the phone's cache, as each test sets them. Every network request is logged with its time. */
    private class FakeServers(private val clock: () -> Long) : ImageFetch {
        var online = true
        var mainUp = false
        var backupsUp = false

        /** Pictures TCGdex doesn't have: a 404 from a server that's up. */
        val absent = mutableSetOf<String>()

        /** What's in the phone's cache, by key: Coil answers from it without the network. */
        val cached = mutableSetOf<String>()
        val asked = mutableListOf<Pair<Long, String>>()

        override suspend fun isOnThePhone(key: String) = key in cached

        override suspend fun fetch(source: String, key: String): Fetched {
            if (key in cached) return Fetched.Picture(fromNetwork = false) { error("not drawn in tests") }
            asked += clock() to source
            // Offline, Coil asks OkHttp for a cached copy only, and OkHttp answers a 504.
            if (!online) return Fetched.Failed(ImageFailure.ServerError)
            val up = if (source.startsWith("${ImageHosts.MAIN}/")) mainUp else backupsUp
            return when {
                !up -> Fetched.Failed(ImageFailure.ServerError)
                key in absent -> Fetched.Failed(ImageFailure.Missing)
                else -> {
                    cached += key
                    Fetched.Picture(fromNetwork = true) { error("not drawn in tests") }
                }
            }
        }
    }

    private class RecordedAnalytics : Analytics {
        val events = mutableListOf<AnalyticsEvent>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }

        override fun setSharing(on: Boolean) {}
    }

    private fun url(number: Int) = "${ImageHosts.MAIN}/en/neo/neo3/$number/low.webp"

    private fun large(number: Int) = url(number).replace("/low.", "/high.")

    private fun String.inFrench() = replace("/en/", "/fr/")

    private fun TestScope.servers() = FakeServers { testScheduler.currentTime }

    private fun TestScope.images(
        servers: FakeServers,
        analytics: Analytics = RecordedAnalytics(),
        isOnline: () -> Boolean = { servers.online },
    ) = CardImages(
        enabled = true,
        fetch = servers,
        inMemory = { null },
        isOnline = isOnline,
        analytics = analytics,
        now = { testScheduler.currentTime },
    )

    /** Three pictures no server can load: the note's threshold. */
    private suspend fun CardImages.failThree() {
        for (number in 1..3) assertNull(picture(url(number)))
    }

    /** Moves virtual time to [ms] and runs what's due then. */
    private fun TestScope.at(ms: Long) {
        advanceTimeBy(ms - testScheduler.currentTime)
        runCurrent()
    }

    /** Asking for [number]: the main server, then each backup. */
    private fun everywhere(time: Long, number: Int) = listOf(time to url(number)) +
        ImageHosts.backups.map { time to url(number).replace(ImageHosts.MAIN, it) }

    @Test
    fun whilePicturesFailItAsksForTheLastOneEvery30Seconds() = runTest {
        val servers = servers()
        val images = images(servers)
        images.failThree()
        assertEquals(ImageTrouble.ServerDown, images.trouble.value)
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        at(29_999)
        assertEquals(emptyList(), servers.asked, "nothing before 30 s")
        at(30_000)
        assertEquals(everywhere(30_000, 3), servers.asked)
        at(60_000)
        assertEquals(everywhere(30_000, 3) + everywhere(60_000, 3), servers.asked)
        at(89_999)
        assertEquals(6, servers.asked.size, "nothing between retries")
        assertEquals(ImageTrouble.ServerDown, images.trouble.value)
        assertTrue(retrying.isActive)

        // The screen goes: no more retries.
        retrying.cancel()
        at(10 * 60_000)
        assertEquals(6, servers.asked.size)
    }

    @Test
    fun itStopsOnceTheServerIsBack() = runTest {
        val servers = servers()
        val images = images(servers)
        images.failThree()
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        at(30_000)
        assertEquals(ImageTrouble.ServerDown, images.trouble.value)
        servers.mainUp = true
        at(60_000)
        assertEquals(everywhere(30_000, 3) + listOf(60_000L to url(3)), servers.asked)
        assertNull(images.trouble.value)
        assertEquals(1, images.reloads.value, "the placeholders ask again")
        assertTrue(retrying.isCompleted)

        at(60 * 60_000)
        assertEquals(4, servers.asked.size, "not one request after the server answered")
    }

    @Test
    fun itStopsWhenABackupServesTheRetry() = runTest {
        val servers = servers()
        val images = images(servers)
        images.failThree()
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        servers.backupsUp = true
        at(30_000)
        assertEquals(everywhere(30_000, 3).take(2), servers.asked, "the main server, then eu-west, which answers")
        assertNull(images.trouble.value)
        assertTrue(retrying.isCompleted)
    }

    @Test
    fun itStopsWithoutAskingWhenAnotherPictureArrivesFirst() = runTest {
        val servers = servers()
        val images = images(servers)
        images.failThree()

        val retrying = launch { images.retryWhileFailing() }
        at(10_000)
        // The person scrolls to a new card while the server is back.
        servers.mainUp = true
        assertNotNull(images.picture(url(4)))
        assertNull(images.trouble.value)
        servers.asked.clear()

        at(10 * 60_000)
        assertEquals(emptyList(), servers.asked)
        assertTrue(retrying.isCompleted)
    }

    @Test
    fun aPictureTcgdexDoesntHaveStillEndsTheRetries() = runTest {
        val servers = servers()
        val images = images(servers)
        servers.absent += listOf(url(3), large(3))
        images.failThree()
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        servers.mainUp = true
        at(30_000)
        // A 404 is an answer: the server works, so the note goes and the retries stop.
        assertEquals(listOf(30_000L to url(3), 30_000L to large(3)), servers.asked)
        assertNull(images.trouble.value)
        assertTrue(retrying.isCompleted)
        at(10 * 60_000)
        assertEquals(2, servers.asked.size)
    }

    @Test
    fun offlineItAsksOnlyTheCacheUntilTheConnectionIsBack() = runTest {
        val servers = servers()
        servers.online = false
        servers.mainUp = true
        val images = images(servers)
        images.failThree()
        assertEquals(ImageTrouble.Offline, images.trouble.value)
        assertEquals(3, servers.asked.size, "no backups offline: only the cache can answer")
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        at(30_000)
        assertEquals(listOf(30_000L to url(3)), servers.asked)
        assertEquals(ImageTrouble.Offline, images.trouble.value)
        servers.online = true
        at(60_000)
        assertNull(images.trouble.value)
        assertTrue(retrying.isCompleted)
    }

    @Test
    fun aPictureFromThePhonesCacheDoesntEndTheRetries() = runTest {
        val servers = servers()
        val images = images(servers)
        images.failThree()
        servers.cached += url(9)
        servers.asked.clear()

        assertNotNull(images.picture(url(9)))
        assertEquals(emptyList(), servers.asked)
        assertEquals(ImageTrouble.ServerDown, images.trouble.value)

        val retrying = launch { images.retryWhileFailing() }
        at(30_000)
        assertEquals(everywhere(30_000, 3), servers.asked)
        assertTrue(retrying.isActive)
        retrying.cancel()
    }

    @Test
    fun withNothingFailingThereIsNothingToRetry() = runTest {
        val servers = servers()
        servers.mainUp = true
        val images = images(servers)
        assertNotNull(images.picture(url(1)))
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        runCurrent()
        assertTrue(retrying.isCompleted)
        at(60_000)
        assertEquals(emptyList(), servers.asked)
    }

    @Test
    fun theBackupServesWhatTheMainServerFailsThenGoesFirstForFiveMinutes() = runTest {
        val servers = servers()
        servers.backupsUp = true
        val analytics = RecordedAnalytics()
        val images = images(servers, analytics)

        assertNotNull(images.picture(url(1)))
        assertEquals(everywhere(0, 1).take(2), servers.asked)
        servers.asked.clear()
        assertNotNull(images.picture(url(2)))
        assertEquals(listOf(0L to url(2).replace(ImageHosts.MAIN, ImageHosts.backups.first())), servers.asked)
        assertNull(images.trouble.value)
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.ImageBackupUsed(MainServerFailure.Error)), analytics.events)

        // Five minutes on, the main server is asked first again.
        servers.mainUp = true
        servers.asked.clear()
        at(ImageServers.BACKUPS_FIRST_MS)
        assertNotNull(images.picture(url(3)))
        assertEquals(listOf(ImageServers.BACKUPS_FIRST_MS to url(3)), servers.asked)
    }

    @Test
    fun aMissingPictureIsntAskedOfTheBackupsOrAgain() = runTest {
        val servers = servers()
        servers.mainUp = true
        servers.absent += listOf(url(1), large(1))
        val images = images(servers)

        assertNull(images.picture(url(1)))
        assertNull(images.picture(url(1)))
        assertEquals(listOf(0L to url(1), 0L to large(1)), servers.asked, "each size once, and no backup")
        assertNull(images.trouble.value)
    }

    @Test
    fun eachKindOfTroubleIsReportedOnceASession() = runTest {
        val servers = servers()
        val analytics = RecordedAnalytics()
        val images = images(servers, analytics)

        images.failThree()
        servers.mainUp = true
        assertNotNull(images.picture(url(4)))
        servers.mainUp = false
        images.failThree()
        servers.online = false
        images.failThree()

        assertEquals(
            listOf<AnalyticsEvent>(
                AnalyticsEvent.CardImagesUnavailable(ImageTrouble.ServerDown),
                AnalyticsEvent.CardImagesUnavailable(ImageTrouble.Offline),
            ),
            analytics.events,
        )
    }

    /** A French card's picture: its own, or the English one where TCGdex has none, never asked for twice in a visit. */
    @Test
    fun aFrenchCardWithoutAPictureShowsTheEnglishOne() = runTest {
        val servers = servers().apply { mainUp = true }
        val images = images(servers)
        val french = url(1).replace("/en/", "/fr/")
        assertNotNull(images.picture(french))
        assertEquals(listOf(french), servers.asked.map { it.second }, "it has its own: English isn't asked for")

        servers.asked.clear()
        val absent = url(2).inFrench()
        servers.absent += listOf(absent, large(2).inFrench())
        assertNotNull(images.picture(absent))
        assertEquals(listOf(absent, url(2)), servers.asked.map { it.second }, "one 404, then English")
        assertNotNull(images.picture(absent))
        assertEquals(2, servers.asked.size, "the second time, from the phone")
        assertNull(images.trouble.value)
    }

    /** Rocket's Mission and five more have only the large picture: the list shows that one, not a placeholder. */
    @Test
    fun aCardWithoutItsSmallPictureShowsTheLargeOne() = runTest {
        val servers = servers().apply { mainUp = true; absent += url(1) }
        val images = images(servers)
        assertNotNull(images.picture(url(1)))
        assertEquals(listOf(url(1), large(1)), servers.asked.map { it.second })
        assertFalse(images.hasNone(url(1)))
        assertNull(images.trouble.value)
    }

    /** Four French cards have only the small picture: their page shows that one, not the English card. */
    @Test
    fun aFrenchCardWithoutItsLargePictureShowsItsSmallOne() = runTest {
        val servers = servers().apply { mainUp = true; absent += large(1).inFrench() }
        assertNotNull(images(servers).picture(large(1).inFrench()))
        assertEquals(listOf(large(1).inFrench(), url(1).inFrench()), servers.asked.map { it.second })
    }

    /** Shining Legends in French: its logo is in the folder named after its ID, and the English one isn't shown instead. */
    @Test
    fun aFrenchLogoInTheOtherFolderComesBeforeTheEnglishOne() = runTest {
        val servers = servers().apply { mainUp = true; absent += "${ImageHosts.MAIN}/fr/sm/sm35/logo.webp" }
        assertNotNull(images(servers).picture("${ImageHosts.MAIN}/fr/sm/sm35/logo.webp"))
        assertEquals("${ImageHosts.MAIN}/fr/sm/sm3.5/logo.webp", servers.asked.last().second)
    }

    /** A row scrolled back shows its stand-in in the first frame, once the session knows there's nothing better. */
    @Test
    fun aStandInAlreadyInMemoryShowsAtOnce() = runTest {
        val picture = NoBitmap
        val servers = servers().apply { mainUp = true; absent += url(1) }
        val images = CardImages(
            enabled = true, fetch = servers, inMemory = { if (it == large(1)) picture else null }, isOnline = { true },
            analytics = RecordedAnalytics(), now = { 0L },
        )
        assertNull(images.cached(url(1)), "the small one may still come")
        images.picture(url(1))
        assertSame(picture, images.cached(url(1)))
    }

    /**
     * Offline, the small picture doesn't pass for the large one: the card page shows the small one by itself, and the
     * large one has to stay unloaded to be asked for again when the connection is back.
     */
    @Test
    fun offlineTheSmallPictureDoesntStandInForTheLargeOne() = runTest {
        val servers = servers().apply { online = false; cached += url(1) }
        val images = images(servers)
        assertNull(images.picture(large(1)))
        assertEquals(1, images.failures.value)
        // The other way round it does: better the large picture than a placeholder.
        servers.cached += large(2)
        assertNotNull(images.picture(url(2)))
        assertEquals(1, images.failures.value)
    }

    /** "No picture yet" is said only when a server has answered so for both sizes, never for a failure. */
    @Test
    fun aCardHasNoPictureOnlyOnceAServerSaysSo() = runTest {
        val servers = servers().apply { absent += listOf(url(1), large(1)) }
        val images = images(servers)
        assertFalse(images.hasNone(url(1)), "nothing asked yet")
        assertNull(images.picture(url(1)))
        assertFalse(images.hasNone(url(1)), "the servers are down")
        servers.online = false
        assertNull(images.picture(url(1)))
        assertFalse(images.hasNone(url(1)), "offline")
        servers.online = true
        servers.mainUp = true
        assertNull(images.picture(url(1)))
        assertTrue(images.hasNone(url(1)))
        assertNotNull(images.picture(url(2)))
        assertFalse(images.hasNone(url(2)))
    }

    /** A French card has none only when the English one, which would stand in for it, has none either. */
    @Test
    fun aFrenchCardHasNoneOnlyWhenEnglishHasNone() = runTest {
        val servers = servers().apply { mainUp = true }
        for (number in 1..2) servers.absent += listOf(url(number), large(number)).map { it.inFrench() }
        servers.absent += listOf(url(2), large(2))
        val images = images(servers)
        assertNotNull(images.picture(url(1).inFrench()))
        assertFalse(images.hasNone(url(1).inFrench()))
        assertNull(images.picture(url(2).inFrench()))
        assertTrue(images.hasNone(url(2).inFrench()))
    }

    /** The first card's row asks for its own; only when it has no picture does the note ask for the others. */
    @Test
    fun aSetsLineAsksForTheRestOnlyWhenTheFirstCardHasNone() = runTest {
        val urls = (1..10).map(::url)
        val servers = servers().apply { mainUp = true; for (number in 1..10) absent += listOf(url(number), large(number)) }
        val images = images(servers)
        val said = mutableListOf<Boolean>()
        val watching = launch { images.noneOf(urls).collect { said += it } }
        val asking = launch { images.askForTheRest(urls) }
        runCurrent()
        images.picture(url(4))
        runCurrent()
        assertEquals(2, servers.asked.size, "the first card's row goes first")
        images.picture(url(1))
        runCurrent()
        assertTrue(asking.isCompleted)
        assertEquals(20, servers.asked.size, "each size of each card once")
        assertEquals(listOf(false, true), said, "said once, when all ten are known")
        watching.cancel()
    }

    @Test
    fun aSetsLineStopsAskingAtTheFirstPicture() = runTest {
        val urls = (1..20).map(::url)
        val servers = servers().apply { mainUp = true; for (number in 1..5) absent += listOf(url(number), large(number)) }
        val images = images(servers)
        images.picture(url(1))
        servers.asked.clear()
        images.askForTheRest(urls)
        // From the end: the last four, together, have one, so 2 to 16 aren't asked for.
        assertEquals((17..20).map(::url).toSet(), servers.asked.map { it.second }.toSet())
        assertFalse(urls.all(images::hasNone))
    }

    /** The servers go down while the rest is asked for: nothing is said, and it stops until pictures load again. */
    @Test
    fun aSetsLineStopsWhenTheServersFail() = runTest {
        val urls = (1..20).map(::url)
        val servers = servers().apply { mainUp = true; for (number in 1..20) absent += listOf(url(number), large(number)) }
        val images = images(servers)
        images.picture(url(1))
        servers.mainUp = false
        servers.asked.clear()
        images.askForTheRest(urls)
        assertEquals(4 * 3, servers.asked.size, "four cards, on the main server and both backups")
        assertFalse(urls.all(images::hasNone))

        servers.mainUp = true
        images.askForTheRest(urls)
        assertTrue(urls.all(images::hasNone))
    }

    /** A new launch, offline: nothing says yet that TCGdex has no French picture, but the English one is on the phone. */
    @Test
    fun offlineTheEnglishPictureOnThePhoneStillShows() = runTest {
        val servers = servers().apply { online = false; cached += url(2) }
        assertNotNull(images(servers).picture(url(2).replace("/en/", "/fr/")))
        assertNull(images(servers).picture(url(3).replace("/en/", "/fr/")))
    }

    /**
     * A French set seen before, whose pictures are English ones on the phone: all of them show in a new launch without
     * the servers, so nothing is said, retried or reported. On an iPhone too, where Coil always thinks it's online.
     */
    @Test
    fun englishPicturesOnThePhoneAreNoFailure() = runTest {
        for (alwaysOnline in listOf(false, true)) {
            val servers = servers().apply { online = false; for (number in 1..4) cached += url(number) }
            val analytics = RecordedAnalytics()
            val images = images(servers, analytics, isOnline = { alwaysOnline || servers.online })
            for (number in 1..4) assertNotNull(images.picture(url(number).replace("/en/", "/fr/")), "$number, always online: $alwaysOnline")
            assertNull(images.trouble.value)
            assertEquals(0, images.failures.value)
            assertEquals(emptyList(), analytics.events)
            assertTrue(servers.asked.none { "/en/" in it.second }, "English is asked of the phone, not of a server")
        }
    }

    /** With neither picture on the phone a card is one failure, not one for each language. */
    @Test
    fun aFrenchCardWithNoPictureAnywhereCountsOnce() = runTest {
        val servers = servers().apply { online = false }
        val images = images(servers)
        for (number in 1..2) assertNull(images.picture(url(number).replace("/en/", "/fr/")))
        assertNull(images.trouble.value, "the note waits for three")
        assertNull(images.picture(url(3).replace("/en/", "/fr/")))
        assertEquals(ImageTrouble.Offline, images.trouble.value)
        assertEquals(3, images.failures.value)
    }

    /** A server that fails says nothing about which pictures there are: English isn't asked for in a French set for that. */
    @Test
    fun aFailingServerIsNotAMissingPicture() = runTest {
        val servers = servers()
        assertNull(images(servers).picture(url(1).replace("/en/", "/fr/")))
        assertTrue(servers.asked.none { "/en/" in it.second })
    }
}

/** A picture nothing draws: a real bitmap needs Android itself, which the host tests don't have. */
private object NoBitmap : ImageBitmap {
    override val width = 1
    override val height = 1
    override val colorSpace = ColorSpaces.Srgb
    override val hasAlpha = false
    override val config = ImageBitmapConfig.Argb8888

    override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) =
        error("not drawn in tests")

    override fun prepareToDraw() {}
}
