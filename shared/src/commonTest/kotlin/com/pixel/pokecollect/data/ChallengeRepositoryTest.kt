package com.pixel.pokecollect.data

import androidx.room.useReaderConnection
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.analytics.RecordingAnalytics
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CatalogueVersion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Challenges and set ticks in pokecollect.db. Room needs a platform: iOS simulator and phone. */
abstract class ChallengeRepositoryTest {

    /** An empty pokecollect.db, in memory. */
    protected abstract fun openAppDatabase(): AppDatabase

    private val db by lazy { openAppDatabase() }
    private val analytics = RecordingAnalytics()
    private val repository by lazy { ChallengeRepository(db.challengeDao(), analytics, now = { 1_700_000_000_000 }) }

    private val exeggcuteReverse = CatalogueVersion("sv08.5-001:reverse", "sv08.5-001", "sv08.5", "reverse")
    private val exeggcutePokeBall = CatalogueVersion("sv08.5-001:reverse-pokeball", "sv08.5-001", "sv08.5", "reverse-pokeball")

    @AfterTest
    fun close() = db.close()

    @Test
    fun thereIsOnlyEverOneDexChallenge() = runTest {
        val id = repository.startDexChallenge()
        assertEquals(id, repository.startDexChallenge())
        val challenges = repository.observeChallenges().first()
        assertEquals(1, challenges.size)
        assertEquals(ChallengeEntity(id, ChallengeKind.Dex, null, null, emptySet(), 1_700_000_000_000), challenges.single())
    }

    @Test
    fun aSetIsTrackedOnceAsItWasSetUp() = runTest {
        val id = repository.addSetChallenge("me03", ChallengeLevel.Master)
        assertEquals(id, repository.addSetChallenge("me03", ChallengeLevel.Set, setOf("reverse")))
        val challenge = repository.observeChallenges().first().single()
        assertEquals(ChallengeLevel.Master, challenge.level)
        assertEquals(emptySet(), challenge.switchedOff)
    }

    @Test
    fun aSetInTwoLanguagesIsTwoChallengesWithTheirOwnTicks() = runTest {
        val english = repository.addSetChallenge("sv08.5", ChallengeLevel.Master)
        val french = repository.addSetChallenge("sv08.5", ChallengeLevel.Set, language = CardLanguage.French)
        assertEquals(french, repository.addSetChallenge("sv08.5", ChallengeLevel.Master, language = CardLanguage.French), "one per language")
        assertEquals(
            listOf(CardLanguage.English to ChallengeLevel.Master, CardLanguage.French to ChallengeLevel.Set),
            repository.observeChallenges().first().map { it.language to it.level },
        )
        repository.setTicked(french, exeggcuteReverse, ticked = true)
        assertEquals(emptySet(), repository.observeTicks(english).first())
        repository.removeFromHome(french)
        assertEquals(french, repository.addSetChallenge("sv08.5", ChallengeLevel.Set, language = CardLanguage.French))
        assertEquals(setOf(exeggcuteReverse.id), repository.observeTicks(french).first(), "removed and tracked again, it keeps its ticks")
    }

    @Test
    fun challengesComeInTheOrderAdded() = runTest {
        repository.addSetChallenge("me03", ChallengeLevel.Master)
        repository.startDexChallenge()
        repository.addSetChallenge("sv08.5", ChallengeLevel.Set)
        assertEquals(listOf("me03", null, "sv08.5"), repository.observeChallenges().first().map { it.setId })
    }

    @Test
    fun levelAndSwitchesChangeWithoutTouchingTicks() = runTest {
        val id = repository.addSetChallenge("sv08.5", ChallengeLevel.Set)
        repository.setTicked(id, exeggcutePokeBall, ticked = true)

        repository.changeLevel(id, ChallengeLevel.Master, setOf("reverse-masterball", "reverse-pokeball"))

        val challenge = repository.observeChallenges().first().single()
        assertEquals(ChallengeLevel.Master, challenge.level)
        assertEquals(setOf("reverse-pokeball", "reverse-masterball"), challenge.switchedOff)
        assertEquals(setOf(exeggcutePokeBall.id), repository.observeTicks(id).first())
    }

    @Test
    fun severalTicksChangeInOneGo() = runTest {
        val id = repository.addSetChallenge("sv08.5", ChallengeLevel.Set)
        val exeggcuteNormal = CatalogueVersion("sv08.5-001:normal", "sv08.5-001", "sv08.5", "normal")
        repository.setTicked(id, listOf(TickChange(exeggcuteReverse, true), TickChange(exeggcutePokeBall, true)))
        assertEquals(setOf(exeggcuteReverse.id, exeggcutePokeBall.id), repository.observeTicks(id).first())

        repository.setTicked(id, listOf(TickChange(exeggcuteReverse, false), TickChange(exeggcutePokeBall, false), TickChange(exeggcuteNormal, true)))
        assertEquals(setOf(exeggcuteNormal.id), repository.observeTicks(id).first())
    }

