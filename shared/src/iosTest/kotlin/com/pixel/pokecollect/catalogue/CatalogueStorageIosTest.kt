package com.pixel.pokecollect.catalogue

import androidx.room.Room
import com.pixel.pokecollect.data.deleteDatabaseFiles
import com.pixel.pokecollect.data.freshDatabasePath
import kotlin.test.AfterTest

class CatalogueStorageIosTest : CatalogueStorageTest() {

    private val path = freshDatabasePath("catalogue-test.db")

    override fun openCatalogueDatabase(): CatalogueDatabase =
        buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(name = path))

    @AfterTest
    fun delete() = deleteDatabaseFiles(path)
}
