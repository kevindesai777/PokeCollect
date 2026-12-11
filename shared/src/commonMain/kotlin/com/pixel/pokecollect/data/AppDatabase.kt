package com.pixel.pokecollect.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/**
 * The person's own data (pokecollect.db): the Dex Challenge's ticks (`collection`), the challenges
 * and the set ticks, plus the species list the Dex Challenge joins to. The card catalogue is another
 * file ([com.pixel.pokecollect.catalogue.CatalogueDatabase]).
 *
 * The app is live, so this file is never wiped: every schema change is a new version with a
 * migration in [AppDatabaseMigrations], tested against the schemas exported to shared/schemas/.
 */
@Database(
    entities = [
        PokemonEntity::class, CollectionEntity::class, DatasetMetaEntity::class,
        ChallengeEntity::class, SetTickEntity::class,
    ],
    version = 3,
)
@TypeConverters(ChallengeConverters::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pokemonDao(): PokemonDao
    abstract fun challengeDao(): ChallengeDao
}

@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

const val DATABASE_NAME = "pokecollect.db"

fun buildDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(*AppDatabaseMigrations.all)
        .build()
