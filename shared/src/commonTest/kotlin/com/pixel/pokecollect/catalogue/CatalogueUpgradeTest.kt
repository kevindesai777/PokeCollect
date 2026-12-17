package com.pixel.pokecollect.catalogue

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.execSQL
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.rarityGroups
import com.pixel.pokecollect.data.setProgress
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An update over the catalogue.db the last release left behind. 1.6 (8) has schema 2; a version's rarity group
 * made it 3 ("Set includes", 2026-12-16). The file is never migrated: Room drops its tables and the loader fills
 * them again, on every phone that updates.
 *
 * Room's MigrationTestHelper builds the old file from shared/schemas/…CatalogueDatabase/2.json, so this runs on
 * the phone and in the iOS simulator, like AppDatabaseMigrationTest.
 */
abstract class CatalogueUpgradeTest {

    /** Over a fresh, empty database file. Public: the phone's subclass makes it a JUnit rule. */
    abstract val helper: MigrationTestHelper

    /** The app's catalogue database on the same file, built the way the app builds it. */
    protected abstract fun openCatalogueDatabase(): CatalogueDatabase

    private val files = CatalogueSource { catalogueFileText(it) }
    private val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))

    @Test
    fun theLastReleasesCatalogueFileIsReplacedAndLoadsAgain() = runTest {
        helper.createDatabase(2).use { old ->
            old.execSQL("INSERT INTO catalogue_meta (`key`, `value`) VALUES ('version', 'tcgdex-f4c5c75.21')")
            old.execSQL(
                "INSERT INTO version (`id`, `cardId`, `setId`, `kind`, `position`) " +
                    "VALUES ('sv08.5-001:normal', 'sv08.5-001', 'sv08.5', 'normal', 0)",
            )
        }

        val db = openCatalogueDatabase()
        try {
            val dao = db.catalogueDao()
            assertEquals(null, dao.version(), "the old tables were dropped, so the loader loads")
            assertEquals(0, dao.versionCount())

            val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)
            val prismatic = repository.versions("sv08.5")
            assertEquals(index.version, dao.version())
            assertEquals(index.sets.sumOf { it.masterCount }, dao.versionCount())
            assertEquals(447, setProgress(prismatic, emptySet(), ChallengeLevel.Master, emptySet()).total, "counts as it did")
            assertTrue(rarityGroups(prismatic).isNotEmpty(), "and its versions carry their rarity groups")
            assertEquals(index.illustrators.size, repository.illustrators().size, "and the illustrators are there")
            assertTrue("hgss2-90" in repository.illustratorCards("sachiko-eba").map { it.id }, "and their cards (a 2010 LEGEND half)")
        } finally {
            db.close()
        }
    }
}
