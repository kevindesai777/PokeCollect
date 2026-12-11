package com.pixel.pokecollect.data

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Every change to pokecollect.db since version 1 (the schema 1.0 to 1.2 shipped with). Hand-written
 * and tested (AppDatabaseMigrationTest), never auto-generated, never destructive.
 */
object AppDatabaseMigrations {

    /**
     * 1 → 2: set challenges. Adds `challenge` and `set_tick`, and a Dex Challenge row for people who
     * have ticked at least one Pokémon, so they open on the list they know. Someone with nothing
     * ticked gets the first question instead, like a new install. `pokemon`, `collection` and
     * `dataset_meta` aren't touched.
     *
     * The CREATE statements are Room's own, from shared/schemas/…AppDatabase/2.json.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `challenge` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`kind` TEXT NOT NULL, `setId` TEXT, `level` TEXT, `switchedOff` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)",
            )
            connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_challenge_setId` ON `challenge` (`setId`)")
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `set_tick` (`challengeId` INTEGER NOT NULL, `versionId` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, PRIMARY KEY(`challengeId`, `versionId`), " +
                    "FOREIGN KEY(`challengeId`) REFERENCES `challenge`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL(
                "INSERT INTO `challenge` (`kind`, `setId`, `level`, `switchedOff`, `createdAt`) " +
                    "SELECT 'dex', NULL, NULL, '', CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
                    "WHERE EXISTS (SELECT 1 FROM `collection` WHERE `caught` = 1)",
            )
        }
    }

    /**
     * 2 → 3: remove from home. Adds `challenge.removedFromHomeAt`, null for every row: everything
     * tracked stays on home. Nothing else changes.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `challenge` ADD COLUMN `removedFromHomeAt` INTEGER")
        }
    }

    val all: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
