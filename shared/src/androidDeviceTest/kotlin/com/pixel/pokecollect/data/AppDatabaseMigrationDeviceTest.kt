package com.pixel.pokecollect.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule

/**
 * Runs [AppDatabaseMigrationTest] on the phone. The Room Gradle plugin copies shared/schemas/ into
 * this test's assets, where Android's helper reads them.
 */
class AppDatabaseMigrationDeviceTest : AppDatabaseMigrationTest() {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = instrumentation.targetContext.getDatabasePath("migration-test.db")
        .also { it.parentFile?.mkdirs(); instrumentation.targetContext.deleteDatabase(it.name) }

    @get:Rule
    override val helper = MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), AppDatabase::class)

    override fun openAppDatabase(): AppDatabase =
        buildDatabase(Room.databaseBuilder<AppDatabase>(instrumentation.targetContext, file.absolutePath))
}