    @Test
    fun aTickFromBeforeItsKindWasCorrectedIsStillTheSameTick() = runTest {
        // Ticked while the catalogue called it a non-holo; it's a holo now, under the same ID.
        val id = repository.addSetChallenge("30th", ChallengeLevel.Master)
        db.challengeDao().insertTick(SetTickEntity(id, "30th-001:normal", "normal"))
        val exeggcute = CatalogueVersion("30th-001:normal", "30th-001", "30th", "holo")
        val ticks = repository.observeTicks(id).first()
        assertEquals(1, setProgress(listOf(exeggcute), ticks, ChallengeLevel.Master, emptySet()).ticked)

        repository.setTicked(id, exeggcute, ticked = true)
        assertEquals(setOf(exeggcute.id), repository.observeTicks(id).first())
        repository.setTicked(id, exeggcute, ticked = false)
        assertEquals(emptySet(), repository.observeTicks(id).first(), "unticked: no old row stays behind")
    }

    @Test
    fun aFinishedSetThatGainsAVersionIsOneShortUntilItIsTicked() = runTest {
        // Sword & Shield's Evolution Incense got its reverse holo in December 2026.
        val incense = CatalogueVersion("swsh1-163:normal", "swsh1-163", "swsh1", "normal")
        val reverse = CatalogueVersion("swsh1-163:reverse", "swsh1-163", "swsh1", "reverse")
        val id = repository.addSetChallenge("swsh1", ChallengeLevel.Master)
        fun progress(versions: List<CatalogueVersion>, ticks: Set<String>, level: ChallengeLevel = ChallengeLevel.Master) =
            setProgress(versions, ticks, level, emptySet()).let { it.ticked to it.total }
        repository.setTicked(id, incense, ticked = true)
        val ticks = repository.observeTicks(id).first()
        assertEquals(1 to 1, progress(listOf(incense), ticks), "finished before the update")

        val now = listOf(incense, reverse)
        assertEquals(1 to 2, progress(now, ticks), "Master wants the new one")
        assertEquals(1 to 1, progress(now, ticks, ChallengeLevel.Set), "Set still has the card")
        repository.writeTicks(id, adds = true, complete = { _, all -> progress(now, all).let { it.first == it.second } }) {
            repository.setTicked(id, reverse, ticked = true)
        }
        assertEquals(1, analytics.events.count { it is AnalyticsEvent.ChallengeCompleted }, "finished again, once")
    }

    @Test
    fun theDexChallengeHasNoLevel() = runTest {
        val id = repository.startDexChallenge()
        assertFailsWith<IllegalArgumentException> { repository.changeLevel(id, ChallengeLevel.Master, emptySet()) }
        assertEquals(null, repository.observeChallenges().first().single().level)
    }

    @Test
    fun tickingAndUnticking() = runTest {
        val id = repository.addSetChallenge("sv08.5", ChallengeLevel.Master)
        repository.setTicked(id, exeggcuteReverse, ticked = true)
        repository.setTicked(id, exeggcuteReverse, ticked = true) // twice is still one tick
        repository.setTicked(id, exeggcutePokeBall, ticked = true)
        assertEquals(setOf(exeggcuteReverse.id, exeggcutePokeBall.id), repository.observeTicks(id).first())
        assertEquals(listOf("reverse", "reverse-pokeball"), storedKinds())

        repository.setTicked(id, exeggcuteReverse, ticked = false)
        assertEquals(setOf(exeggcutePokeBall.id), repository.observeTicks(id).first())
    }

    @Test
    fun aSetRemovedFromHomeKeepsItsTicksAndComesBackWithThem() = runTest {
        val id = repository.addSetChallenge("sv08.5", ChallengeLevel.Master, setOf("reverse-masterball"))
        val dex = repository.startDexChallenge()
        repository.setTicked(id, exeggcuteReverse, ticked = true)

        repository.removeFromHome(id)
        assertEquals(listOf(dex), repository.observeChallenges().first().map { it.id })
        assertEquals(setOf(exeggcuteReverse.id), repository.observeTicks(id).first())

        // Tracked again from the level step, with a new level: the same row, its ticks, the new choice.
        assertEquals(id, repository.addSetChallenge("sv08.5", ChallengeLevel.Set))
        val back = repository.observeChallenges().first().single { it.id == id }
        assertEquals(ChallengeLevel.Set, back.level)
        assertEquals(emptySet(), back.switchedOff)
        assertEquals(null, back.removedFromHomeAt)
        assertEquals(setOf(exeggcuteReverse.id), repository.observeTicks(id).first())
        // Still in the order first added.
        assertEquals(listOf(id, dex), repository.observeChallenges().first().map { it.id })
    }

