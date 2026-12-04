package com.pixel.pokecollect.data

import androidx.room.useReaderConnection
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
    private val repository by lazy { ChallengeRepository(db.challengeDao(), now = { 1_700_000_000_000 }) }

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

        repository.setLevel(id, ChallengeLevel.Master)
        repository.setSwitchedOff(id, setOf("reverse-masterball", "reverse-pokeball"))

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
    fun theDexChallengeHasNoLevel() = runTest {
        val id = repository.startDexChallenge()
        assertFailsWith<IllegalArgumentException> { repository.setLevel(id, ChallengeLevel.Master) }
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

    private suspend fun storedKinds(): List<String> = db.useReaderConnection { connection ->
        connection.usePrepared("SELECT kind FROM set_tick ORDER BY kind") { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }
    }
}
