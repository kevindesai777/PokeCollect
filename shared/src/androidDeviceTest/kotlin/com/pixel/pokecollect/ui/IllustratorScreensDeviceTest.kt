package com.pixel.pokecollect.ui

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.catalogue.buildCatalogueDatabase
import com.pixel.pokecollect.data.AppDatabase
import com.pixel.pokecollect.data.buildDatabase

class IllustratorScreensDeviceTest : IllustratorScreensTest() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    override fun openAppDatabase(): AppDatabase = buildDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>(context))
    override fun openCatalogueDatabase(): CatalogueDatabase = buildCatalogueDatabase(Room.inMemoryDatabaseBuilder<CatalogueDatabase>(context))
}