    @Test
    fun undoPutsAChallengeBackAsItWas() = runTest {
        val id = repository.addSetChallenge("sv08.5", ChallengeLevel.Master, setOf("reverse-masterball"))
        repository.removeFromHome(id)
        repository.putBackOnHome(id)
        val back = repository.observeChallenges().first().single()
        assertEquals(ChallengeLevel.Master, back.level)
        assertEquals(setOf("reverse-masterball"), back.switchedOff)
    }

    @Test
    fun theDexChallengeComesBackToo() = runTest {
        val id = repository.startDexChallenge()
        repository.removeFromHome(id)
        assertEquals(emptyList(), repository.observeChallenges().first())
        assertEquals(1_700_000_000_000, db.challengeDao().get(id)?.removedFromHomeAt)

        assertEquals(id, repository.startDexChallenge())
        assertEquals(listOf(id), repository.observeChallenges().first().map { it.id })
    }

    @Test
    fun startFreshClearsOnlyThatSet() = runTest {
        val prismatic = repository.addSetChallenge("sv08.5", ChallengeLevel.Master, setOf("reverse-pokeball"))
        val other = repository.addSetChallenge("me03", ChallengeLevel.Set)
        repository.setTicked(prismatic, exeggcuteReverse, ticked = true)
        repository.setTicked(prismatic, exeggcutePokeBall, ticked = true) // switched off: goes too
        repository.setTicked(other, CatalogueVersion("me03-001:normal", "me03-001", "me03", "normal"), ticked = true)

        repository.clearTicks(prismatic)
        assertEquals(emptySet(), repository.observeTicks(prismatic).first())
        assertEquals(setOf("me03-001:normal"), repository.observeTicks(other).first())
        assertEquals(2, repository.observeChallenges().first().size)
    }

    @Test
    fun theFirstCardCaughtStartsTheDexChallenge() = runTest {
        val collection = CollectionRepository(db.pokemonDao(), repository)
        assertEquals(false, collection.anyCaught())

        // Unticking (a look that changed nothing) doesn't start it.
        collection.setCaught(25, caught = false)
        assertEquals(emptyList(), repository.observeChallenges().first())

        collection.setCaught(25, caught = true)
        val dex = repository.observeChallenges().first().single()
        assertEquals(ChallengeKind.Dex, dex.kind)
        assertEquals(true, collection.anyCaught())

        // Removed from home, the next card caught (by voice here) puts it back: the same row.
        repository.removeFromHome(dex.id)
        collection.markCaught(listOf(4, 7))
        assertEquals(listOf(dex.id), repository.observeChallenges().first().map { it.id })
    }

