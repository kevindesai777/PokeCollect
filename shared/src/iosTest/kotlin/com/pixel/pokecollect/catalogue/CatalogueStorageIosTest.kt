package com.pixel.pokecollect.catalogue

import androidx.room.Room
import com.pixel.pokecollect.data.deleteDatabaseFiles
import com.pixel.pokecollect.data.freshDatabasePath
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import kotlin.test.AfterTest

class CatalogueStorageIosTest : CatalogueStorageTest() {

    private val path = freshDatabasePath("catalogue-test.db")

    override fun openCatalogueDatabase(): CatalogueDatabase =
        buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(name = path))

    @OptIn(ExperimentalForeignApi::class)
    override fun walBytes(): Long =
        (NSFileManager.defaultManager.attributesOfItemAtPath("$path-wal", error = null)?.get(NSFileSize) as? NSNumber)
            ?.longLongValue ?: 0L

    @AfterTest
    fun delete() = deleteDatabaseFiles(path)
}
