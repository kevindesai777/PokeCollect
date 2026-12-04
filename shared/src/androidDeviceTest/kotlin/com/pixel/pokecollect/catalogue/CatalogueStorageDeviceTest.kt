package com.pixel.pokecollect.catalogue

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry

/** On the phone, this one's printed load time is the number to record (logcat, tag System.out). */
class CatalogueStorageDeviceTest : CatalogueStorageTest() {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    override fun openCatalogueDatabase(): CatalogueDatabase {
        context.deleteDatabase(NAME)
        return buildCatalogueDatabase(Room.databaseBuilder<CatalogueDatabase>(context, context.getDatabasePath(NAME).absolutePath))
    }

    private companion object {
        const val NAME = "catalogue-test.db"
    }
}
