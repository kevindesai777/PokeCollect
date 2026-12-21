package com.pixel.pokecollect.screens

import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.data.AppDatabase

/** Fresh in-memory databases for one screen test: the person's and the catalogue's. */
expect fun openTestDatabases(): Pair<AppDatabase, CatalogueDatabase>
