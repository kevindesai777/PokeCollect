package com.pixel.pokecollect.catalogue

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pixel.pokecollect.data.deleteDatabaseFiles
import com.pixel.pokecollect.data.freshDatabasePath
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv
import kotlin.test.AfterTest

/** Runs [CatalogueUpgradeTest] in the iOS simulator, with the schemas read from the repo. */
@OptIn(ExperimentalForeignApi::class)
class CatalogueUpgradeIosTest : CatalogueUpgradeTest() {

    private val path = freshDatabasePath("catalogue-upgrade-test.db")

    override val helper = MigrationTestHelper(
        // Set for the simulator test task in shared/build.gradle.kts.
        schemaDirectoryPath = requireNotNull(getenv("ROOM_SCHEMA_DIR")?.toKString()) { "ROOM_SCHEMA_DIR isn't set" },
        fileName = path,
        driver = BundledSQLiteDriver(),
        databaseClass = CatalogueDatabase::class,
        databaseFactory = { CatalogueDatabaseConstructor.initialize() },
    )

    override fun openCatalogueDatabase(): CatalogueDatabase =
        buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(name = path))

    @AfterTest
    fun closeAndDelete() {
        helper.finished()
        deleteDatabaseFiles(path)
    }
}
