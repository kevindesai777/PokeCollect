package com.pixel.pokecollect.data

import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.analytics.NoAnalytics
import com.pixel.pokecollect.catalogue.CatalogueVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/**
 * What the person tracks and their set and illustrator ticks, in pokecollect.db. The Dex Challenge's own
 * ticks stay in [CollectionRepository]. Challenges are independent: a tick belongs to one challenge, and
 * ticking in one never ticks another, whatever cards they share (ChallengeIndependenceTest).
 */
class ChallengeRepository(
    private val dao: ChallengeDao,
    private val analytics: Analytics = NoAnalytics,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    /**
     * Every challenge on home, in the order added; re-emits when one is added, changed or removed.
     *
     * Not illustrator challenges yet: they have no screen, so home, the opening screen and the set picker never
     * see one ([observeIllustratorChallenges] has them).
     */
    fun observeChallenges(): Flow<List<ChallengeEntity>> =
        dao.observeAll().map { all -> all.filter { it.kind != ChallengeKind.Illustrator } }

    /** The illustrator challenges on home, in the order added. */
    fun observeIllustratorChallenges(): Flow<List<ChallengeEntity>> =
        dao.observeAll().map { all -> all.filter { it.kind == ChallengeKind.Illustrator } }

    /** The version IDs ticked in [challengeId]; re-emits on every tick. */
    fun observeTicks(challengeId: Long): Flow<Set<String>> = dao.observeTickedVersions(challengeId).map { it.toSet() }

    /** Starts the Dex Challenge, or returns it if it's already tracked; one removed from home comes back. */
    suspend fun startDexChallenge(): Long {
        val before = dao.dex()
        val id = dao.dexChallenge(createdAt = now())
        if (before == null || before.removedFromHomeAt != null) {
            analytics.track(AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, setId = null, level = null, returning = before != null))
        }
        return id
    }

    /**
     * Starts tracking [setId], or returns its challenge if it's already tracked (as it was set up then).
     * One removed from home comes back with its ticks, at this [level] and [switchedOff].
     */
    suspend fun addSetChallenge(setId: String, level: ChallengeLevel, switchedOff: Set<String> = emptySet()): Long {
        val before = dao.forSet(setId)
        val id = dao.setChallenge(setId, level, switchedOff, createdAt = now())
        if (before == null || before.removedFromHomeAt != null) {
            val off = switchedOffAt(level, switchedOff)
            analytics.track(
                AnalyticsEvent.ChallengeStarted(
                    ChallengeKind.Set, setId, level, returning = before != null,
                    editionsOff = off.count { it in EditionKinds }, raritiesOff = rarityGroupsOff(off),
                ),
            )
        }
        return id
    }

    /**
     * Starts tracking an illustrator ([illustratorId] from the catalogue, "yuka-morii"), or returns their challenge
     * if it's already tracked (as it was set up then). One removed from home comes back with its ticks, at this
     * [level] and [switchedOff]. Its ticks are its own: see the class comment.
     *
     * Nothing is reported yet: no screen calls this, and its events come with the screen that does.
     */
    suspend fun addIllustratorChallenge(illustratorId: String, level: ChallengeLevel, switchedOff: Set<String> = emptySet()): Long =
        dao.illustratorChallenge(illustratorId, level, switchedOff, createdAt = now())

    /** Takes [challengeId] off home. Its ticks (set ticks, or the Dex Challenge's caught cards) stay. */
    suspend fun removeFromHome(challengeId: Long) {
        dao.removeFromHome(challengeId, at = now())
        trackMenu(MenuChoice.RemoveFromHome, challengeId)
    }

    /** Undo for [removeFromHome]. */
    suspend fun putBackOnHome(challengeId: Long) {
        dao.backOnHome(challengeId)
        trackMenu(MenuChoice.Undo, challengeId)
    }

    /** Start fresh for a set: every tick in [challengeId] goes, switched-off versions' too. */
    suspend fun clearTicks(challengeId: Long) {
        dao.deleteTicks(challengeId)
        trackMenu(MenuChoice.StartFresh, challengeId)
    }

    private suspend fun trackMenu(action: MenuChoice, challengeId: Long) {
        val challenge = dao.get(challengeId) ?: return
        // An illustrator challenge's events come with its screen (and say which illustrator, like a set's).
        if (challenge.kind == ChallengeKind.Illustrator) return
        analytics.track(AnalyticsEvent.ChallengeMenu(action, challenge.kind, challenge.setId, challenge.level))
    }

    /**
     * The level step for a tracked set: its level, and the version kinds and subsets not to count. Changes
     * what's counted; the ticks stay. Reported when what's counted changed.
     */
    suspend fun changeSet(challengeId: Long, level: ChallengeLevel, switchedOff: Set<String>) {
        val before = requireNotNull(dao.get(challengeId)) { "no challenge $challengeId" }
        require(before.kind == ChallengeKind.Set) { "only a set challenge has a level" }
        val after = before.copy(level = level, switchedOff = switchedOff)
        dao.change(challengeId) { it.copy(level = level, switchedOff = switchedOff) }
        val setId = before.setId ?: return
        val levelBefore = before.level ?: ChallengeLevel.Set
        if (levelBefore != level || before.countedOff != after.countedOff) {
            val rarities = rarityGroupsOff(after.countedOff)
            val (editions, rest) = after.countedOff.filter { rarityGroupOf(it) == null }.partition { it in EditionKinds }
            val (patterns, subsets) = rest.partition { it.startsWith("reverse-") }
            analytics.track(
                AnalyticsEvent.ChallengeChanged(
                    setId, levelBefore, level, patternsOff = patterns.size, subsetsOff = subsets.size, editionsOff = editions.size,
                    raritiesOff = rarities,
                ),
            )
        }
    }

    /** The rarity groups among [switchedOff], for the events: only the catalogue's own IDs, in their order. */
    private fun rarityGroupsOff(switchedOff: Set<String>): List<String> {
        val off = switchedOff.mapNotNull { rarityGroupOf(it) }
        return RarityGroups.filter { it in off }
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