    @Test
    fun aChallengeIsReportedStartedOncePerTimeOnHome() = runTest {
        val collection = CollectionRepository(db.pokemonDao(), repository, analytics)
        collection.setCaught(25, caught = true)
        collection.setCaught(4, caught = true) // already on home: nothing new
        val dex = repository.observeChallenges().first().single()
        repository.removeFromHome(dex.id)
        repository.putBackOnHome(dex.id)
        repository.removeFromHome(dex.id)
        collection.markCaught(listOf(7)) // back on home by a catch
        repository.addSetChallenge("me03", ChallengeLevel.Set)
        repository.addSetChallenge("me03", ChallengeLevel.Master) // already tracked
        collection.clearCaught()

        assertEquals(
            listOf(
                AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, null, null, returning = false),
                AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Dex),
                AnalyticsEvent.ChallengeMenu(MenuChoice.Undo, ChallengeKind.Dex),
                AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Dex),
                AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, null, null, returning = true),
                AnalyticsEvent.ChallengeStarted(ChallengeKind.Set, "me03", ChallengeLevel.Set, returning = false, editionsOff = 0, raritiesOff = emptyList()),
                AnalyticsEvent.ChallengeMenu(MenuChoice.StartFresh, ChallengeKind.Dex),
            ),
            analytics.events,
        )
    }

    @Test
    fun aSetLeavingHomeIsReportedWithItsSet() = runTest {
        val id = repository.addSetChallenge("me03", ChallengeLevel.Master)
        repository.removeFromHome(id)
        repository.putBackOnHome(id)
        repository.clearTicks(id)

        assertEquals(
            listOf(
                AnalyticsEvent.ChallengeStarted(ChallengeKind.Set, "me03", ChallengeLevel.Master, returning = false, editionsOff = 0, raritiesOff = emptyList()),
                AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Set, "me03", ChallengeLevel.Master),
                AnalyticsEvent.ChallengeMenu(MenuChoice.Undo, ChallengeKind.Set, "me03", ChallengeLevel.Master),
                AnalyticsEvent.ChallengeMenu(MenuChoice.StartFresh, ChallengeKind.Set, "me03", ChallengeLevel.Master),
            ),
            analytics.events,
        )
    }

    @Test
    fun aSetTrackedBeforeRarityGroupsKeepsItsSwitchesAndTicks() = runTest {
        // As 1.6 stored it: a pattern off and the old "reverse" switch, with a tick.
        val id = repository.addSetChallenge("sv08.5", ChallengeLevel.Master, setOf("reverse", "reverse-masterball"))
        repository.setTicked(id, exeggcutePokeBall, ticked = true)

        // The level step now adds a rarity switch beside them...
        repository.changeLevel(id, ChallengeLevel.Master, setOf("reverse-masterball", raritySwitch("special-illustration")))
        var challenge = repository.observeChallenges().first().single()
        assertEquals(setOf("reverse-masterball", "rarity:special-illustration"), challenge.switchedOff)
        assertEquals(setOf("reverse-masterball", "rarity:special-illustration"), challenge.countedOff)
        assertEquals(setOf(exeggcutePokeBall.id), repository.observeTicks(id).first())

        // ...and takes it off again: back to what it was.
        repository.changeLevel(id, ChallengeLevel.Master, setOf("reverse-masterball"))
        challenge = repository.observeChallenges().first().single()
        assertEquals(setOf("reverse-masterball"), challenge.switchedOff)
        assertEquals(setOf(exeggcutePokeBall.id), repository.observeTicks(id).first())
    }

    @Test
    fun switchedOffRarityGroupsAreReportedAtEitherLevel() = runTest {
        val secret = raritySwitch("secret")
        val id = repository.addSetChallenge("swsh12.5", ChallengeLevel.Set, setOf(secret))
        repository.changeLevel(id, ChallengeLevel.Set, setOf(secret, raritySwitch("full-art"), "swsh12.5gg"))
        repository.changeLevel(id, ChallengeLevel.Master, setOf("swsh12.5gg"))

        assertEquals(
            listOf(
                AnalyticsEvent.ChallengeStarted(
                    ChallengeKind.Set, "swsh12.5", ChallengeLevel.Set, returning = false, editionsOff = 0, raritiesOff = listOf("secret"),
                ),
                AnalyticsEvent.ChallengeChanged(
                    "swsh12.5", ChallengeLevel.Set, ChallengeLevel.Set, patternsOff = 0, subsetsOff = 1, raritiesOff = listOf("full-art", "secret"),
                ),
                AnalyticsEvent.ChallengeChanged("swsh12.5", ChallengeLevel.Set, ChallengeLevel.Master, patternsOff = 0, subsetsOff = 1),
            ),
            analytics.events,
        )
    }

    @Test
    fun aChangeToWhatASetCountsIsReported() = runTest {
        val id = repository.addSetChallenge("swsh12.5", ChallengeLevel.Set)
        repository.changeLevel(id, ChallengeLevel.Set, emptySet()) // saved as it was
        repository.changeLevel(id, ChallengeLevel.Set, setOf("reverse-pokeball")) // patterns don't count at the Set level
        repository.changeLevel(id, ChallengeLevel.Master, setOf("reverse-pokeball", "swsh12.5gg"))
        repository.changeLevel(id, ChallengeLevel.Set, setOf("reverse-pokeball", "swsh12.5gg"))

        assertEquals(
            listOf(
                AnalyticsEvent.ChallengeStarted(ChallengeKind.Set, "swsh12.5", ChallengeLevel.Set, returning = false, editionsOff = 0, raritiesOff = emptyList()),
                AnalyticsEvent.ChallengeChanged("swsh12.5", ChallengeLevel.Set, ChallengeLevel.Master, patternsOff = 1, subsetsOff = 1),
                AnalyticsEvent.ChallengeChanged("swsh12.5", ChallengeLevel.Master, ChallengeLevel.Set, patternsOff = 0, subsetsOff = 1),
            ),
            analytics.events,
        )
    }

    @Test
    fun theCatchThatFillsTheDexChallengeReportsItCompleted() = runTest {
        db.pokemonDao().replaceDataset("test", (1..3).map { PokemonEntity(it, "P$it", "p$it", 1, "grass", null, "") })
        val collection = CollectionRepository(db.pokemonDao(), repository, analytics)
        val completed = AnalyticsEvent.ChallengeCompleted(ChallengeKind.Dex, null, null)

        collection.setCaught(1, caught = true)
        collection.markCaught(listOf(2, 3)) // fills it
        collection.markCaught(listOf(3)) // already full
        collection.setCaught(2, caught = false)
        collection.setCaught(2, caught = true) // full again

        assertEquals(
            listOf(AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, null, null, returning = false), completed, completed),
            analytics.events,
        )
    }

    private suspend fun storedKinds(): List<String> = db.useReaderConnection { connection ->
        connection.usePrepared("SELECT kind FROM set_tick ORDER BY kind") { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }
    }
}
