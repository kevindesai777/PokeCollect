package com.pixel.pokecollect.data

import androidx.room.useReaderConnection
import com.pixel.pokecollect.analytics.RecordingAnalytics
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
 * Every step that touches challenges or ticks keeps these passing and adds to them. Room needs a platform: iOS
 * simulator and phone.
 */
abstract class ChallengeIndependenceTest {

    /** An empty pokecollect.db, in memory. */
    protected abstract fun openAppDatabase(): AppDatabase

    private val db by lazy { openAppDatabase() }
    private val analytics = RecordingAnalytics()
    private val repository by lazy { ChallengeRepository(db.challengeDao(), analytics, now = { 1_700_000_000_000 }) }
    private val collection by lazy { CollectionRepository(db.pokemonDao(), repository) }

    // HeartGold & SoulSilver Unleashed 90, "Shinji Higuchi + Sachiko Eba": in its set, and under each of the two.
    private val legend = CatalogueVersion("hgss2-90:holo", "hgss2-90", "hgss2", "holo")
    private val legendReverse = CatalogueVersion("hgss2-90:reverse", "hgss2-90", "hgss2", "reverse")
    // Another card of the set, by neither of them.
    private val other = CatalogueVersion("hgss2-1:holo", "hgss2-1", "hgss2", "holo")

    @AfterTest
    fun close() = db.close()

    private suspend fun ticks(challengeId: Long) = repository.observeTicks(challengeId).first()

