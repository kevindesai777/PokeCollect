package com.pixel.pokecollect.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.pixel.pokecollect.catalogue.CardLanguage

/**
 * Something the person tracks: the Dex Challenge, one set or one illustrator. User data, never reloaded.
 * Home lists these rows in the order they were added (by [id]).
 *
 * One challenge per set in each language and one per illustrator ([setId] with [language], and [illustratorId], are unique; SQLite never
 * calls two nulls equal, so the rows without one don't clash). The Dex Challenge has neither, so an
 * index can't hold it to one row: `ChallengeRepository` does. A row removed from home stays, so a set
 * or an illustrator tracked again finds it.
 */
@Entity(
    tableName = "challenge",
    indices = [Index(value = ["setId", "language"], unique = true), Index(value = ["illustratorId"], unique = true)],
)
data class ChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: ChallengeKind,
    /** The catalogue set ("me03") for a set challenge; null for the others. */
    val setId: String?,
    /** What a set or illustrator challenge counts; null for the Dex Challenge. */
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
    /**
     * The catalogue illustrator ("yuka-morii") for an illustrator challenge; null for the others. Plain text
     * like [setId]: the catalogue is another file, and its illustrator IDs never change (pokecollect.db 4).
     */
    val illustratorId: String? = null,
    /**
     * The language of the cards a set challenge collects: the same set in English and in French is two challenges,
     * each with its own ticks. English for the Dex Challenge and illustrators (pokecollect.db 5).
     */
    @ColumnInfo(defaultValue = "en")
    val language: CardLanguage = CardLanguage.English,
)

/**
 * One ticked version in a set or illustrator challenge (the table kept its first name). A tick is a row;
 * unticking deletes it. It belongs to one challenge: the same version ticked in two challenges is two rows,
 * and neither knows of the other.
 *
 * [versionId] ("me03-120:holo") is plain text, not a foreign key: the catalogue is a different file
 * and is reloaded, and a version that leaves it keeps its tick (not shown or counted) in case it
 * comes back. [kind] is the version's kind when it was ticked, and nothing reads it: count by the catalogue's
 * kind, which can be corrected later (86 of 30th Celebration's "normal" cards turned out to be holos).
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

    /** Every card one illustrator is credited for, at the Set or Master level like a set (Kevin, 2026-12-17). */
    Illustrator("illustrator"),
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

    @TypeConverter
    fun languageToCode(language: CardLanguage): String = language.code

    /** A language this app doesn't know (a newer app's, restored from a backup) reads as English rather than failing. */
    @TypeConverter
    fun codeToLanguage(code: String): CardLanguage = CardLanguage.of(code) ?: CardLanguage.English

    /** Sorted and comma-joined; nothing switched off is the empty string. */
    @TypeConverter
    fun switchesToText(switches: Set<String>): String = switches.sorted().joinToString(",")

    @TypeConverter
    fun textToSwitches(text: String): Set<String> = text.split(',').filter { it.isNotEmpty() }.toSet()
}
