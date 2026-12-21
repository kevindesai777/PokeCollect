package com.pixel.pokecollect.screens

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.catalogue.buildCatalogueDatabase
import com.pixel.pokecollect.data.AppDatabase
import com.pixel.pokecollect.data.buildDatabase

actual fun openTestDatabases(): Pair<AppDatabase, CatalogueDatabase> {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    return buildDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>(context)) to
        buildCatalogueDatabase(Room.inMemoryDatabaseBuilder<CatalogueDatabase>(context))
}
