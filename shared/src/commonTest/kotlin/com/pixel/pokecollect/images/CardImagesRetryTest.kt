package com.pixel.pokecollect.images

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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
        servers.absent += url(3)
        images.failThree()
        servers.asked.clear()

        val retrying = launch { images.retryWhileFailing() }
        servers.mainUp = true
        at(30_000)
        // A 404 is an answer: the server works, so the note goes and the retries stop.
        assertEquals(listOf(30_000L to url(3)), servers.asked)
        assertNull(images.trouble.value)
        assertTrue(retrying.isCompleted)
        at(10 * 60_000)
        assertEquals(1, servers.asked.size)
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
        servers.absent += url(1)
        val images = images(servers)

        assertNull(images.picture(url(1)))
        assertNull(images.picture(url(1)))
        assertEquals(listOf(0L to url(1)), servers.asked)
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
        val absent = url(2).replace("/en/", "/fr/")
        servers.absent += absent
        assertNotNull(images.picture(absent))
        assertEquals(listOf(absent, url(2)), servers.asked.map { it.second })
        assertNotNull(images.picture(absent))
        assertEquals(2, servers.asked.size, "the second time, from the phone")
        assertNull(images.trouble.value)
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
