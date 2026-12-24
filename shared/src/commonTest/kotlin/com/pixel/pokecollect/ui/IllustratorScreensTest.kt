package com.pixel.pokecollect.ui

import androidx.compose.runtime.snapshots.Snapshot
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
import com.pixel.pokecollect.settings.MemorySettingsStore
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
        stopViewModels(viewModels)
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
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), catalogue, challenges, analytics).kept()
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

        val started = confirm(level)
        assertTrue(started.second)
        val challenge = challenges.observeChallenges().first().single { it.id == started.first }
        assertEquals(ChallengeKind.Illustrator, challenge.kind)
        assertEquals("yuka-morii", challenge.illustratorId)
        assertEquals(ChallengeLevel.Master to setOf("sets:promo"), challenge.level to challenge.switchedOff)
        assertTrue(analytics.events.any { it is AnalyticsEvent.ChallengeStarted && it.illustratorId == "yuka-morii" && it.setKindsOff == 1 })
    }

    private suspend fun confirm(level: LevelViewModel): Pair<Long, Boolean> = withContext(Dispatchers.Default) {
        withTimeout(20.seconds) {
            kotlinx.coroutines.suspendCancellableCoroutine { done -> level.confirm { id, s -> done.resumeWith(Result.success(id to s)) } }
        }
    }

    @Test
    fun aCareerAcrossErasHasEditionsAndReversesAtMaster() = runTest(timeout = 60.seconds) {
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), backgroundScope.catalogue(), challenges, analytics).kept()
        val ready = level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready
        // The screen then says "each card's Unlimited and 1st Edition prints and its reverse holo" (no set has both).
        assertEquals(com.pixel.pokecollect.data.SetReverses.BesideTheCard, ready.reverses)
        assertEquals(listOf("1st Edition"), ready.editions)
    }

    @Test
    fun nothingToCollectStartsNothing() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        // Acorviart's one card is a Black Star Promo: no "Also collect" to switch everything off with.
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("acorviart"), catalogue, challenges, analytics).kept()
        val ready = level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready
        assertEquals(emptyList(), ready.alsoCollect)
        assertEquals(1, ready.setTotal)
        // Should the switch be stored all the same, nothing would count, and Start tracking does nothing.
        level.setSwitch("sets:promo", on = false)
        level.uiState.ready { it is LevelUiState.Ready && it.setTotal == 0 }
        var called = false
        level.confirm { _, _ -> called = true }
        delay(500.milliseconds)
        assertEquals(false, called)
        assertEquals(emptyList(), challenges.observeChallenges().first())
    }

    @Test
    fun aDoubleTapStartsAndReportsOnce() = runTest(timeout = 60.seconds) {
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("sui"), backgroundScope.catalogue(), challenges, analytics).kept()
        level.uiState.ready { it is LevelUiState.Ready }
        var calls = 0
        withContext(Dispatchers.Default) {
            level.confirm { _, _ -> calls++ }
            level.confirm { _, _ -> calls++ }
            withTimeout(10.seconds) { while (calls == 0) delay(10.milliseconds) }
            delay(300.milliseconds)
        }
        assertEquals(1, calls)
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.ChallengeStarted })
        assertEquals(1, challenges.observeChallenges().first().size)
    }

    @Test
    fun savingATrackedIllustratorChangesAndReportsIt() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val id = challenges.addIllustratorChallenge("yuka-morii", ChallengeLevel.Set)
        analytics.clear()
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), catalogue, challenges, analytics).kept()
        assertTrue((level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready).tracked)
        level.setLevel(ChallengeLevel.Master)
        level.setSwitch("sets:mcdonalds", on = false)
        level.uiState.ready { it is LevelUiState.Ready && it.level == ChallengeLevel.Master && it.alsoCollect.any { o -> !o.on } }
        assertEquals(id to false, confirm(level))
        assertEquals(ChallengeLevel.Master to setOf("sets:mcdonalds"), challenges.observeChallenges().first().single().let { it.level to it.switchedOff })
        assertEquals(
            listOf<AnalyticsEvent>(
                AnalyticsEvent.ChallengeChanged(null, ChallengeLevel.Set, ChallengeLevel.Master, patternsOff = 0, subsetsOff = 1, illustratorId = "yuka-morii"),
            ),
            analytics.events,
        )
    }

    @Test
    fun anIllustratorTrackedAgainComesBackWithTheirTicks() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val id = challenges.addIllustratorChallenge("yuka-morii", ChallengeLevel.Master)
        challenges.setTicked(id, com.pixel.pokecollect.catalogue.CatalogueVersion("neo2-37:normal", "neo2-37", "neo2", "normal"), ticked = true)
        challenges.removeFromHome(id)
        analytics.clear()
        val level = LevelViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), catalogue, challenges, analytics).kept()
        assertEquals(false, (level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready).tracked, "off home: chosen again")
        assertEquals(id to true, confirm(level))
        assertEquals(setOf("neo2-37:normal"), challenges.observeTicks(id).first())
        assertTrue(analytics.events.any { it is AnalyticsEvent.ChallengeStarted && it.returning && it.illustratorId == "yuka-morii" })
    }

    /** The set's own paths through the shared ViewModels, as they were before illustrators. */
    @Test
    fun aSetsLevelStepAndScreenAreAsBefore() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val level = LevelViewModel(ChallengeSubject.OfSet("swsh9"), catalogue, challenges, analytics).kept()
        val ready = level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready
        assertEquals("Brilliant Stars" to false, ready.title to ready.ofIllustrator)
        assertEquals(listOf("swsh9tg"), ready.alsoCollect.map { it.key }, "its Trainer Gallery")
        assertEquals(216, ready.setTotal)

        val id = challenges.addSetChallenge("swsh9", ChallengeLevel.Set)
        val screen = SetViewModel(id, catalogue, challenges, analytics, SettingsRepository(MemorySettingsStore())).kept()
        val shown = screen.uiState.ready { it is SetUiState.Ready } as SetUiState.Ready
        assertEquals("swsh9" to null, shown.setId to shown.illustratorId)
        assertEquals(com.pixel.pokecollect.data.SetOrders, shown.orders)
        assertEquals(SetOrder.NumberUp, shown.view.order)
        assertEquals(listOf("Main set", "Secret rares", "Trainer Gallery"), shown.sections.map { it.title })
        assertTrue(shown.sections.all { it.subtitle == null })
    }

    /** Evolving Skies' "Set includes" as the level step gets it: the groups the catalogue lists by hand (build 30). */
    @Test
    fun aSwordAndShieldSetsSwitchesAreItsAltArtsRainbowAndGoldCards() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val level = LevelViewModel(ChallengeSubject.OfSet("swsh7"), catalogue, challenges, analytics).kept()
        val ready = level.uiState.ready { it is LevelUiState.Ready } as LevelUiState.Ready
        assertEquals(
            listOf(
                "Pokémon V, VMAX, VSTAR" to "33 cards", "Full arts" to "27 cards", "Alt arts" to "11 cards",
                "Rainbow rares" to "16 cards", "Alt art secret rares" to "6 cards", "Secret rares" to "12 cards",
            ),
            ready.rarities.map { it.label to it.count },
        )
        assertTrue(ready.rarities.all { it.on }, "every group counts until it's switched off")
    }

    /** Reported once a visit, with the level chosen by then and whether it's tracked already (Kevin, 2026-12-24). */
    @Test
    fun openingSetIncludesIsReportedOnceAVisit() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val set = LevelViewModel(ChallengeSubject.OfSet("swsh7"), catalogue, challenges, analytics).kept()
        set.uiState.ready { it is LevelUiState.Ready }
        assertEquals(emptyList(), analytics.events, "seeing the step isn't opening it")
        set.setLevel(ChallengeLevel.Master)
        set.uiState.ready { it is LevelUiState.Ready && it.level == ChallengeLevel.Master }
        set.includesOpened()
        set.includesOpened()
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.SetIncludesOpened("swsh7", ChallengeLevel.Master, tracked = false)), analytics.events)

        challenges.addIllustratorChallenge("yuka-morii", ChallengeLevel.Set)
        analytics.clear()
        val illustrator = LevelViewModel(ChallengeSubject.OfIllustrator("yuka-morii"), catalogue, challenges, analytics).kept()
        illustrator.uiState.ready { it is LevelUiState.Ready }
        illustrator.includesOpened()
        assertEquals(
            listOf<AnalyticsEvent>(AnalyticsEvent.SetIncludesOpened(null, ChallengeLevel.Set, tracked = true, illustratorId = "yuka-morii")),
            analytics.events,
        )
    }

    @Test
    fun theChallengeShowsASectionPerSetAndCountsItsOwnTicks() = runTest(timeout = 60.seconds) {
        val catalogue = backgroundScope.catalogue()
        val set = challenges.addSetChallenge("hgss2", ChallengeLevel.Set)
        val higuchi = challenges.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Set)
        val eba = challenges.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Set)
        val screen = SetViewModel(eba, catalogue, challenges, analytics, SettingsRepository(MemorySettingsStore())).kept()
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
        val screen = SetViewModel(id, catalogue, challenges, analytics, SettingsRepository(MemorySettingsStore())).kept()
        val card = (screen.uiState.ready { it is SetUiState.Ready } as SetUiState.Ready).cards.single()
        withContext(Dispatchers.Default) {
            screen.setCardTicked(card.id, ticked = true)
            withTimeout(10.seconds) {
                while (analytics.events.none { it is AnalyticsEvent.ChallengeCompleted }) delay(10.milliseconds)
            }
        }
        assertEquals(
            AnalyticsEvent.ChallengeCompleted(ChallengeKind.Illustrator, null, ChallengeLevel.Set, "acorviart", bulk = false),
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
        // Newest set first (Kevin, 2026-12-17), oldest in the menu; the challenge's screen starts the other way.
        assertEquals(listOf(SetOrder.NewestFirst, SetOrder.OldestFirst), ready.orders)
        assertEquals(SetOrder.NewestFirst, ready.order)
        assertEquals("Neo Discovery", ready.sections.last().title)
        assertEquals(ready.sections.mapNotNull { it.subtitle }.sortedDescending(), ready.sections.mapNotNull { it.subtitle })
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
