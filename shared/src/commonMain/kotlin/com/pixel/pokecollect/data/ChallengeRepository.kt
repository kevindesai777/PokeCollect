package com.pixel.pokecollect.data

import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.analytics.NoAnalytics
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CatalogueVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    /** Every challenge on home, in the order added: the Dex Challenge, sets and illustrators. Re-emits on every change. */
    fun observeChallenges(): Flow<List<ChallengeEntity>> = dao.observeAll()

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
     * Starts tracking [setId] in [language], or returns its challenge if it's already tracked (as it was set up then).
     * One removed from home comes back with its ticks, at this [level] and [switchedOff].
     */
    suspend fun addSetChallenge(
        setId: String,
        level: ChallengeLevel,
        switchedOff: Set<String> = emptySet(),
        language: CardLanguage = CardLanguage.English,
    ): Long {
        val before = dao.forSet(setId, language)
        val id = dao.setChallenge(setId, level, switchedOff, createdAt = now(), language)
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
     */
    suspend fun addIllustratorChallenge(illustratorId: String, level: ChallengeLevel, switchedOff: Set<String> = emptySet()): Long {
        val before = dao.forIllustrator(illustratorId)
        val id = dao.illustratorChallenge(illustratorId, level, switchedOff, createdAt = now())
        if (before == null || before.removedFromHomeAt != null) {
            val off = switchedOffAt(level, switchedOff)
            analytics.track(
                AnalyticsEvent.ChallengeStarted(
                    ChallengeKind.Illustrator, setId = null, level, returning = before != null,
                    editionsOff = off.count { it in EditionKinds }, raritiesOff = rarityGroupsOff(off), illustratorId = illustratorId,
                    setKindsOff = AlsoCollectSetKinds.count { setKindSwitch(it) in off },
                ),
            )
        }
        return id
    }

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
        tickLock.withLock {
            dao.deleteTicks(challengeId)
            forgetBulkTick(challengeId)
        }
        trackMenu(MenuChoice.StartFresh, challengeId)
    }

    private suspend fun trackMenu(action: MenuChoice, challengeId: Long) {
        val challenge = dao.get(challengeId) ?: return
        analytics.track(AnalyticsEvent.ChallengeMenu(action, challenge.kind, challenge.setId, challenge.level, challenge.illustratorId))
    }

    /**
     * The level step for a tracked set or illustrator: its level, and what not to count (version kinds, subsets,
     * rarity groups, an illustrator's kinds of set). Changes what's counted; the ticks stay. Reported when what's
     * counted changed.
     */
    suspend fun changeLevel(challengeId: Long, level: ChallengeLevel, switchedOff: Set<String>) {
        val before = requireNotNull(dao.get(challengeId)) { "no challenge $challengeId" }
        require(before.kind != ChallengeKind.Dex) { "the Dex Challenge has no level" }
        val after = before.copy(level = level, switchedOff = switchedOff)
        dao.change(challengeId) { it.copy(level = level, switchedOff = switchedOff) }
        if (before.setId == null && before.illustratorId == null) return
        val levelBefore = before.level ?: ChallengeLevel.Set
        if (levelBefore != level || before.countedOff != after.countedOff) {
            val rarities = rarityGroupsOff(after.countedOff)
            val (editions, rest) = after.countedOff.filter { rarityGroupOf(it) == null }.partition { it in EditionKinds }
            val (patterns, others) = rest.partition { it.startsWith("reverse-") }
            // A set's others are its subsets; an illustrator's, the kinds of set left out ("Also collect").
            val setKinds = AlsoCollectSetKinds.count { setKindSwitch(it) in others }
            analytics.track(
                AnalyticsEvent.ChallengeChanged(
                    before.setId, levelBefore, level, patternsOff = patterns.size,
                    subsetsOff = if (before.illustratorId != null) setKinds else others.size, editionsOff = editions.size,
                    raritiesOff = rarities, illustratorId = before.illustratorId,
                ),
            )
        }
    }

    /** The rarity groups among [switchedOff], for the events: only the catalogue's own IDs, in their order. */
    private fun rarityGroupsOff(switchedOff: Set<String>): List<String> {
        val off = switchedOff.mapNotNull { rarityGroupOf(it) }
        return RarityGroups.filter { it in off }
    }

    /** A tick or untick by hand. Run it inside [writeTicks]. */
    suspend fun setTicked(challengeId: Long, version: CatalogueVersion, ticked: Boolean) {
        if (ticked) {
            dao.insertTick(SetTickEntity(challengeId, version.id, version.kind))
        } else {
            dao.deleteTick(challengeId, version.id)
        }
        touchedByHand(challengeId, setOf(version.id))
    }

    /** Ticks and unticks several versions by hand, in one transaction. Run it inside [writeTicks]. */
    suspend fun setTicked(challengeId: Long, changes: List<TickChange>) {
        dao.changeTicks(
            challengeId,
            tick = changes.filter { it.ticked }.map { SetTickEntity(challengeId, it.version.id, it.version.kind) },
            untick = changes.filter { !it.ticked }.map { it.version.id },
        )
        touchedByHand(challengeId, changes.mapTo(HashSet()) { it.version.id })
    }

    /**
     * One lock for every write to a set's or illustrator's ticks, from any screen: the set's rows, its card page, the
     * bulk tick and its Undo. Two writes can't both see the last version go in, so a fill is reported once.
     */
    private val tickLock = Mutex()

    /**
     * Runs [write] (ticks or unticks in [challengeId]) under the tick lock. When [adds] and the challenge goes from
     * not complete to complete, reports challenge_completed, with [bulk] for a bulk tick. [complete] says whether
     * everything the challenge counts is in its ticks; null when it can't tell yet (the catalogue hasn't loaded):
     * then nothing is reported.
     */
    suspend fun writeTicks(
        challengeId: Long,
        adds: Boolean,
        bulk: Boolean = false,
        complete: (ChallengeEntity, Set<String>) -> Boolean?,
        write: suspend () -> Unit,
    ) {
        tickLock.withLock { writeLocked(challengeId, adds, bulk, complete, write) }
    }

    /** [writeTicks] inside the lock; true when it reported the challenge completed. */
    private suspend fun writeLocked(
        challengeId: Long,
        adds: Boolean,
        bulk: Boolean,
        complete: (ChallengeEntity, Set<String>) -> Boolean?,
        write: suspend () -> Unit,
    ): Boolean {
        suspend fun completeNow(): Pair<ChallengeEntity, Boolean?>? = dao.get(challengeId)?.let { it to complete(it, observeTicks(challengeId).first()) }
        val before = if (adds) completeNow() else null
        write()
        if (before?.second != false) return false
        val (challenge, after) = completeNow() ?: return false
        if (after != true || (challenge.setId == null && challenge.illustratorId == null)) return false
        analytics.track(
            AnalyticsEvent.ChallengeCompleted(challenge.kind, challenge.setId, challenge.level ?: ChallengeLevel.Set, challenge.illustratorId, bulk = bulk),
        )
        return true
    }

    /** The last bulk tick that can still be undone: its versions, less any ticked or unticked by hand since. */
    private data class BulkTickRecord(val id: Long, val challengeId: Long, val versions: Set<String>, val completed: Boolean = false)

    /** A bulk tick that can still be undone: [id] changes with each one; [versions] are its own, less any touched by hand since. */
    data class UndoableBulkTick(val id: Long, val versions: Set<String>)

    private val lastBulkTick = MutableStateFlow<BulkTickRecord?>(null)
    private var bulkTicks = 0L

    /**
     * The last bulk tick in [challengeId] that can still be undone; null when there's none (never, undone, or Start
     * fresh). The set's screen shows its note while it's one made during its visit, and plays no catch effects for the
     * ticks it brings.
     */
    fun observeBulkTick(challengeId: Long): Flow<UndoableBulkTick?> =
        lastBulkTick.map { record -> record?.takeIf { it.challengeId == challengeId }?.let { UndoableBulkTick(it.id, it.versions) } }
            .distinctUntilChanged()

    /** The [observeBulkTick] number now. */
    fun bulkTickNow(challengeId: Long): Long? = lastBulkTick.value?.takeIf { it.challengeId == challengeId }?.id

    /**
     * Tick in bulk: ticks [versions] in [challengeId] in one transaction, those not ticked already, and keeps them for
     * [undoBulkTick]. [onWritten] runs once they're written, before challenge_completed is reported (with `bulk`) if it
     * fills the challenge ([complete] as in [writeTicks]): so bulk_ticked comes first.
     * Returns how many versions it added.
     */
    suspend fun bulkTick(
        challengeId: Long,
        versions: List<CatalogueVersion>,
        complete: (ChallengeEntity, Set<String>) -> Boolean?,
        onWritten: () -> Unit = {},
    ): Int = tickLock.withLock {
        var added = emptyList<CatalogueVersion>()
        var record: BulkTickRecord? = null
        val completed = writeLocked(challengeId, adds = true, bulk = true, complete) {
            val ticks = observeTicks(challengeId).first()
            added = versions.distinctBy { it.id }.filter { it.id !in ticks }
            dao.changeTicks(challengeId, tick = added.map { SetTickEntity(challengeId, it.id, it.kind) }, untick = emptyList())
            if (added.isNotEmpty()) {
                record = BulkTickRecord(++bulkTicks, challengeId, added.mapTo(HashSet()) { it.id }).also { lastBulkTick.value = it }
            }
            onWritten()
        }
        if (completed) record?.let { done -> lastBulkTick.update { if (it?.id == done.id) it.copy(completed = true) else it } }
        added.size
    }

    /**
     * The Undo after a bulk tick: unticks exactly what it added, less anything ticked or unticked by hand since, and
     * nothing else. Returns how many versions came off (0 when there's nothing to undo).
     */
    suspend fun undoBulkTick(challengeId: Long): Int {
        val record = tickLock.withLock {
            val record = lastBulkTick.value?.takeIf { it.challengeId == challengeId } ?: return 0
            dao.changeTicks(challengeId, tick = emptyList(), untick = record.versions.toList())
            lastBulkTick.value = null
            record
        }
        val challenge = dao.get(challengeId)
        if (challenge?.setId != null) {
            analytics.track(
                AnalyticsEvent.BulkTickUndone(challenge.setId, challenge.level ?: ChallengeLevel.Set, undidCompletion = record.completed),
            )
        }
        return record.versions.size
    }

    /** A version ticked or unticked by hand is no longer the bulk tick's to undo. */
    private fun touchedByHand(challengeId: Long, versionIds: Set<String>) {
        lastBulkTick.update { record ->
            if (record?.challengeId == challengeId && record.versions.any { it in versionIds }) record.copy(versions = record.versions - versionIds) else record
        }
    }

    private fun forgetBulkTick(challengeId: Long) {
        lastBulkTick.update { record -> record?.takeIf { it.challengeId != challengeId } }
    }
}
