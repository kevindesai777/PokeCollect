package com.pixel.pokecollect.catalogue

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.useWriterConnection

/** Room gives a DAO that's an abstract class its database, for [truncateWal]. */
@Dao
abstract class CatalogueDao(private val database: RoomDatabase) {

    @Query("SELECT value FROM catalogue_meta WHERE `key` = 'version'")
    abstract suspend fun version(): String?

    @Query("SELECT * FROM era ORDER BY sortOrder")
    abstract suspend fun eras(): List<EraEntity>

    @Query("SELECT * FROM card_set")
    abstract suspend fun sets(): List<CardSetEntity>

    @Query("SELECT * FROM set_total")
    abstract suspend fun totals(): List<SetTotalEntity>

    @Query("SELECT * FROM card WHERE setId IN (:setIds) ORDER BY sortKey")
    abstract suspend fun cards(setIds: List<String>): List<CardEntity>

    @Query("SELECT * FROM version WHERE setId IN (:setIds) ORDER BY position")
    abstract suspend fun versions(setIds: List<String>): List<VersionEntity>

    @Query("SELECT * FROM illustrator")
    abstract suspend fun illustrators(): List<IllustratorEntity>

    /** Every card listed under an illustrator, a jointly credited one included. */
    @Query("SELECT card.* FROM card JOIN card_illustrator ON card_illustrator.cardId = card.id WHERE card_illustrator.illustratorId = :illustratorId")
    abstract suspend fun illustratorCards(illustratorId: String): List<CardEntity>

    /**
     * The versions of those cards. A version's ID is its card's ID, a colon and the version key ("me03-120:holo"),
     * so a card's versions are the IDs from "me03-120:" up to "me03-120;" (the next character after a colon): a range
     * of the version table's own key (no card ID holds a colon: the build checks). Joining on version.cardId would read all 35,000 versions each time, as that
     * column has no index, and an index for it would add about 0.6 MB.
     */
    @Query(
        "SELECT version.* FROM card_illustrator JOIN version " +
            "ON version.id >= card_illustrator.cardId || ':' AND version.id < card_illustrator.cardId || ';' " +
            "WHERE card_illustrator.illustratorId = :illustratorId ORDER BY version.position",
    )
    abstract suspend fun illustratorVersions(illustratorId: String): List<VersionEntity>

    /**
     * Every illustrator's cards and versions (nothing switched off), and the release dates of the first and last
     * set they're in: the picker's rows. A card's versions are found by the range of their IDs, as in
     * [illustratorVersions].
     */
    @Query(
        "SELECT card_illustrator.illustratorId AS illustratorId, COUNT(*) AS cards, " +
            "SUM((SELECT COUNT(*) FROM version WHERE version.id >= card_illustrator.cardId || ':' " +
            "AND version.id < card_illustrator.cardId || ';')) AS versions, " +
            "MIN(card_set.releaseDate) AS firstRelease, MAX(card_set.releaseDate) AS lastRelease " +
            "FROM card_illustrator JOIN card ON card.id = card_illustrator.cardId JOIN card_set ON card_set.id = card.setId " +
            "GROUP BY card_illustrator.illustratorId",
    )
    abstract suspend fun illustratorStats(): List<IllustratorStats>

    /** The numbers of [setIds]' own cards (not those filed from another set): where a subset's images are. */
    @Query("SELECT setId, number FROM card WHERE setId IN (:setIds) AND fromSetId IS NULL")
    abstract suspend fun ownNumbers(setIds: List<String>): List<SetNumber>

    @Query("SELECT * FROM set_name WHERE language = :language")
    abstract suspend fun setNames(language: String): List<SetNameEntity>

    @Query("SELECT DISTINCT language FROM set_name")
    abstract suspend fun languages(): List<String>

    @Query("SELECT * FROM card_name WHERE language = :language AND setId IN (:setIds)")
    abstract suspend fun cardNames(language: String, setIds: List<String>): List<CardNameEntity>

    @Query("SELECT COUNT(*) FROM card")
    abstract suspend fun cardCount(): Int

    @Query("SELECT COUNT(*) FROM version")
    abstract suspend fun versionCount(): Int

    /**
     * Swaps in a whole catalogue in one transaction, the version last: a load killed half-way
     * leaves the old version (or none) behind, so the next start loads again.
     */
    @Transaction
    open suspend fun replaceAll(
        version: String,
        eras: List<EraEntity>,
        sets: List<CardSetEntity>,
        totals: List<SetTotalEntity>,
        cards: List<CardEntity>,
        versions: List<VersionEntity>,
        illustrators: List<IllustratorEntity>,
        cardIllustrators: List<CardIllustratorEntity>,
        setNames: List<SetNameEntity> = emptyList(),
        cardNames: List<CardNameEntity> = emptyList(),
    ) {
        clearMeta()
        clearCardNames()
        clearSetNames()
        clearCardIllustrators()
        clearIllustrators()
        clearVersions()
        clearCards()
        clearTotals()
        clearSets()
        clearEras()
        insertEras(eras)
        insertSets(sets)
        insertTotals(totals)
        insertCards(cards)
        insertVersions(versions)
        insertIllustrators(illustrators)
        insertCardIllustrators(cardIllustrators)
        insertSetNames(setNames)
        insertCardNames(cardNames)
        upsertMeta(CatalogueMetaEntity("version", version))
    }

    /**
     * Empties catalogue.db-wal. A load writes the whole catalogue through it, and SQLite keeps the file at the largest
     * size it reached until a checkpoint truncates it. Apps are killed rather than closed, so without this it stays
     * (8.5 MB on a Pixel 8 after the update from 1.5, beside a 5.8 MB catalogue.db). Run it outside a transaction.
     */
    open suspend fun truncateWal() {
        database.useWriterConnection { connection ->
            connection.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
        }
    }

    @Query("DELETE FROM catalogue_meta") protected abstract suspend fun clearMeta()
    @Query("DELETE FROM card_illustrator") protected abstract suspend fun clearCardIllustrators()
    @Query("DELETE FROM illustrator") protected abstract suspend fun clearIllustrators()
    @Query("DELETE FROM version") protected abstract suspend fun clearVersions()
    @Query("DELETE FROM card") protected abstract suspend fun clearCards()
    @Query("DELETE FROM set_total") protected abstract suspend fun clearTotals()
    @Query("DELETE FROM card_set") protected abstract suspend fun clearSets()
    @Query("DELETE FROM era") protected abstract suspend fun clearEras()

    @Query("DELETE FROM set_name") protected abstract suspend fun clearSetNames()
    @Query("DELETE FROM card_name") protected abstract suspend fun clearCardNames()

    @Insert protected abstract suspend fun insertSetNames(names: List<SetNameEntity>)
    @Insert protected abstract suspend fun insertCardNames(names: List<CardNameEntity>)
    @Insert protected abstract suspend fun insertEras(eras: List<EraEntity>)
    @Insert protected abstract suspend fun insertSets(sets: List<CardSetEntity>)
    @Insert protected abstract suspend fun insertTotals(totals: List<SetTotalEntity>)
    @Insert protected abstract suspend fun insertCards(cards: List<CardEntity>)
    @Insert protected abstract suspend fun insertVersions(versions: List<VersionEntity>)
    @Insert protected abstract suspend fun insertIllustrators(illustrators: List<IllustratorEntity>)
    @Insert protected abstract suspend fun insertCardIllustrators(cardIllustrators: List<CardIllustratorEntity>)
    @Upsert protected abstract suspend fun upsertMeta(meta: CatalogueMetaEntity)
}
