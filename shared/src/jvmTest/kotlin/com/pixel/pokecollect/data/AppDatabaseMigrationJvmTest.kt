package com.pixel.pokecollect.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.io.path.Path
import kotlin.test.AfterTest
import org.junit.Rule

/** Runs [AppDatabaseMigrationTest] on the JVM, with the schemas read from the repo (Gradle runs tests in shared/). */
class AppDatabaseMigrationJvmTest : AppDatabaseMigrationTest() {
    private val path = freshDatabasePath("migration-test.db")

    // A JUnit rule here, as on the phone: it closes what it opened when the test ends.
    @get:Rule
    override val helper = MigrationTestHelper(
        Path("schemas"),
        Path(path),
        BundledSQLiteDriver(),
        AppDatabase::class,
        { AppDatabaseConstructor.initialize() },
    )

    override fun openAppDatabase(): AppDatabase = buildDatabase(Room.databaseBuilder<AppDatabase>(name = path))

    @AfterTest
    fun delete() = deleteDatabaseFiles(path)
}
