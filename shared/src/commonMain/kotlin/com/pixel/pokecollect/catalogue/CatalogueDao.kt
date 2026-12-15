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
    ) {
        clearMeta()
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
    @Query("DELETE FROM version") protected abstract suspend fun clearVersions()
    @Query("DELETE FROM card") protected abstract suspend fun clearCards()
    @Query("DELETE FROM set_total") protected abstract suspend fun clearTotals()
    @Query("DELETE FROM card_set") protected abstract suspend fun clearSets()
    @Query("DELETE FROM era") protected abstract suspend fun clearEras()

    @Insert protected abstract suspend fun insertEras(eras: List<EraEntity>)
    @Insert protected abstract suspend fun insertSets(sets: List<CardSetEntity>)
    @Insert protected abstract suspend fun insertTotals(totals: List<SetTotalEntity>)
    @Insert protected abstract suspend fun insertCards(cards: List<CardEntity>)
    @Insert protected abstract suspend fun insertVersions(versions: List<VersionEntity>)
    @Upsert protected abstract suspend fun upsertMeta(meta: CatalogueMetaEntity)
}
