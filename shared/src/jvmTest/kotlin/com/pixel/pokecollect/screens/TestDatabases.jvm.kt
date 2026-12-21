package com.pixel.pokecollect.screens

import androidx.room.Room
import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.catalogue.buildCatalogueDatabase
import com.pixel.pokecollect.data.AppDatabase
import com.pixel.pokecollect.data.buildDatabase

actual fun openTestDatabases(): Pair<AppDatabase, CatalogueDatabase> =
    buildDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>()) to
        buildCatalogueDatabase(Room.inMemoryDatabaseBuilder<CatalogueDatabase>())
