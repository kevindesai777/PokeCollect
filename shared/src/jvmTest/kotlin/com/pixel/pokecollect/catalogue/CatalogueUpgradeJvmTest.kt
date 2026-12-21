package com.pixel.pokecollect.catalogue

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pixel.pokecollect.data.deleteDatabaseFiles
import com.pixel.pokecollect.data.freshDatabasePath
import kotlin.io.path.Path
import kotlin.test.AfterTest
import org.junit.Rule

/** Runs [CatalogueUpgradeTest] on the JVM, with the schemas read from the repo (Gradle runs tests in shared/). */
class CatalogueUpgradeJvmTest : CatalogueUpgradeTest() {
    private val path = freshDatabasePath("catalogue-upgrade-test.db")

    // A JUnit rule here, as on the phone: it closes what it opened when the test ends.
    @get:Rule
    override val helper = MigrationTestHelper(
        Path("schemas"),
        Path(path),
        BundledSQLiteDriver(),
        CatalogueDatabase::class,
        { CatalogueDatabaseConstructor.initialize() },
    )

    override fun openCatalogueDatabase(): CatalogueDatabase =
        buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(name = path))

    @AfterTest
    fun delete() = deleteDatabaseFiles(path)
}
