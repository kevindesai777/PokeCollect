package com.pixel.pokecollect.catalogue

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The app reads the catalogue through Compose resources, not the repo folder the other tests use. */
class BundledCatalogueIosTest {

    @Test
    fun theAppsResourcesHoldTheCatalogue() = runTest {
        val index = CatalogueFiles.parseIndex(BundledCatalogue.read("index.json"))
        assertEquals(CatalogueFiles.parseIndex(catalogueFileText("index.json")).version, index.version)
        val prismatic = index.sets.first { it.id == "sv08.5" }
        assertEquals(180, CatalogueFiles.parseSet(prismatic, BundledCatalogue.read("sv08.5.json")).size)
    }
}
