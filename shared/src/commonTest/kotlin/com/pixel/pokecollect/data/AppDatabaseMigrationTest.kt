package com.pixel.pokecollect.data

import androidx.room.testing.MigrationTestHelper
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Clock

/**
 * pokecollect.db 1 → 2, the app's first migration on people's phones (1.2 has version 1), 2 → 3
 * (remove from home), 3 → 4 (illustrator challenges) and 4 → 5 (sets in other languages).
 *
 * Room's MigrationTestHelper builds version 1 from shared/schemas/…AppDatabase/1.json. Android's
 * helper needs Instrumentation, so this runs on the phone (AppDatabaseMigrationDeviceTest) and in
 * the iOS simulator (AppDatabaseMigrationIosTest), not on the JVM.
 */
abstract class AppDatabaseMigrationTest {

    /** Over a fresh, empty database file for each test. Public: the phone's subclass makes it a JUnit rule. */
    abstract val helper: MigrationTestHelper

    /** The app's own database on the same file, built the way the app builds it (with its migrations). */
    protected abstract fun openAppDatabase(): AppDatabase

    @Test
    fun aTickedPokemonGetsTheDexChallenge() {
        val before = Clock.System.now().toEpochMilliseconds()
        helper.createDatabase(1).use { it.seedVersion1(caught = listOf(4, 25, 133), unticked = listOf(1)) }

        helper.runMigrationsAndValidate(2, listOf(AppDatabaseMigrations.MIGRATION_1_2)).use { db ->
            val rows = db.rows("SELECT kind, setId, level, switchedOff, createdAt FROM challenge")
            assertEquals(1, rows.size)
            val (kind, setId, level, switchedOff, createdAt) = rows.single()
            assertEquals(listOf<String?>("dex", null, null, ""), listOf(kind, setId, level, switchedOff))
            // Whole seconds: strftime('%s') has no milliseconds.
            assertTrue(createdAt!!.toLong() in (before / 1000 * 1000)..Clock.System.now().toEpochMilliseconds())
            assertEquals(0, db.rows("SELECT * FROM set_tick").size)
        }
    }

    @Test
    fun nothingTickedGetsNoChallenge() {
        // Someone who ticked and unticked again: rows with caught = 0, which count as nothing.
        helper.createDatabase(1).use { it.seedVersion1(caught = emptyList(), unticked = listOf(1, 25)) }

        helper.runMigrationsAndValidate(2, listOf(AppDatabaseMigrations.MIGRATION_1_2)).use { db ->
            assertEquals(0, db.rows("SELECT * FROM challenge").size)
        }
    }

    @Test
    fun aNeverUsedDatabaseGetsNoChallenge() {
        helper.createDatabase(1).close()

        helper.runMigrationsAndValidate(2, listOf(AppDatabaseMigrations.MIGRATION_1_2)).use { db ->
            assertEquals(0, db.rows("SELECT * FROM challenge").size)
        }
    }

    @Test
    fun theDexChallengesTablesAreUnchanged() {
        val before = helper.createDatabase(1).use { db ->
            db.seedVersion1(caught = listOf(4, 25, 133), unticked = listOf(1, 7))
            dexTables.associateWith { db.rows("SELECT * FROM $it ORDER BY 1") }
        }

        helper.runMigrationsAndValidate(2, listOf(AppDatabaseMigrations.MIGRATION_1_2)).use { db ->
            for (table in dexTables) {
                assertEquals(before.getValue(table), db.rows("SELECT * FROM $table ORDER BY 1"), table)
            }
        }
    }

    /** What a 1.2 user sees after the update: the app's own Room upgrade, then its own query. */
    @Test
    fun theDexListIsTheSameAfterTheAppUpgrades() = runTest {
        helper.createDatabase(1).use { it.seedVersion1(caught = listOf(4, 25, 133), unticked = listOf(1)) }

        val db = openAppDatabase()
        try {
            val list = db.pokemonDao().observeAll().first()
            assertEquals(SPECIES, list.size)
            assertEquals(listOf(4, 25, 133), list.filter { it.caught }.map { it.pokemon.id })
            assertEquals(1, db.count("SELECT COUNT(*) FROM challenge WHERE kind = 'dex'"))
        } finally {
            db.close()
        }
    }

