package com.pixel.pokecollect.catalogue

import androidx.room.Room
import com.pixel.pokecollect.data.deleteDatabaseFiles
import com.pixel.pokecollect.data.freshDatabasePath
import java.io.File
import kotlin.test.AfterTest

class CatalogueStorageJvmTest : CatalogueStorageTest() {
    private val path = freshDatabasePath("catalogue-test.db")

    override fun openCatalogueDatabase(): CatalogueDatabase =
        buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(name = path))

    override fun walBytes(): Long = File("$path-wal").length()

    @AfterTest
    fun delete() = deleteDatabaseFiles(path)
}
