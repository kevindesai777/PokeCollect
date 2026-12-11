package com.pixel.pokecollect.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

/**
 * Something the person tracks: the Dex Challenge or one set. User data, never reloaded. Home lists
 * these rows in the order they were added (by [id]).
 *
 * One challenge per set ([setId] is unique). The Dex Challenge has no set, so SQLite's unique index
 * can't hold it to one row: `ChallengeRepository` does. A row removed from home stays, so a set
 * tracked again finds it.
 */
@Entity(tableName = "challenge", indices = [Index(value = ["setId"], unique = true)])
data class ChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: ChallengeKind,
    /** The catalogue set ("me03") for a set challenge; null for the Dex Challenge. */
    val setId: String?,
    /** What a set challenge counts; null for the Dex Challenge. */
    val level: ChallengeLevel?,
    /** Version kinds ("reverse-masterball") and subsets ("swsh9tg") this person doesn't count here. */
    val switchedOff: Set<String>,
    /** Milliseconds since the epoch. */
    val createdAt: Long,
    /**
     * When the person removed it from home (milliseconds since the epoch); null while it's on home.
     * A removed challenge keeps its level, switches and ticks, and comes back as it was when it's
     * tracked again (Kevin, 2026-12-10). Only Start fresh clears ticks.
     */
    val removedFromHomeAt: Long? = null,
)

/**
 * One ticked version in a set challenge. A tick is a row; unticking deletes it.
 *
 * [versionId] ("me03-120:holo") is plain text, not a foreign key: the catalogue is a different file
 * and is reloaded, and a version that leaves it keeps its tick (not shown or counted) in case it
 * comes back. [kind] is fixed by the version ID ("holo", "reverse-pokeball"), so counts by kind need
 * only this table.
 */
@Entity(
    tableName = "set_tick",
    primaryKeys = ["challengeId", "versionId"],
    foreignKeys = [
        ForeignKey(
            entity = ChallengeEntity::class,
            parentColumns = ["id"],
            childColumns = ["challengeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SetTickEntity(
    val challengeId: Long,
    val versionId: String,
    val kind: String,
)

/** Stored as [code], never the enum name, so renaming an entry can't change people's data. */
enum class ChallengeKind(val code: String) {
    Dex("dex"),
    Set("set"),
}

/** Set: a card counts once if any version is ticked. Master: every pack version counts. */
enum class ChallengeLevel(val code: String) {
    Set("set"),
    Master("master"),
}

class ChallengeConverters {
    @TypeConverter
    fun kindToCode(kind: ChallengeKind): String = kind.code

    @TypeConverter
    fun codeToKind(code: String): ChallengeKind = ChallengeKind.entries.first { it.code == code }

    @TypeConverter
    fun levelToCode(level: ChallengeLevel?): String? = level?.code

    @TypeConverter
    fun codeToLevel(code: String?): ChallengeLevel? = code?.let { c -> ChallengeLevel.entries.first { it.code == c } }

    /** Sorted and comma-joined; nothing switched off is the empty string. */
    @TypeConverter
    fun switchesToText(switches: Set<String>): String = switches.sorted().joinToString(",")

    @TypeConverter
    fun textToSwitches(text: String): Set<String> = text.split(',').filter { it.isNotEmpty() }.toSet()
}