    @Test
    fun setTicksGoWithTheirChallenge() = runTest {
        helper.createDatabase(1).close()

        val db = openAppDatabase()
        try {
            db.exec("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (7, 'set', 'me03', 'master', '', 0)")
            db.exec("INSERT INTO set_tick VALUES (7, 'me03-006:holo', 'holo'), (7, 'me03-019:reverse', 'reverse')")
            assertEquals(2, db.count("SELECT COUNT(*) FROM set_tick"))

            // One challenge per set.
            assertFailsWith<Exception> {
                db.exec("INSERT INTO challenge (kind, setId, level, switchedOff, createdAt) VALUES ('set', 'me03', 'set', '', 0)")
            }

            db.exec("DELETE FROM challenge WHERE id = 7")
            assertEquals(0, db.count("SELECT COUNT(*) FROM set_tick"))
        } finally {
            db.close()
        }
    }

    /** 2 → 3 (remove from home): every challenge stays on home, with its ticks. */
    @Test
    fun everyChallengeStaysOnHomeAfter2To3() {
        helper.createDatabase(2).use { db ->
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (1, 'dex', NULL, NULL, '', 5)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (2, 'set', 'me03', 'master', 'reverse-masterball', 6)")
            db.execSQL("INSERT INTO set_tick VALUES (2, 'me03-006:holo', 'holo'), (2, 'me03-019:reverse', 'reverse')")
        }

        helper.runMigrationsAndValidate(3, listOf(AppDatabaseMigrations.MIGRATION_2_3)).use { db ->
            assertEquals(
                listOf(
                    listOf("1", "dex", null, null, "", "5", null),
                    listOf("2", "set", "me03", "master", "reverse-masterball", "6", null),
                ),
                db.rows("SELECT id, kind, setId, level, switchedOff, createdAt, removedFromHomeAt FROM challenge ORDER BY id"),
            )
            assertEquals(2, db.rows("SELECT * FROM set_tick").size)
        }
    }

    /**
     * 3 → 4 (illustrator challenges): what 1.5 and 1.6 left behind is the same afterwards, row for row. The Dex
     * Challenge, a Master set with switches, a Set-level set, a set removed from home, and their ticks.
     */
    @Test
    fun everyChallengeAndTickIsTheSameAfter3To4() {
        val challenges = "SELECT id, kind, setId, level, switchedOff, createdAt, removedFromHomeAt FROM challenge ORDER BY id"
        val ticks = "SELECT challengeId, versionId, kind FROM set_tick ORDER BY challengeId, versionId"
        val collection = "SELECT pokemonId, caught FROM collection ORDER BY pokemonId"
        val before = helper.createDatabase(3).use { db ->
            db.seedVersion1(caught = listOf(4, 25), unticked = listOf(133))
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (1, 'dex', NULL, NULL, '', 5)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (2, 'set', 'sv08.5', 'master', 'rarity:secret,reverse-masterball,sv08.5-sub', 6)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (3, 'set', 'hgss2', 'set', '', 7)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt, removedFromHomeAt) VALUES (5, 'set', 'me03', 'master', '1st-edition', 8, 9)")
            db.execSQL(
                "INSERT INTO set_tick VALUES (2, 'sv08.5-001:reverse', 'reverse'), (2, 'sv08.5-001:reverse-masterball', 'reverse-masterball'), " +
                    "(3, 'hgss2-90:holo', 'holo'), (5, 'me03-006:holo', 'holo'), (5, 'me03-gone:holo', 'holo')",
            )
            Triple(db.rows(challenges), db.rows(ticks), db.rows(collection))
        }
        assertEquals(4, before.first.size)
        assertEquals(5, before.second.size)

