package com.pixel.pokecollect.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv
import kotlin.test.AfterTest

/** Runs [AppDatabaseMigrationTest] in the iOS simulator, with the schemas read from the repo. */
@OptIn(ExperimentalForeignApi::class)
class AppDatabaseMigrationIosTest : AppDatabaseMigrationTest() {

    private val path = freshDatabasePath("migration-test.db")

    override val helper = MigrationTestHelper(
        // Set for the simulator test task in shared/build.gradle.kts.
        schemaDirectoryPath = requireNotNull(getenv("ROOM_SCHEMA_DIR")?.toKString()) { "ROOM_SCHEMA_DIR isn't set" },
        fileName = path,
        driver = BundledSQLiteDriver(),
        databaseClass = AppDatabase::class,
        databaseFactory = { AppDatabaseConstructor.initialize() },
    )

    override fun openAppDatabase(): AppDatabase = buildDatabase(Room.databaseBuilder<AppDatabase>(name = path))

    @AfterTest
    fun closeAndDelete() {
        helper.finished()
        deleteDatabaseFiles(path)
    }
}
