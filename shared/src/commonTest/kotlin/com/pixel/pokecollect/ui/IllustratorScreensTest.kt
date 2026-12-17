package com.pixel.pokecollect.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.AnalyticsEvent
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
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.data.IllustratorOrders
import com.pixel.pokecollect.data.SetOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The illustrator screens' ViewModels (Kevin, 2026-12-17) on the real catalogue and Room: the picker, the level step,
 * the challenge's screen, the preview and home. Runs in the iOS simulator and on the phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class IllustratorScreensTest {

    protected abstract fun openAppDatabase(): AppDatabase

    protected abstract fun openCatalogueDatabase(): CatalogueDatabase

    private val appDb by lazy { openAppDatabase() }
    private val catalogueDb by lazy { openCatalogueDatabase() }
    private val analytics = RecordingAnalytics()
    private val viewModels = mutableListOf<androidx.lifecycle.ViewModel>()

    @BeforeTest
    fun mainOnRealThreads() = Dispatchers.setMain(Dispatchers.Default)

    @AfterTest
    fun close() {
        viewModels.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
        appDb.close()
        catalogueDb.close()
    }

    private fun CoroutineScope.catalogue() = CatalogueRepository(
        catalogueDb.catalogueDao(),
        CatalogueLoader(catalogueDb.catalogueDao(), CatalogueSource { catalogueFileText(it) }),
        this,
    )

    private val challenges by lazy { ChallengeRepository(appDb.challengeDao(), analytics) }

    private fun <T : androidx.lifecycle.ViewModel> T.kept(): T = also { viewModels += it }

    private suspend fun <T> Flow<T>.ready(match: (T) -> Boolean): T = withContext(Dispatchers.Default) { withTimeout(20.seconds) { first(match) } }

    @Test
    fun thePickerOpensOnMostCardsAndFindsByAnyWord() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val picker = IllustratorPickerViewModel(catalogue, challenges).kept()
        val everyone = picker.uiState.ready { it is IllustratorPickUiState.Ready } as IllustratorPickUiState.Ready
        assertEquals(IllustratorPickOrder.MostCards, everyone.order)
        assertEquals("5ban-graphics", everyone.rows.first().illustrator.id)
        assertEquals(everyone.rows.map { it.cards }.sortedDescending(), everyone.rows.map { it.cards })
        val morii = everyone.rows.single { it.illustrator.id == "yuka-morii" }
        assertEquals("211 cards · 409 versions · 2001–2026", morii.counts)
        assertEquals(null, morii.challengeId)

        picker.setOrder(IllustratorPickOrder.AToZ)
        val aToZ = picker.uiState.ready { it is IllustratorPickUiState.Ready && it.order == IllustratorPickOrder.AToZ } as IllustratorPickUiState.Ready
        val ids = aToZ.rows.map { it.illustrator.id }
        // By the letters: the quote mark doesn't put "Big Mama" Tagawa first, nor the accent Mékayu after the Ms.
        assertTrue(ids.indexOf("big-mama-tagawa") in ids.indexOf("atsuko-nishida")..ids.indexOf("chibi"))
        assertTrue(ids.indexOf("mekayu") in ids.indexOf("megumi-mizutani")..ids.indexOf("midori-harada"))

        val tracked = challenges.addIllustratorChallenge("yuka-morii", ChallengeLevel.Set)
        picker.search("yu")
        // The text is Compose state, which tells snapshotFlow on a frame; a test has none, so apply it here.
        Snapshot.sendApplyNotifications()
        val found = picker.uiState.ready { it is IllustratorPickUiState.Ready && it.searching && it.rows.any { r -> r.challengeId != null } }
            as IllustratorPickUiState.Ready
        val foundIds = found.rows.map { it.illustrator.id }
        assertTrue(foundIds.containsAll(listOf("yuka-morii", "mori-yuu", "inose-yukie")), "any word of the name, from its start")
        assertTrue("sui" !in foundIds)
        assertEquals(tracked, found.rows.single { it.illustrator.id == "yuka-morii" }.challengeId, "a tracked one says so")
    }

    @Test
    fun theLevelStepCountsAnIllustratorsCardsAndStartsTheirChallenge() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), catalogue, challenges).kept()
        val ready = level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready
        assertEquals("Yuka Morii", ready.title)
        assertTrue(ready.ofIllustrator)
        assertEquals(211 to 409, ready.setTotal to ready.masterTotal)
        assertEquals(listOf("sets:promo" to "1 card", "sets:mcdonalds" to "1 card"), ready.alsoCollect.map { it.key to it.count })
        assertEquals(listOf("Holo rares", "Illustration rares"), ready.rarities.map { it.label })

        level.setLevel(ChallengeLevel.Master)
        level.setSwitch("sets:promo", on = false)
        val master = level.uiState.ready { it is LevelUiState.Ready && it.level == ChallengeLevel.Master && it.alsoCollect.any { o -> !o.on } }
            as LevelUiState.Ready
        assertEquals(210, master.setTotal, "her one promo left out")
        assertTrue(master.patterns.any { it.key == "1st-edition" }, "Master's editions")

        val started = withContext(Dispatchers.Default) {
            withTimeout(20.seconds) {
                kotlinx.coroutines.suspendCancellableCoroutine<Pair<Long, Boolean>> { done -> level.confirm { id, s -> done.resumeWith(Result.success(id to s)) } }
            }
        }
        assertTrue(started.second)
        val challenge = challenges.observeChallenges().first().single { it.id == started.first }
        assertEquals(ChallengeKind.Illustrator, challenge.kind)
        assertEquals("yuka-morii", challenge.illustratorId)
        assertEquals(ChallengeLevel.Master to setOf("sets:promo"), challenge.level to challenge.switchedOff)
        assertTrue(analytics.events.any { it is AnalyticsEvent.ChallengeStarted && it.illustratorId == "yuka-morii" && it.setKindsOff == 1 })
    }

    @Test
    fun theChallengeShowsASectionPerSetAndCountsItsOwnTicks() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val set = challenges.addSetChallenge("hgss2", ChallengeLevel.Set)
        val higuchi = challenges.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Set)
        val eba = challenges.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Set)
        val screen = SetViewModel(eba, catalogue, challenges, analytics).kept()
        val ready = screen.uiState.ready { it is SetUiState.Ready } as SetUiState.Ready
        assertEquals("Sachiko Eba", ready.title)
        assertEquals(null to "sachiko-eba", ready.setId to ready.illustratorId)
        assertEquals(IllustratorOrders, ready.orders)
        assertEquals(SetOrder.OldestFirst, ready.view.order)
        assertEquals(listOf("Unleashed", "Undaunted", "Triumphant"), ready.sections.map { it.title })
        assertEquals("2010", ready.sections.first().subtitle)
        assertEquals(10, ready.total)

        // The Set level's tick on the LEGEND half she shares: hers alone (ChallengeIndependenceTest, through the screen).
        withContext(Dispatchers.Default) {
            screen.setCardTicked("hgss2-90", ticked = true)
            challenges.observeTicks(eba).first { it == setOf("hgss2-90:holo") }
            delay(200.milliseconds)
        }
        assertEquals(emptySet(), challenges.observeTicks(set).first())
        assertEquals(emptySet(), challenges.observeTicks(higuchi).first())
        assertTrue(analytics.events.any { it == AnalyticsEvent.CardsCaught(ChallengeKind.Illustrator, com.pixel.pokecollect.analytics.CatchSource.List, 1) })

        screen.setOrder(SetOrder.NewestFirst)
        val newest = screen.uiState.ready { it is SetUiState.Ready && it.view.order == SetOrder.NewestFirst } as SetUiState.Ready
        assertEquals(listOf("Triumphant", "Undaunted", "Unleashed"), newest.sections.map { it.title })
        assertEquals(1, newest.ticked)
    }

    @Test
    fun theTickThatFillsAnIllustratorsChallengeReportsIt() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        // Acorviart: one card, one version.
        val id = challenges.addIllustratorChallenge("acorviart", ChallengeLevel.Set)
        val screen = SetViewModel(id, catalogue, challenges, analytics).kept()
        val card = (screen.uiState.ready { it is SetUiState.Ready } as SetUiState.Ready).cards.single()
        withContext(Dispatchers.Default) {
            screen.setCardTicked(card.id, ticked = true)
            withTimeout(10.seconds) {
                while (analytics.events.none { it is AnalyticsEvent.ChallengeCompleted }) delay(10.milliseconds)
            }
        }
        assertEquals(
            AnalyticsEvent.ChallengeCompleted(ChallengeKind.Illustrator, null, ChallengeLevel.Set, "acorviart"),
            analytics.events.single { it is AnalyticsEvent.ChallengeCompleted },
        )
    }

    @Test
    fun thePreviewShowsEveryCardBySet() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val preview = SetPreviewViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), catalogue, analytics).kept()
        val ready = preview.uiState.ready { it is SetPreviewUiState.Ready } as SetPreviewUiState.Ready
        assertEquals("Yuka Morii", ready.title)
        assertEquals(211, ready.cardCount)
        assertEquals(211, ready.cards.size)
        assertEquals(IllustratorOrders, ready.orders)
        assertEquals("Neo Discovery", ready.sections.first().title)
        // A subset's card is in its parent's folder unless the parent has a card of that number: Crown Zenith's
        // Galarian Gallery is in Crown Zenith's. That needs the parent's numbers, not only hers.
        val drapion = ready.cards.single { it.id == "swsh12.5gg-GG49" }
        assertTrue(drapion.lowImage.orEmpty().contains("/swsh12.5/"), drapion.lowImage)
    }

    @Test
    fun homeShowsAnIllustratorsCard() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val id = challenges.addIllustratorChallenge("yuka-morii", ChallengeLevel.Master, setOf("sets:mcdonalds"))
        val home = HomeViewModel(challenges, catalogue, CollectionRepository(appDb.pokemonDao(), challenges)).kept()
        val ready = home.uiState.ready { it is HomeUiState.Ready && it.challenges.isNotEmpty() } as HomeUiState.Ready
        val card = ready.challenges.single()
        assertEquals(id, card.challengeId)
        assertEquals("Yuka Morii" to "Master · Illustrator", card.title to card.subtitle)
        assertEquals(SetChallenge(id), card.route)
        assertTrue(card.illustrator)
        assertEquals(408, card.total, "her McDonald's card left out")
    }
}
