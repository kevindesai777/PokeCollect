package com.pixel.pokecollect.catalogue

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/**
 * The card catalogue (catalogue.db): eras, sets, cards and versions, loaded from the bundled
 * files/catalogue/. Reference data only, in its own file so that nothing done to it can touch a tick
 * (those are in [com.pixel.pokecollect.data.AppDatabase]).
 *
 * Never migrated: a schema change drops every table and the loader fills them again. It lives
 * outside backups (Android's no-backup folder, iOS's Application Support marked excluded): the app
 * can rebuild it from the files it ships with.
 */
@Database(
    entities = [
        EraEntity::class, CardSetEntity::class, SetTotalEntity::class, CardEntity::class, VersionEntity::class,
        IllustratorEntity::class, CardIllustratorEntity::class, SetNameEntity::class, CardNameEntity::class,
        CatalogueMetaEntity::class,
    ],
    version = 5,
)
@TypeConverters(CatalogueConverters::class)
@ConstructedBy(CatalogueDatabaseConstructor::class)
abstract class CatalogueDatabase : RoomDatabase() {
    abstract fun catalogueDao(): CatalogueDao
}

@Suppress("KotlinNoActualForExpect")
expect object CatalogueDatabaseConstructor : RoomDatabaseConstructor<CatalogueDatabase> {
    override fun initialize(): CatalogueDatabase
}

const val CATALOGUE_DATABASE_NAME = "catalogue.db"

fun buildCatalogueDatabase(builder: RoomDatabase.Builder<CatalogueDatabase>): CatalogueDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
