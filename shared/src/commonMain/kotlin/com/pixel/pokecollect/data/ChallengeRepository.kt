package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CatalogueVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/**
 * What the person tracks and their set ticks, in pokecollect.db. The Dex Challenge's own ticks stay
 * in [CollectionRepository]: challenges are independent, and ticking in one never ticks another.
 */
class ChallengeRepository(
    private val dao: ChallengeDao,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    /** Every challenge, in the order added; re-emits when one is added or changed. */
    fun observeChallenges(): Flow<List<ChallengeEntity>> = dao.observeAll()

    /** The version IDs ticked in [challengeId]; re-emits on every tick. */
    fun observeTicks(challengeId: Long): Flow<Set<String>> = dao.observeTickedVersions(challengeId).map { it.toSet() }

    /** Starts the Dex Challenge, or returns it if it's already tracked. */
    suspend fun startDexChallenge(): Long = dao.dexChallenge(createdAt = now())

    /** Starts tracking [setId], or returns its challenge if it's already tracked (as it was set up then). */
    suspend fun addSetChallenge(setId: String, level: ChallengeLevel, switchedOff: Set<String> = emptySet()): Long =
        dao.setChallenge(setId, level, switchedOff, createdAt = now())

    /** Changes what's counted; the ticks stay. */
    suspend fun setLevel(challengeId: Long, level: ChallengeLevel) {
        dao.change(challengeId) {
            require(it.kind == ChallengeKind.Set) { "only a set challenge has a level" }
            it.copy(level = level)
        }
    }

    /** Version kinds and subsets not to count; the ticks stay. */
    suspend fun setSwitchedOff(challengeId: Long, switchedOff: Set<String>) {
        dao.change(challengeId) { it.copy(switchedOff = switchedOff) }
    }

    suspend fun setTicked(challengeId: Long, version: CatalogueVersion, ticked: Boolean) {
        if (ticked) {
            dao.insertTick(SetTickEntity(challengeId, version.id, version.kind))
        } else {
            dao.deleteTick(challengeId, version.id)
        }
    }

    /** Ticks and unticks several versions in one transaction. */
    suspend fun setTicked(challengeId: Long, changes: List<TickChange>) {
        dao.changeTicks(
            challengeId,
            tick = changes.filter { it.ticked }.map { SetTickEntity(challengeId, it.version.id, it.version.kind) },
            untick = changes.filter { !it.ticked }.map { it.version.id },
        )
    }
}
