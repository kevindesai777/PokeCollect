package com.pixel.pokecollect.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.pixel.pokecollect.catalogue.CardLanguage
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ChallengeDao {

    /** On home, in the order they were added. */
    @Query("SELECT * FROM challenge WHERE removedFromHomeAt IS NULL ORDER BY id")
    abstract fun observeAll(): Flow<List<ChallengeEntity>>

    @Query("SELECT * FROM challenge WHERE id = :id")
    abstract suspend fun get(id: Long): ChallengeEntity?

    @Query("SELECT * FROM challenge WHERE kind = 'dex' ORDER BY id LIMIT 1")
    abstract suspend fun dex(): ChallengeEntity?

    @Query("SELECT * FROM challenge WHERE setId = :setId AND language = :language")
    abstract suspend fun forSet(setId: String, language: CardLanguage = CardLanguage.English): ChallengeEntity?

    @Query("SELECT * FROM challenge WHERE illustratorId = :illustratorId")
    abstract suspend fun forIllustrator(illustratorId: String): ChallengeEntity?

    @Query("SELECT versionId FROM set_tick WHERE challengeId = :challengeId")
    abstract fun observeTickedVersions(challengeId: Long): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertTick(tick: SetTickEntity)

    @Query("DELETE FROM set_tick WHERE challengeId = :challengeId AND versionId = :versionId")
    abstract suspend fun deleteTick(challengeId: Long, versionId: String)

    /** Several ticks at once (a Set-level tick clears every version of a card): one change for the screen. */
    @Transaction
    open suspend fun changeTicks(challengeId: Long, tick: List<SetTickEntity>, untick: List<String>) {
        tick.forEach { insertTick(it) }
        untick.forEach { deleteTick(challengeId, it) }
    }

    @Insert
    protected abstract suspend fun insert(challenge: ChallengeEntity): Long

    @Update
    protected abstract suspend fun update(challenge: ChallengeEntity)

    /** The Dex Challenge's row, created if it isn't there, back on home if it was removed. Never a second one. */
    @Transaction
    open suspend fun dexChallenge(createdAt: Long): Long {
        val dex = dex() ?: return insert(
            ChallengeEntity(kind = ChallengeKind.Dex, setId = null, level = null, switchedOff = emptySet(), createdAt = createdAt),
        )
        if (dex.removedFromHomeAt != null) update(dex.copy(removedFromHomeAt = null))
        return dex.id
    }

    /**
     * [setId]'s challenge in [language], created with [level] and [switchedOff] if it isn't there. One per set and language. On
     * home already, it stays as it was set up; removed from home, it comes back with this [level] and
     * [switchedOff] (chosen again on the level step) and its ticks.
     */
    @Transaction
    open suspend fun setChallenge(
        setId: String,
        level: ChallengeLevel,
        switchedOff: Set<String>,
        createdAt: Long,
        language: CardLanguage = CardLanguage.English,
    ): Long {
        val set = forSet(setId, language) ?: return insert(
            ChallengeEntity(
                kind = ChallengeKind.Set, setId = setId, level = level, switchedOff = switchedOff, createdAt = createdAt, language = language,
            ),
        )
        if (set.removedFromHomeAt != null) update(set.copy(level = level, switchedOff = switchedOff, removedFromHomeAt = null))
        return set.id
    }

    /** [illustratorId]'s challenge, by the rules of [setChallenge]: one per illustrator, and a removed one comes back. */
    @Transaction
    open suspend fun illustratorChallenge(illustratorId: String, level: ChallengeLevel, switchedOff: Set<String>, createdAt: Long): Long {
        val challenge = forIllustrator(illustratorId) ?: return insert(
            ChallengeEntity(
                kind = ChallengeKind.Illustrator, setId = null, level = level, switchedOff = switchedOff, createdAt = createdAt,
                illustratorId = illustratorId,
            ),
        )
        if (challenge.removedFromHomeAt != null) update(challenge.copy(level = level, switchedOff = switchedOff, removedFromHomeAt = null))
        return challenge.id
    }

    @Query("UPDATE challenge SET removedFromHomeAt = :at WHERE id = :id")
    abstract suspend fun removeFromHome(id: Long, at: Long)

    @Query("UPDATE challenge SET removedFromHomeAt = NULL WHERE id = :id")
    abstract suspend fun backOnHome(id: Long)

    @Query("DELETE FROM set_tick WHERE challengeId = :challengeId")
    abstract suspend fun deleteTicks(challengeId: Long)

    @Transaction
    open suspend fun change(id: Long, edit: (ChallengeEntity) -> ChallengeEntity) {
        val challenge = requireNotNull(get(id)) { "no challenge $id" }
        update(edit(challenge))
    }
}
