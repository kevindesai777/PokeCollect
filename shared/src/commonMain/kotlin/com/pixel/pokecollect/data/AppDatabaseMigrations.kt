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

    /**
     * 3 → 4: illustrator challenges. Adds `challenge.illustratorId`, null for every row, and its unique index
     * (one challenge per illustrator; nulls never clash, as with `setId`). No row is rewritten, and `set_tick`
     * isn't touched: an illustrator challenge's ticks are rows there like a set's.
     *
     * The index is Room's own statement, from shared/schemas/…AppDatabase/4.json.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `challenge` ADD COLUMN `illustratorId` TEXT")
            connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_challenge_illustratorId` ON `challenge` (`illustratorId`)")
        }
    }

    /**
     * 4 → 5: sets in other languages. Adds `challenge.language`, English for every row, and makes the unique index on
     * the set one on the set and its language: a set can be tracked once in each. No row is rewritten, and `set_tick`
     * isn't touched.
     *
     * The index is Room's own statement, from shared/schemas/…AppDatabase/5.json.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `challenge` ADD COLUMN `language` TEXT NOT NULL DEFAULT 'en'")
            connection.execSQL("DROP INDEX IF EXISTS `index_challenge_setId`")
            connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_challenge_setId_language` ON `challenge` (`setId`, `language`)")
        }
    }

    val all: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}
