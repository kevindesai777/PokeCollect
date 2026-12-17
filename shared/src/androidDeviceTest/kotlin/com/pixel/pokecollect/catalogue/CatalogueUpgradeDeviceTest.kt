package com.pixel.pokecollect.catalogue

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule

/** Runs [CatalogueUpgradeTest] on the phone, with the schemas the Room Gradle plugin copies into the test's assets. */
class CatalogueUpgradeDeviceTest : CatalogueUpgradeTest() {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = instrumentation.targetContext.getDatabasePath("catalogue-upgrade-test.db")
        .also { it.parentFile?.mkdirs(); instrumentation.targetContext.deleteDatabase(it.name) }

    @get:Rule
    override val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), CatalogueDatabase::class)

    override fun openCatalogueDatabase(): CatalogueDatabase =
        buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(instrumentation.targetContext, file.absolutePath))
}