        helper.runMigrationsAndValidate(4, listOf(AppDatabaseMigrations.MIGRATION_3_4)).use { db ->
            assertEquals(before.first, db.rows(challenges))
            assertEquals(before.second, db.rows(ticks))
            assertEquals(before.third, db.rows(collection))
            assertEquals(listOf(listOf<String?>(null)), db.rows("SELECT DISTINCT illustratorId FROM challenge"), "nobody tracks an illustrator yet")
            // The next challenge gets the next ID, as before: the table wasn't rebuilt.
            db.execSQL("INSERT INTO challenge (kind, setId, level, switchedOff, createdAt) VALUES ('set', 'swsh8', 'set', '', 10)")
            assertEquals(listOf(listOf<String?>("6")), db.rows("SELECT id FROM challenge WHERE setId = 'swsh8'"))
        }
    }

    /** After 3 → 4, through the app's own database: one challenge per illustrator, and the old rule for sets holds. */
    @Test
    fun oneChallengePerIllustratorAndStillOnePerSet() = runTest {
        helper.createDatabase(3).use { db ->
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (1, 'dex', NULL, NULL, '', 5)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (2, 'set', 'hgss2', 'master', '', 6)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (3, 'set', 'me03', 'set', '', 7)")
            db.execSQL("INSERT INTO set_tick VALUES (2, 'hgss2-90:holo', 'holo')")
        }

        val db = openAppDatabase()
        try {
            // Several rows without an illustrator are there already (the three above), and several without a set follow.
            db.exec("INSERT INTO challenge (kind, level, switchedOff, createdAt, illustratorId) VALUES ('illustrator', 'master', '', 8, 'shinji-higuchi')")
            db.exec("INSERT INTO challenge (kind, level, switchedOff, createdAt, illustratorId) VALUES ('illustrator', 'set', '', 9, 'sachiko-eba')")
            assertEquals(5, db.count("SELECT COUNT(*) FROM challenge"))
            assertFailsWith<Exception> {
                db.exec("INSERT INTO challenge (kind, level, switchedOff, createdAt, illustratorId) VALUES ('illustrator', 'set', '', 10, 'sachiko-eba')")
            }
            assertFailsWith<Exception> {
                db.exec("INSERT INTO challenge (kind, setId, level, switchedOff, createdAt) VALUES ('set', 'hgss2', 'set', '', 10)")
            }
            assertEquals(5, db.count("SELECT COUNT(*) FROM challenge"))

            // The app reads the old rows as it did, and the set's tick is where it was.
            val dao = db.challengeDao()
            assertEquals(ChallengeEntity(2, ChallengeKind.Set, "hgss2", ChallengeLevel.Master, emptySet(), 6), dao.forSet("hgss2"))
            assertEquals(ChallengeKind.Dex, dao.dex()?.kind)
            assertEquals(listOf("hgss2-90:holo"), dao.observeTickedVersions(2).first())
            assertEquals("sachiko-eba", dao.forIllustrator("sachiko-eba")?.illustratorId)
            // An illustrator's ticks go with their challenge, like a set's.
            val eba = dao.forIllustrator("sachiko-eba")!!.id
            db.exec("INSERT INTO set_tick VALUES ($eba, 'hgss2-90:holo', 'holo')")
            db.exec("DELETE FROM challenge WHERE id = $eba")
            assertEquals(listOf("hgss2-90:holo"), dao.observeTickedVersions(2).first(), "the set's own tick of the same card stays")
            assertEquals(1, db.count("SELECT COUNT(*) FROM set_tick"))
        } finally {
            db.close()
        }
    }

    /** 1.3's and 1.4's database (version 2) straight to today's, 2 → 3 → 4 → 5 in one go: its challenges and ticks as they were. */
    @Test
    fun version2MigratesAllTheWay() {
        val challenges = "SELECT id, kind, setId, level, switchedOff, createdAt FROM challenge ORDER BY id"
        val ticks = "SELECT challengeId, versionId, kind FROM set_tick ORDER BY challengeId, versionId"
        val before = helper.createDatabase(2).use { db ->
            db.seedVersion1(caught = listOf(25), unticked = emptyList())
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (1, 'dex', NULL, NULL, '', 5)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (2, 'set', 'me03', 'master', 'reverse-masterball', 6)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (4, 'set', 'sm12', 'set', '', 7)")
            db.execSQL("INSERT INTO set_tick VALUES (2, 'me03-006:holo', 'holo'), (2, 'me03-019:reverse', 'reverse'), (4, 'sm12-189:normal', 'normal')")
            db.rows(challenges) to db.rows(ticks)
        }

        helper.runMigrationsAndValidate(5, AppDatabaseMigrations.all.toList()).use { db ->
            assertEquals(before.first, db.rows(challenges))
            assertEquals(before.second, db.rows(ticks))
            assertEquals(
                listOf(listOf<String?>(null, null)),
                db.rows("SELECT DISTINCT removedFromHomeAt, illustratorId FROM challenge"),
                "everything still on home, nobody tracking an illustrator",
            )
            assertEquals(listOf(listOf<String?>("25", "1")), db.rows("SELECT pokemonId, caught FROM collection"))
        }
    }

    /** 1.2's database straight to today's: 1 → 2 → 3 → 4 → 5. */
    @Test
    fun version1MigratesAllTheWay() {
        helper.createDatabase(1).use { it.seedVersion1(caught = listOf(25), unticked = emptyList()) }

        helper.runMigrationsAndValidate(5, AppDatabaseMigrations.all.toList()).use { db ->
            assertEquals(listOf(listOf<String?>("dex", null, null)), db.rows("SELECT kind, removedFromHomeAt, illustratorId FROM challenge"))
            assertEquals(listOf(listOf<String?>("25", "1")), db.rows("SELECT pokemonId, caught FROM collection"))
        }
    }

    /** 4 → 5 (sets in other languages): every challenge is the English one it was, row for row, and keeps its ticks. */
    @Test
    fun everyChallengeIsInEnglishAfter4To5() {
        val challenges = "SELECT id, kind, setId, level, switchedOff, createdAt, removedFromHomeAt, illustratorId FROM challenge ORDER BY id"
        val ticks = "SELECT challengeId, versionId, kind FROM set_tick ORDER BY challengeId, versionId"
        val before = helper.createDatabase(4).use { db ->
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt) VALUES (1, 'dex', NULL, NULL, '', 5)")
            db.execSQL("INSERT INTO challenge (id, kind, setId, level, switchedOff, createdAt, removedFromHomeAt) VALUES (2, 'set', 'me03', 'master', 'reverse-masterball', 6, 9)")
            db.execSQL("INSERT INTO challenge (id, kind, level, switchedOff, createdAt, illustratorId) VALUES (3, 'illustrator', 'set', '', 7, 'yuka-morii')")
            db.execSQL("INSERT INTO set_tick VALUES (2, 'me03-006:holo', 'holo'), (3, 'me03-006:holo', 'holo')")
            db.rows(challenges) to db.rows(ticks)
        }

        helper.runMigrationsAndValidate(5, listOf(AppDatabaseMigrations.MIGRATION_4_5)).use { db ->
            assertEquals(before.first, db.rows(challenges))
            assertEquals(before.second, db.rows(ticks))
            assertEquals(listOf(listOf<String?>("en")), db.rows("SELECT DISTINCT language FROM challenge"))
            // The same set in French is another challenge; a second English one is still refused.
            db.execSQL("INSERT INTO challenge (kind, setId, level, switchedOff, createdAt, language) VALUES ('set', 'me03', 'set', '', 10, 'fr')")
            assertFailsWith<Exception> {
                db.execSQL("INSERT INTO challenge (kind, setId, level, switchedOff, createdAt) VALUES ('set', 'me03', 'set', '', 11)")
            }
        }
    }

    private companion object {
        const val SPECIES = 151
        val dexTables = listOf("pokemon", "collection", "dataset_meta")
    }

    /** The shape 1.0 to 1.2 left behind: the species list, its version, and a row per Pokémon ever ticked. */
    private fun SQLiteConnection.seedVersion1(caught: List<Int>, unticked: List<Int>) {
        for (id in 1..SPECIES) {
            execSQL(
                "INSERT INTO pokemon (id, name, slug, generation, type1, type2, imageUrl) " +
                    "VALUES ($id, 'Species $id', 'species-$id', 1, 'normal', ${if (id % 2 == 0) "'flying'" else "NULL"}, " +
                    "'https://example.invalid/$id.png')",
            )
        }
        execSQL("INSERT INTO dataset_meta (`key`, value) VALUES ('version', 'pokeapi-89289e3')")
        for (id in caught) execSQL("INSERT INTO collection (pokemonId, caught) VALUES ($id, 1)")
        for (id in unticked) execSQL("INSERT INTO collection (pokemonId, caught) VALUES ($id, 0)")
    }

    private fun SQLiteConnection.rows(sql: String): List<List<String?>> = prepare(sql).use { statement ->
        buildList {
            while (statement.step()) {
                add((0 until statement.getColumnCount()).map { if (statement.isNull(it)) null else statement.getText(it) })
            }
        }
    }

    private suspend fun AppDatabase.exec(sql: String) = useWriterConnection { connection ->
        connection.usePrepared(sql) { it.step() }
    }

    private suspend fun AppDatabase.count(sql: String): Int = useWriterConnection { connection ->
        connection.usePrepared(sql) { it.step(); it.getLong(0).toInt() }
    }
}
