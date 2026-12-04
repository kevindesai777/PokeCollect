package com.pixel.pokecollect.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ChallengeDao {

    /** In the order they were added. */
    @Query("SELECT * FROM challenge ORDER BY id")
    abstract fun observeAll(): Flow<List<ChallengeEntity>>

    @Query("SELECT * FROM challenge WHERE id = :id")
    abstract suspend fun get(id: Long): ChallengeEntity?

    @Query("SELECT * FROM challenge WHERE kind = 'dex' ORDER BY id LIMIT 1")
    abstract suspend fun dex(): ChallengeEntity?

    @Query("SELECT * FROM challenge WHERE setId = :setId")
    abstract suspend fun forSet(setId: String): ChallengeEntity?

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

    /** The Dex Challenge's row, created if it isn't there. Never a second one. */
    @Transaction
    open suspend fun dexChallenge(createdAt: Long): Long =
        dex()?.id ?: insert(
            ChallengeEntity(kind = ChallengeKind.Dex, setId = null, level = null, switchedOff = emptySet(), createdAt = createdAt),
        )

    /** [setId]'s challenge, created with [level] and [switchedOff] if it isn't there. One per set. */
    @Transaction
    open suspend fun setChallenge(setId: String, level: ChallengeLevel, switchedOff: Set<String>, createdAt: Long): Long =
        forSet(setId)?.id ?: insert(
            ChallengeEntity(kind = ChallengeKind.Set, setId = setId, level = level, switchedOff = switchedOff, createdAt = createdAt),
        )

    @Transaction
    open suspend fun change(id: Long, edit: (ChallengeEntity) -> ChallengeEntity) {
        val challenge = requireNotNull(get(id)) { "no challenge $id" }
        update(edit(challenge))
    }
}
