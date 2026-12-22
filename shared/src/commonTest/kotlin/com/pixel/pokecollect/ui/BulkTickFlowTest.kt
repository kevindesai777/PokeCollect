package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.BulkTickSource
import com.pixel.pokecollect.analytics.RecordingAnalytics
import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.catalogue.CatalogueLoader
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueSource
import com.pixel.pokecollect.catalogue.catalogueFileText
import com.pixel.pokecollect.data.AppDatabase
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.raritySwitch
import com.pixel.pokecollect.settings.BulkCard
import com.pixel.pokecollect.settings.MemorySettingsStore
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Tick in bulk through its ViewModels (Kevin, 2026-12-21): the set's card, the rows from the real catalogue, the
 * write, the completion it reports, the note after and the Undo. Room and the catalogue are real, so this runs in the
 * iOS simulator and on the phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class BulkTickFlowTest {

    protected abstract fun openAppDatabase(): AppDatabase

    protected abstract fun openCatalogueDatabase(): CatalogueDatabase

    private val appDb by lazy { openAppDatabase() }
    private val catalogueDb by lazy { openCatalogueDatabase() }
    private val analytics = RecordingAnalytics()
    private val settings = SettingsRepository(MemorySettingsStore())
    private val viewModels = mutableListOf<ViewModel>()

    // viewModelScope runs on Main; on real threads here, as Room's do.
    @BeforeTest
    fun mainOnRealThreads() = Dispatchers.setMain(Dispatchers.Default)

    @AfterTest
    fun close() {
        stopViewModels(viewModels)
        Dispatchers.resetMain()
        appDb.close()
        catalogueDb.close()
    }

    private fun TestScope.repositories(): Pair<CatalogueRepository, ChallengeRepository> {
        val loader = CatalogueLoader(catalogueDb.catalogueDao(), CatalogueSource { catalogueFileText(it) })
        return CatalogueRepository(catalogueDb.catalogueDao(), loader, backgroundScope) to ChallengeRepository(appDb.challengeDao(), analytics)
    }

    private fun <T : ViewModel> T.kept(): T = also { viewModels += it }

    private suspend fun SetViewModel.ready(check: (SetUiState.Ready) -> Boolean = { true }): SetUiState.Ready =
        withTimeout(20.seconds) { uiState.first { it is SetUiState.Ready && check(it) } as SetUiState.Ready }

    private suspend fun BulkTickViewModel.ready(check: (BulkTickUiState.Ready) -> Boolean = { true }): BulkTickUiState.Ready =
        withTimeout(20.seconds) { uiState.first { it is BulkTickUiState.Ready && check(it) } as BulkTickUiState.Ready }

    @Test
    fun aBulkTickFillsASetOnceAndItsUndoTakesItBack() = runTest(timeout = 60.seconds) {
        val (catalogue, challenges) = repositories()
        // McDonald's Collection 2024: 15 cards printed without a rarity, one version each.
        val id = challenges.addSetChallenge("2024sv", ChallengeLevel.Set)
        val screen = SetViewModel(id, catalogue, challenges, analytics, settings).kept()

        withContext(Dispatchers.Default) {
            val before = screen.ready()
            assertTrue(before.offerBulk, "nothing ticked: the card shows")
            assertTrue(before.canBulkTick)
            assertFalse(before.afterBulk)
            screen.bulkCardShown()
            waitUntil { analytics.events.any { it is AnalyticsEvent.BulkTickOffered } }
            screen.bulkCardShown()
            delay(200.milliseconds)
            assertEquals(1, analytics.events.count { it is AnalyticsEvent.BulkTickOffered }, "its first showing only")

            val bulk = BulkTickViewModel(id, BulkTickSource.Card, catalogue, challenges, settings, analytics).kept()
            val rows = bulk.ready()
            assertEquals(listOf("Cards" to "15 cards"), rows.cards.map { it.label to it.count })
            assertEquals(emptyList(), rows.versions, "the Set level has no versions")
            assertEquals("Choose what you have", rows.button, "nothing chosen to begin with")

            bulk.toggle(rows.cards.single().key)
            assertEquals("Tick 15 cards", bulk.ready { it.adding == 15 }.button)
            var result: BulkTickResult? = null
            bulk.confirm { result = it }
            bulk.confirm { result = it }
            waitUntil { result != null }
            assertEquals("Ticked 15 cards", result?.message)
            assertEquals(15, challenges.observeTicks(id).first().size)
            delay(300.milliseconds) // a second report would have landed by now
            assertEquals(
                listOf(AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "2024sv", ChallengeLevel.Set, bulk = true)),
                analytics.events.filterIsInstance<AnalyticsEvent.ChallengeCompleted>(),
            )
            assertEquals(
                listOf(
                    AnalyticsEvent.BulkTickOffered("2024sv", ChallengeLevel.Set),
                    AnalyticsEvent.BulkTickOpened(BulkTickSource.Card, "2024sv", ChallengeLevel.Set),
                    AnalyticsEvent.BulkTicked(BulkTickSource.Card, "2024sv", ChallengeLevel.Set, allChosen = true),
                ),
                analytics.events.filter { it.name.startsWith("bulk_") },
            )
            val names = analytics.events.map { it.name }
            assertTrue(names.indexOf("bulk_ticked") < names.indexOf("challenge_completed"), "what was ticked, then that it completed the set")
            assertTrue(analytics.events.none { it is AnalyticsEvent.CardsCaught }, "a bulk tick is never in cards_caught")

            val after = screen.ready { it.ticked == 15 }
            assertFalse(after.offerBulk, "used: the card goes")
            assertTrue(after.afterBulk, "the note, until the screen goes")
            assertFalse(after.canBulkTick, "everything is ticked")
            assertFalse(SetViewModel(id, catalogue, challenges, analytics, settings).kept().ready().afterBulk, "a later visit has no note")

            // The snackbar's Undo, as the app runs it: the card comes back with the set under 5% again.
            StartViewModel(challenges, settings).kept().undoBulkTick(id)
            val undone = screen.ready { it.ticked == 0 && it.offerBulk }
            assertFalse(undone.afterBulk)
            assertEquals(BulkCard.Offered, settings.bulkCard(id).first())
            assertEquals(
                AnalyticsEvent.BulkTickUndone("2024sv", ChallengeLevel.Set, undidCompletion = true),
                analytics.events.filterIsInstance<AnalyticsEvent.BulkTickUndone>().single(),
            )
        }
    }

    /** The card: closed is for good, a bulk tick from the menu and its Undo don't bring it back, Start fresh does. */
    @Test
    fun aClosedCardStaysClosedUntilStartFresh() = runTest(timeout = 60.seconds) {
        val (catalogue, challenges) = repositories()
        val id = challenges.addSetChallenge("2024sv", ChallengeLevel.Set)
        val screen = SetViewModel(id, catalogue, challenges, analytics, settings).kept()

        withContext(Dispatchers.Default) {
            assertTrue(screen.ready().offerBulk)
            screen.bulkCardShown()
            screen.closeBulkCard()
            screen.closeBulkCard()
            assertEquals(1, analytics.events.count { it is AnalyticsEvent.BulkTickClosed }, "a double tap on × is one close")
            assertFalse(screen.ready { !it.offerBulk }.offerBulk)

            val bulk = BulkTickViewModel(id, BulkTickSource.Menu, catalogue, challenges, settings, analytics).kept()
            bulk.toggle(bulk.ready().cards.single().key)
            bulk.ready { it.adding == 15 }
            var done = false
            bulk.confirm { done = true }
            waitUntil { done }
            StartViewModel(challenges, settings).kept().undoBulkTick(id)
            screen.ready { it.ticked == 0 }
            assertEquals(BulkCard.Closed, settings.bulkCard(id).first(), "closed with ×, closed for good")

            screen.startFresh()
            assertTrue(screen.ready { it.offerBulk }.offerBulk, "Start fresh brings it back")
            assertEquals(BulkCard.New, settings.bulkCard(id).first())
        }
    }

    /** Kevin, 2026-12-21: the note lasts until the person leaves the screen; the card stays put for the visit. */
    @Test
    fun theNoteGoesWithTheVisitAndTheCardStaysForIt() = runTest(timeout = 60.seconds) {
        val (catalogue, challenges) = repositories()
        val id = challenges.addSetChallenge("2024sv", ChallengeLevel.Set)
        val screen = SetViewModel(id, catalogue, challenges, analytics, settings).kept()

        withContext(Dispatchers.Default) {
            // One card by hand is 1 of 15, past 5%: the card shown this visit stays, so the rows don't jump.
            val cards = screen.ready().cards
            screen.bulkCardShown()
            screen.setCardTicked(cards[0].id, ticked = true)
            assertTrue(screen.ready { it.ticked == 1 }.offerBulk, "shown this visit, it stays")
            screen.leftScreen()
            assertFalse(screen.ready { it.ticked == 1 && !it.offerBulk }.offerBulk, "judged afresh on the next visit")

            val bulk = BulkTickViewModel(id, BulkTickSource.Menu, catalogue, challenges, settings, analytics).kept()
            bulk.toggle(bulk.ready().cards.single().key)
            bulk.ready { it.adding == 14 }
            var done = false
            bulk.confirm { done = true }
            waitUntil { done }
            assertTrue(screen.ready { it.ticked == 15 }.afterBulk)
            assertTrue(screen.ready().bulkStamp != null, "the stamp comes with the ticks")
            assertEquals(
                listOf(
                    AnalyticsEvent.BulkTickOpened(BulkTickSource.Menu, "2024sv", ChallengeLevel.Set),
                    AnalyticsEvent.BulkTicked(BulkTickSource.Menu, "2024sv", ChallengeLevel.Set, allChosen = true),
                ),
                analytics.events.filter { it is AnalyticsEvent.BulkTickOpened || it is AnalyticsEvent.BulkTicked },
                "nothing says one was ticked by hand before",
            )
            screen.leftScreen()
            assertFalse(screen.ready { !it.afterBulk }.afterBulk, "the note goes once the person has left the screen")
        }
    }

    /**
     * Kevin, 2026-12-22: nothing a bulk tick reports tells its rows apart. Team Rocket has one secret rare, so an event
     * that says "one card" or "a rarity group" says which card someone has. Nor after the set's switches change: with
     * secret rares off, "nothing ticked" would say the same.
     */
    @Test
    fun aBulkTickOfOneCardReportsWhatAnyOtherRowDoes() = runTest(timeout = 60.seconds) {
        val (catalogue, challenges) = repositories()
        val id = challenges.addSetChallenge("base5", ChallengeLevel.Set)

        withContext(Dispatchers.Default) {
            suspend fun reportsOf(row: String, adding: Int): List<AnalyticsEvent> {
                analytics.clear()
                val bulk = BulkTickViewModel(id, BulkTickSource.Card, catalogue, challenges, settings, analytics).kept()
                bulk.toggle(bulk.ready().cards.single { it.label == row }.key)
                bulk.ready { it.adding == adding }
                var done = false
                bulk.confirm { done = true }
                waitUntil { done }
                challenges.changeLevel(id, ChallengeLevel.Set, setOf(raritySwitch("secret")))
                BulkTickViewModel(id, BulkTickSource.Menu, catalogue, challenges, settings, analytics).kept().ready()
                challenges.changeLevel(id, ChallengeLevel.Set, emptySet())
                assertEquals(adding, challenges.undoBulkTick(id))
                // Opened again on a set that's empty once more, as after any other row.
                BulkTickViewModel(id, BulkTickSource.Card, catalogue, challenges, settings, analytics).kept().ready()
                return analytics.events.toList()
            }

            val darkRaichu = reportsOf("Secret rares", adding = 1)
            assertEquals(
                listOf(
                    AnalyticsEvent.BulkTickOpened(BulkTickSource.Card, "base5", ChallengeLevel.Set),
                    AnalyticsEvent.BulkTicked(BulkTickSource.Card, "base5", ChallengeLevel.Set, allChosen = false),
                    AnalyticsEvent.BulkTickOpened(BulkTickSource.Menu, "base5", ChallengeLevel.Set),
                    AnalyticsEvent.BulkTickUndone("base5", ChallengeLevel.Set),
                    AnalyticsEvent.BulkTickOpened(BulkTickSource.Card, "base5", ChallengeLevel.Set),
                ),
                darkRaichu.filter { it.name.startsWith("bulk_") },
            )
            assertEquals(2, darkRaichu.count { it is AnalyticsEvent.ChallengeChanged }, "secret rares off, then on")
            assertEquals(darkRaichu, reportsOf("Holo rares", adding = 17))
            assertEquals(darkRaichu, reportsOf("Commons", adding = 24))
        }
    }

    /** Every write shares the repository's lock: a hand tick racing a bulk tick for the last cards reports one fill. */
    @Test
    fun aHandTickRacingABulkTickCompletesOnce() = runTest(timeout = 60.seconds) {
        val (catalogue, challenges) = repositories()
        val id = challenges.addSetChallenge("2024sv", ChallengeLevel.Set)
        val screen = SetViewModel(id, catalogue, challenges, analytics, settings).kept()

        withContext(Dispatchers.Default) {
            val cards = screen.ready().cards
            repeat(5) { round ->
                val bulk = BulkTickViewModel(id, BulkTickSource.Menu, catalogue, challenges, settings, analytics).kept()
                bulk.toggle(bulk.ready().cards.single().key)
                bulk.ready { it.adding > 0 }
                var done = false
                bulk.confirm { done = true }
                screen.setCardTicked(cards.last().id, ticked = true)
                waitUntil { done }
                challenges.observeTicks(id).first { it.size == 15 }
                delay(200.milliseconds)
                assertEquals(round + 1, analytics.events.count { it is AnalyticsEvent.ChallengeCompleted }, "round $round")
                challenges.undoBulkTick(id)
                cards.forEach { screen.setCardTicked(it.id, ticked = false) }
                challenges.observeTicks(id).first { it.isEmpty() }
            }
        }
    }

    /** The numbers in the plan (docs/research/bulk-tick/notes.md): 558 of Ascended Heroes' 613 versions. */
    @Test
    fun ascendedHeroesAtMasterIsTwelveRowsForMostOfIt() = runTest(timeout = 60.seconds) {
        val (catalogue, challenges) = repositories()
        val id = challenges.addSetChallenge("me02.5", ChallengeLevel.Master)

        withContext(Dispatchers.Default) {
            val bulk = BulkTickViewModel(id, BulkTickSource.Menu, catalogue, challenges, settings, analytics).kept()
            val rows = bulk.ready()
            assertEquals(
                listOf(
                    "Commons" to "84 cards", "Uncommons" to "69 cards", "Rares" to "25 cards", "Double rares" to "39 cards",
                    "Illustration rares" to "33 cards", "Full arts" to "14 cards", "Mega Attack rares" to "7 cards",
                    "Special illustration rares" to "22 cards", "Secret rares" to "2 cards",
                ),
                rows.cards.map { it.label to it.count },
            )
            assertEquals("Each card's own print.", rows.cardsNote)
            assertEquals(
                listOf(
                    "Reverse holos" to "38 cards", "Poké Ball reverses" to "34 cards", "Energy reverses" to "140 cards",
                    "Dusk Ball reverses" to "26 cards", "Friend Ball reverses" to "23 cards", "Love Ball reverses" to "25 cards",
                    "Quick Ball reverses" to "22 cards", "Team Rocket reverses" to "10 cards",
                ),
                rows.versions.map { it.label to it.count },
            )
            val leftOut = setOf("Special illustration rares", "Full arts", "Mega Attack rares", "Secret rares", "Team Rocket reverses")
            (rows.cards + rows.versions).filter { it.label !in leftOut }.forEach { bulk.toggle(it.key) }
            assertEquals("Tick 558 versions", bulk.ready { it.adding == 558 }.button)
        }
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(10.seconds) {
        while (!condition()) delay(10.milliseconds)
    }
}