    @Test
    fun aTickInAnIllustratorsChallengeIsNotATickInTheCardsSet() = runTest {
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Master)
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master)

        repository.setTicked(higuchi, legend, ticked = true)
        assertEquals(setOf(legend.id), ticks(higuchi))
        assertEquals(emptySet(), ticks(set))

        // And the other way round: the set's ticks are the set's.
        repository.setTicked(set, legendReverse, ticked = true)
        repository.setTicked(set, other, ticked = true)
        assertEquals(setOf(legendReverse.id, other.id), ticks(set))
        assertEquals(setOf(legend.id), ticks(higuchi))
    }

    @Test
    fun twoIllustratorsOfOneCardTickItSeparately() = runTest {
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master)
        val eba = repository.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Set)
        assertNotEquals(higuchi, eba)

        repository.setTicked(higuchi, legend, ticked = true)
        assertEquals(emptySet(), ticks(eba), "the same card, the other artist's challenge")

        repository.setTicked(eba, legend, ticked = true)
        repository.setTicked(higuchi, legend, ticked = false)
        assertEquals(emptySet(), ticks(higuchi))
        assertEquals(setOf(legend.id), ticks(eba), "unticking in one leaves the other's tick")
    }

    @Test
    fun theSameVersionTickedEverywhereIsOneRowPerChallenge() = runTest {
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Master)
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master)
        val eba = repository.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Master)
        for (id in listOf(set, higuchi, eba)) repository.setTicked(id, legend, ticked = true)
        // Ticking twice is still one tick.
        repository.setTicked(eba, legend, ticked = true)

        assertEquals(listOf(set to legend.id, higuchi to legend.id, eba to legend.id), storedTicks())
    }

    @Test
    fun severalTicksInOneGoStayInTheirChallenge() = runTest {
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Set)
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Set)
        repository.setTicked(set, listOf(TickChange(legend, true), TickChange(other, true)))

        // A Set-level tick in the illustrator's challenge clears the card's other versions there, and only there.
        repository.setTicked(higuchi, listOf(TickChange(legendReverse, true), TickChange(legend, false)))
        assertEquals(setOf(legendReverse.id), ticks(higuchi))
        assertEquals(setOf(legend.id, other.id), ticks(set))
    }

    @Test
    fun startFreshClearsOnlyThatChallenge() = runTest {
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Master)
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master)
        val eba = repository.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Master)
        collection.setCaught(25, caught = true)
        for (id in listOf(set, higuchi, eba)) repository.setTicked(id, legend, ticked = true)

        repository.clearTicks(higuchi)
        assertEquals(emptySet(), ticks(higuchi))
        assertEquals(setOf(legend.id), ticks(set))
        assertEquals(setOf(legend.id), ticks(eba))
        assertEquals(true, collection.anyCaught())

        repository.clearTicks(set)
        assertEquals(setOf(legend.id), ticks(eba), "a set started fresh leaves its illustrators' challenges")
        assertEquals(true, collection.anyCaught())
    }

    @Test
    fun removingOneFromHomeLeavesTheOthersAndItsOwnTicks() = runTest {
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Master)
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master, setOf("reverse"))
        val eba = repository.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Set)
        for (id in listOf(set, higuchi, eba)) repository.setTicked(id, legend, ticked = true)

        repository.removeFromHome(higuchi)
        assertEquals(listOf(eba), repository.observeIllustratorChallenges().first().map { it.id })
        assertEquals(listOf(set), repository.observeChallenges().first().map { it.id })
        assertEquals(setOf(legend.id), ticks(higuchi), "kept for when he's tracked again")

        // Tracked again: the same row and ticks, the level and switches chosen now. Nobody else's changed.
        assertEquals(higuchi, repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Set))
        val back = db.challengeDao().get(higuchi)!!
        assertEquals(ChallengeLevel.Set to emptySet<String>(), back.level to back.switchedOff)
        assertEquals(null, back.removedFromHomeAt)
        assertEquals(setOf(legend.id), ticks(higuchi))
        assertEquals(ChallengeLevel.Master, db.challengeDao().get(set)?.level)
        assertEquals(ChallengeLevel.Set, db.challengeDao().get(eba)?.level)

        // A set removed from home takes nothing from the illustrators either.
        repository.removeFromHome(set)
        assertEquals(setOf(legend.id), ticks(eba))
        assertEquals(listOf(higuchi, eba), repository.observeIllustratorChallenges().first().map { it.id })
    }

    @Test
    fun theDexChallengeAndTheOthersDontTouchEachOther() = runTest {
        val higuchi = repository.addIllustratorChallenge("shinji-higuchi", ChallengeLevel.Master)
        repository.setTicked(higuchi, legend, ticked = true)
        assertEquals(false, collection.anyCaught(), "an illustrator's tick catches no Pokémon")
        assertEquals(emptyList(), repository.observeChallenges().first(), "and starts no Dex Challenge")

        // Entei (244) is on that LEGEND card: catching it in the Dex Challenge ticks no card anywhere.
        collection.setCaught(244, caught = true)
        assertEquals(setOf(legend.id), ticks(higuchi))
        assertEquals(listOf(higuchi to legend.id), storedTicks())
        assertEquals(listOf(ChallengeKind.Dex), repository.observeChallenges().first().map { it.kind })

        // Start fresh on the Dex Challenge leaves the illustrator's ticks.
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
        assertEquals(null, db.challengeDao().get(set)?.illustratorId)
        assertEquals(null, db.challengeDao().get(id)?.setId)
    }

    @Test
    fun progressIsCountedFromAChallengesOwnTicks() = runTest {
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Master)
        val eba = repository.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Master)
        repository.setTicked(eba, legend, ticked = true)
        val versions = listOf(legend, legendReverse, other)

        assertEquals(0, setProgress(versions, ticks(set), ChallengeLevel.Master, emptySet()).ticked)
        assertEquals(1, setProgress(listOf(legend, legendReverse), ticks(eba), ChallengeLevel.Master, emptySet()).ticked)
    }

    /** Until it has a screen: home, the opening screen and the set picker never see one, and nothing is reported. */
    @Test
    fun anIllustratorChallengeIsNotOnHomeYetAndReportsNothing() = runTest {
        val dex = repository.startDexChallenge()
        val set = repository.addSetChallenge("hgss2", ChallengeLevel.Master)
        analytics.events.clear()
        val eba = repository.addIllustratorChallenge("sachiko-eba", ChallengeLevel.Master)
        repository.setTicked(eba, legend, ticked = true)
        repository.removeFromHome(eba)
        repository.putBackOnHome(eba)
        repository.clearTicks(eba)

        assertEquals(listOf(dex, set), repository.observeChallenges().first().map { it.id })
        assertEquals(listOf(eba), repository.observeIllustratorChallenges().first().map { it.id })
        assertEquals(emptyList(), analytics.events)
    }

    private suspend fun storedTicks(): List<Pair<Long, String>> = db.useReaderConnection { connection ->
        connection.usePrepared("SELECT challengeId, versionId FROM set_tick ORDER BY challengeId, versionId") { statement ->
            buildList { while (statement.step()) add(statement.getLong(0) to statement.getText(1)) }
        }
    }
}
