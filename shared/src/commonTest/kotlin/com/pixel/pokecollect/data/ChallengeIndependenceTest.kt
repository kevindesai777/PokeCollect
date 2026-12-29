package com.pixel.pokecollect.data

import androidx.room.useReaderConnection
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.analytics.RecordingAnalytics
import com.pixel.pokecollect.catalogue.CardCategory
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueVersion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * Challenges are independent (Kevin, 2026-12-16: "that is the only way we can allow multiple different things to
 * be tracked"). A tick belongs to one challenge, whatever cards two challenges share: a set and an illustrator
 * of its cards, two illustrators credited on one card, the Dex Challenge beside them all.
 *
 * Every step that touches challenges or ticks keeps these passing and adds to them. Room needs a platform: they
 * run in the iOS simulator (the release lane's tests) and on the phone, not on the JVM.
 */
abstract class ChallengeIndependenceTest {

    /** An empty pokecollect.db, in memory. */
    protected abstract fun openAppDatabase(): AppDatabase

    private val db by lazy { openAppDatabase() }
    private val dao by lazy { db.challengeDao() }
    private val analytics = RecordingAnalytics()
    private val repository by lazy { ChallengeRepository(dao, analytics, now = { 1_700_000_000_000 }) }
    private val collection by lazy { CollectionRepository(db.pokemonDao(), repository) }

    // Cosmic Eclipse 189, Cynthia & Caitlin, "Ken Sugimori/Yusuke Ohmura": in its set, and under each of the two.
    private val duo = CatalogueVersion("sm12-189:normal", "sm12-189", "sm12", "normal")
    private val duoReverse = CatalogueVersion("sm12-189:reverse", "sm12-189", "sm12", "reverse")
    private val duoCard = CatalogueCard(
        id = "sm12-189", setId = "sm12", fromSetId = null, number = "189", sortKey = 189, printedNumber = "189/236",
        name = "Cynthia & Caitlin", suffix = null, rarity = "Uncommon", category = CardCategory.Trainer, types = emptyList(),
        subtype = "supporter", dexIds = emptyList(), illustrator = "Ken Sugimori/Yusuke Ohmura",
        illustratorIds = listOf("ken-sugimori", "yusuke-ohmura"), versions = listOf(duo, duoReverse),
    )
    // Another card of the set, by neither of them.
    private val other = CatalogueVersion("sm12-1:holo", "sm12-1", "sm12", "holo")
    // HeartGold & SoulSilver Unleashed 90, Entei & Raikou LEGEND, "Shinji Higuchi + Sachiko Eba".
    private val legend = CatalogueVersion("hgss2-90:holo", "hgss2-90", "hgss2", "holo")

    @AfterTest
    fun close() = db.close()

    private suspend fun ticks(challengeId: Long) = repository.observeTicks(challengeId).first()

    @Test
    fun aTickInAnIllustratorsChallengeIsNotATickInTheCardsSet() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)

        repository.setTicked(sugimori, duo, ticked = true)
        assertEquals(setOf(duo.id), ticks(sugimori))
        assertEquals(emptySet(), ticks(set))

        // And the other way round: the set's ticks are the set's.
        repository.setTicked(set, duoReverse, ticked = true)
        repository.setTicked(set, other, ticked = true)
        assertEquals(setOf(duoReverse.id, other.id), ticks(set))
        assertEquals(setOf(duo.id), ticks(sugimori))
    }

    @Test
    fun twoIllustratorsOfOneCardTickItSeparately() = runTest {
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Set)
        assertNotEquals(sugimori, ohmura)

        repository.setTicked(sugimori, duo, ticked = true)
        assertEquals(emptySet(), ticks(ohmura), "the same card, the other artist's challenge")

        repository.setTicked(ohmura, duo, ticked = true)
        repository.setTicked(sugimori, duo, ticked = false)
        assertEquals(emptySet(), ticks(sugimori))
        assertEquals(setOf(duo.id), ticks(ohmura), "unticking in one leaves the other's tick")
    }

    @Test
    fun theSameVersionTickedEverywhereIsOneRowPerChallenge() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Master)
        for (id in listOf(set, sugimori, ohmura)) repository.setTicked(id, duo, ticked = true)
        // Ticking twice is still one tick.
        repository.setTicked(ohmura, duo, ticked = true)

        assertEquals(listOf(set to duo.id, sugimori to duo.id, ohmura to duo.id), storedTicks())
    }

    /** The Set level's one tick box ([setLevelTick]): what it records and clears is in its own challenge. */
    @Test
    fun theSetLevelsTickChangesOnlyItsOwnChallenge() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Set)
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Set)
        repository.setTicked(set, listOf(TickChange(duo, true), TickChange(duoReverse, true), TickChange(other, true)))
        repository.setTicked(ohmura, duoReverse, ticked = true)
        // In Sugimori's, the card's reverse was ticked on its page.
        repository.setTicked(sugimori, duoReverse, ticked = true)

        // Ticking the card records its own print there.
        val tick = duoCard.setLevelTick(ticks(sugimori), emptySet(), ticked = true)
        assertEquals(listOf(TickChange(duo, true)), tick)
        repository.setTicked(sugimori, tick)
        assertEquals(setOf(duo.id, duoReverse.id), ticks(sugimori))
        assertEquals(setOf(duoReverse.id), ticks(ohmura))

        // Unticking it takes every version of the card off, there and nowhere else.
        val untick = duoCard.setLevelTick(ticks(sugimori), emptySet(), ticked = false)
        assertEquals(setOf(TickChange(duo, false), TickChange(duoReverse, false)), untick.toSet())
        repository.setTicked(sugimori, untick)
        assertEquals(emptySet(), ticks(sugimori))
        assertEquals(setOf(duo.id, duoReverse.id, other.id), ticks(set))
        assertEquals(setOf(duoReverse.id), ticks(ohmura))
    }

    @Test
    fun startFreshClearsOnlyThatChallenge() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Master)
        collection.setCaught(25, caught = true)
        for (id in listOf(set, sugimori, ohmura)) repository.setTicked(id, duo, ticked = true)

        repository.clearTicks(sugimori)
        assertEquals(emptySet(), ticks(sugimori))
        assertEquals(setOf(duo.id), ticks(set))
        assertEquals(setOf(duo.id), ticks(ohmura))
        assertEquals(true, collection.anyCaught())

        repository.clearTicks(set)
        assertEquals(setOf(duo.id), ticks(ohmura), "a set started fresh leaves its illustrators' challenges")
        assertEquals(true, collection.anyCaught())
    }

    @Test
    fun removingOneFromHomeLeavesTheOthersAndItsOwnTicks() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master, setOf("rarity:secret"))
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Set)
        for (id in listOf(set, sugimori, ohmura)) repository.setTicked(id, duo, ticked = true)

        repository.removeFromHome(sugimori)
        assertEquals(listOf(ohmura), repository.observeIllustratorChallenges().first().map { it.id })
        assertEquals(null, dao.get(set)?.removedFromHomeAt)
        assertEquals(setOf(duo.id), ticks(sugimori), "kept for when he's tracked again")

        // Tracked again: the same row and ticks, the level and switches chosen now. Nobody else's changed.
        assertEquals(sugimori, repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Set))
        val back = dao.get(sugimori)!!
        assertEquals(ChallengeLevel.Set to emptySet<String>(), back.level to back.switchedOff)
        assertEquals(null, back.removedFromHomeAt)
        assertEquals(setOf(duo.id), ticks(sugimori))
        assertEquals(ChallengeLevel.Master, dao.get(set)?.level)
        assertEquals(ChallengeLevel.Set, dao.get(ohmura)?.level)

        // A set removed from home takes nothing from the illustrators, and Undo for one brings only that one back.
        repository.removeFromHome(set)
        repository.removeFromHome(ohmura)
        repository.putBackOnHome(ohmura)
        assertEquals(setOf(duo.id), ticks(ohmura))
        assertEquals(listOf(sugimori, ohmura), repository.observeIllustratorChallenges().first().map { it.id })
        assertEquals(1_700_000_000_000, dao.get(set)?.removedFromHomeAt, "the set stays off home")
    }

    @Test
    fun aSetsLevelAndSwitchesAreItsOwn() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Set)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Set, setOf("rarity:secret"))
        repository.setTicked(sugimori, duo, ticked = true)

        repository.changeLevel(set, ChallengeLevel.Master, setOf("rarity:full-art"))

        val illustrator = dao.get(sugimori)!!
        assertEquals(ChallengeLevel.Set to setOf("rarity:secret"), illustrator.level to illustrator.switchedOff)
        assertEquals(setOf(duo.id), ticks(sugimori))
        assertEquals(emptySet(), ticks(set))
    }

    @Test
    fun theDexChallengeAndTheOthersDontTouchEachOther() = runTest {
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master)
        repository.setTicked(higuchi, legend, ticked = true)
        assertEquals(false, collection.anyCaught(), "an illustrator's tick catches no Pokémon")
        assertEquals(null, dao.dex(), "and starts no Dex Challenge")

        // Entei (244) is on that LEGEND card: catching it in the Dex Challenge ticks no card anywhere.
        collection.setCaught(244, caught = true)
        assertEquals(setOf(legend.id), ticks(higuchi))
        assertEquals(listOf(higuchi to legend.id), storedTicks())
        assertEquals(null, dao.dex()?.removedFromHomeAt)
        assertEquals(null, dao.get(higuchi)?.removedFromHomeAt)

        // The Dex Challenge leaving home and coming back moves no one else, and Start fresh on it leaves their ticks.
        val dex = dao.dex()!!.id
        repository.removeFromHome(higuchi)
        repository.removeFromHome(dex)
        collection.setCaught(243, caught = true)
        assertEquals(null, dao.get(dex)?.removedFromHomeAt, "the next catch puts the Dex Challenge back")
        assertEquals(1_700_000_000_000, dao.get(higuchi)?.removedFromHomeAt, "and nobody else")
        collection.clearCaught()
        assertEquals(false, collection.anyCaught())
        assertEquals(setOf(legend.id), ticks(higuchi))
    }

    @Test
    fun anIllustratorIsTrackedOnceAsTheyWereSetUp() = runTest {
        val id = repository.addIllustratorChallenge("yuka-morii", ChallengeLevel.Master, setOf("rarity:secret"))
        assertEquals(id, repository.addIllustratorChallenge("yuka-morii", ChallengeLevel.Set))
        assertEquals(
            ChallengeEntity(id, ChallengeKind.Illustrator, null, ChallengeLevel.Master, setOf("rarity:secret"), 1_700_000_000_000, illustratorId = "yuka-morii"),
            repository.observeIllustratorChallenges().first().single(),
        )
        // A set whose ID is an illustrator's is still a set: the two never meet.
        val set = repository.addSetChallenge("yuka-morii", ChallengeLevel.Set)
        assertNotEquals(id, set)
        assertEquals(null, dao.get(set)?.illustratorId)
        assertEquals(null, dao.get(id)?.setId)
    }

    @Test
    fun progressIsCountedFromAChallengesOwnTicks() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Master)
        repository.setTicked(ohmura, duo, ticked = true)

        assertEquals(0, setProgress(listOf(duo, duoReverse, other), ticks(set), ChallengeLevel.Master, emptySet()).ticked)
        assertEquals(1, setProgress(listOf(duo, duoReverse), ticks(ohmura), ChallengeLevel.Master, emptySet()).ticked)
    }

    /** An illustrator's challenge is on home like any other, and its events say which illustrator (Kevin, 2026-12-17). */
    @Test
    fun anIllustratorsChallengeIsOnHomeAndReportsWhichIllustrator() = runTest {
        val dex = repository.startDexChallenge()
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        analytics.clear()
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Master, setOf("sets:promo"))
        repository.setTicked(ohmura, duo, ticked = true)
        repository.removeFromHome(ohmura)
        repository.putBackOnHome(ohmura)
        repository.clearTicks(ohmura)

        assertEquals(listOf(dex, set, ohmura), repository.observeChallenges().first().map { it.id })
        assertEquals(listOf(ohmura), repository.observeIllustratorChallenges().first().map { it.id })
        assertEquals(
            listOf(
                AnalyticsEvent.ChallengeStarted(
                    ChallengeKind.Illustrator, null, ChallengeLevel.Master, returning = false, editionsOff = 0, raritiesOff = emptyList(),
                    illustratorId = "yusuke-ohmura", setKindsOff = 1,
                ),
                AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Illustrator, null, ChallengeLevel.Master, "yusuke-ohmura"),
                AnalyticsEvent.ChallengeMenu(MenuChoice.Undo, ChallengeKind.Illustrator, null, ChallengeLevel.Master, "yusuke-ohmura"),
                AnalyticsEvent.ChallengeMenu(MenuChoice.StartFresh, ChallengeKind.Illustrator, null, ChallengeLevel.Master, "yusuke-ohmura"),
            ),
            analytics.events,
        )
    }

    @Test
    fun anIllustratorsLevelAndSwitchesAreTheirOwn() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master, setOf("rarity:secret"))
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Set)
        val ohmura = repository.addIllustratorChallenge("yusuke-ohmura", ChallengeLevel.Set)
        repository.setTicked(set, duo, ticked = true)
        analytics.clear()

        repository.changeLevel(sugimori, ChallengeLevel.Master, setOf("sets:promo", "reverse-pokeball"))

        val illustrator = dao.get(sugimori)!!
        assertEquals(ChallengeLevel.Master to setOf("sets:promo", "reverse-pokeball"), illustrator.level to illustrator.switchedOff)
        assertEquals(ChallengeLevel.Master to setOf("rarity:secret"), dao.get(set)!!.let { it.level to it.switchedOff })
        assertEquals(ChallengeLevel.Set to emptySet<String>(), dao.get(ohmura)!!.let { it.level to it.switchedOff })
        assertEquals(setOf(duo.id), ticks(set))
        assertEquals(
            listOf<AnalyticsEvent>(
                AnalyticsEvent.ChallengeChanged(
                    null, ChallengeLevel.Set, ChallengeLevel.Master, patternsOff = 1, subsetsOff = 1, illustratorId = "ken-sugimori",
                ),
            ),
            analytics.events,
        )
    }

    /** Tick in bulk (Kevin, 2026-12-21): a set's bulk tick and its Undo touch that set's challenge alone. */
    @Test
    fun aBulkTickAndItsUndoAreOneChallengesAlone() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        repository.setTicked(sugimori, duo, ticked = true)
        repository.setTicked(set, other, ticked = true)

        assertEquals(2, repository.bulkTick(set, listOf(duo, duoReverse, other), complete = { _, _ -> false }), "what was ticked already isn't added")
        assertEquals(setOf(duo.id, duoReverse.id, other.id), ticks(set))
        assertEquals(setOf(duo.id), ticks(sugimori), "the same card in an illustrator's challenge")

        // The same version in another challenge is no touch of the set's bulk tick; in the set, by hand, it is.
        repository.setTicked(sugimori, duoReverse, ticked = true)
        repository.setTicked(set, duo, ticked = false)
        repository.setTicked(set, duo, ticked = true)

        assertEquals(0, repository.undoBulkTick(sugimori), "the illustrator had no bulk tick")
        assertEquals(1, repository.undoBulkTick(set))
        assertEquals(setOf(duo.id, other.id), ticks(set), "the tick by hand since, and the one from before, stay")
        assertEquals(setOf(duo.id, duoReverse.id), ticks(sugimori))
        assertEquals(0, repository.undoBulkTick(set), "an Undo undoes once")
        assertEquals(
            listOf(AnalyticsEvent.BulkTickUndone("sm12", ChallengeLevel.Master)),
            analytics.events.filterIsInstance<AnalyticsEvent.BulkTickUndone>(),
        )
    }

    @Test
    fun startFreshForgetsTheBulkTick() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        repository.bulkTick(set, listOf(duo, other), complete = { _, _ -> false })
        assertNotEquals(null, repository.bulkTickNow(set))
        assertEquals(null, repository.bulkTickNow(sugimori))

        repository.clearTicks(sugimori)
        assertNotEquals(null, repository.bulkTickNow(set), "another challenge's Start fresh")
        repository.clearTicks(set)
        assertEquals(null, repository.bulkTickNow(set))
        assertEquals(0, repository.undoBulkTick(set))
        assertEquals(emptySet(), ticks(set))
    }

    /** Kevin, 2026-12-18: a bulk tick that fills a set completes it, and says so (`bulk`). */
    @Test
    fun aBulkTickThatFillsTheSetCompletesIt() = runTest {
        val set = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        val everything = listOf(duo, duoReverse, other)
        val complete = { _: ChallengeEntity, ticks: Set<String> -> everything.all { it.id in ticks } }
        repository.writeTicks(set, adds = true, complete = complete) { repository.setTicked(set, other, ticked = true) }
        repository.bulkTick(sugimori, everything, complete)
        analytics.clear()

        repository.bulkTick(set, listOf(duo, duoReverse), complete)
        assertEquals(
            listOf(AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "sm12", ChallengeLevel.Master, bulk = true)),
            analytics.events.filterIsInstance<AnalyticsEvent.ChallengeCompleted>(),
        )

        // Undone, then filled by hand: a completion, not a bulk one.
        repository.undoBulkTick(set)
        assertEquals(
            listOf(AnalyticsEvent.BulkTickUndone("sm12", ChallengeLevel.Master, undidCompletion = true)),
            analytics.events.filterIsInstance<AnalyticsEvent.BulkTickUndone>(),
        )
        analytics.clear()
        repository.writeTicks(set, adds = true, complete = complete) {
            repository.setTicked(set, listOf(TickChange(duo, ticked = true), TickChange(duoReverse, ticked = true)))
        }
        assertEquals(
            listOf(AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "sm12", ChallengeLevel.Master, bulk = false)),
            analytics.events.filterIsInstance<AnalyticsEvent.ChallengeCompleted>(),
        )
        assertEquals(setOf(duo.id, duoReverse.id, other.id), ticks(sugimori), "the illustrator's bulk tick wasn't undone")
    }

    /** One set in two languages (2026-12-29), beside an illustrator of its cards: the same version IDs, three challenges. */
    @Test
    fun aSetInEnglishAndInFrenchAreTwoChallenges() = runTest {
        val english = repository.addSetChallenge("sm12", ChallengeLevel.Master)
        val french = repository.addSetChallenge("sm12", ChallengeLevel.Set, setOf("rarity:secret"), CardLanguage.French)
        val sugimori = repository.addIllustratorChallenge("ken-sugimori", ChallengeLevel.Master)
        assertNotEquals(english, french)

        repository.setTicked(french, duo, ticked = true)
        assertEquals(emptySet(), ticks(english))
        assertEquals(emptySet(), ticks(sugimori))
        for (id in listOf(english, sugimori)) repository.setTicked(id, duo, ticked = true)
        assertEquals(listOf(english to duo.id, french to duo.id, sugimori to duo.id), storedTicks())

        // Level and switches.
        repository.changeLevel(english, ChallengeLevel.Set, setOf("rarity:full-art"))
        val untouched = dao.get(french)!!
        assertEquals(Triple(ChallengeLevel.Set, setOf("rarity:secret"), CardLanguage.French), Triple(untouched.level, untouched.switchedOff, untouched.language))
        repository.changeLevel(french, ChallengeLevel.Master, emptySet())
        assertEquals(CardLanguage.French, dao.get(french)?.language, "a new level keeps the language")
        assertEquals(ChallengeLevel.Set to setOf("rarity:full-art"), dao.get(english)!!.let { it.level to it.switchedOff })

        // A bulk tick and its Undo.
        repository.bulkTick(french, listOf(duo, duoReverse, other), complete = { _, _ -> false })
        assertEquals(setOf(duo.id), ticks(english))
        assertEquals(0, repository.undoBulkTick(english), "the English set had no bulk tick")
        assertEquals(2, repository.undoBulkTick(french))
        assertEquals(setOf(duo.id), ticks(french))

        // Off home and back.
        repository.removeFromHome(french)
        assertEquals(null, dao.get(english)?.removedFromHomeAt)
        assertEquals(english, repository.addSetChallenge("sm12", ChallengeLevel.Set), "English again is the English one")
        assertEquals(1_700_000_000_000, dao.get(french)?.removedFromHomeAt, "and the French one stays off home")
        assertEquals(french, repository.addSetChallenge("sm12", ChallengeLevel.Set, language = CardLanguage.French))
        assertEquals(setOf(duo.id), ticks(french))

        // Start fresh.
        repository.clearTicks(french)
        assertEquals(emptySet(), ticks(french))
        assertEquals(setOf(duo.id), ticks(english))
        assertEquals(setOf(duo.id), ticks(sugimori))
    }

    private suspend fun storedTicks(): List<Pair<Long, String>> = db.useReaderConnection { connection ->
        connection.usePrepared("SELECT challengeId, versionId FROM set_tick ORDER BY challengeId, versionId") { statement ->
            buildList { while (statement.step()) add(statement.getLong(0) to statement.getText(1)) }
        }
    }
}
