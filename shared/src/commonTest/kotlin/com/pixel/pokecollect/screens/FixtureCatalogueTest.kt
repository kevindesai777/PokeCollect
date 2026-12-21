package com.pixel.pokecollect.screens

import com.pixel.pokecollect.catalogue.CatalogueFiles
import com.pixel.pokecollect.catalogue.SetKind
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The test fixture still parses as the app reads it, and still has what the screens' tests need. */
class FixtureCatalogueTest {

    @Test
    fun itParsesAndHasWhatTheScreensNeed() = runTest {
        val index = CatalogueFiles.parseIndex(FixtureCatalogue.read("index.json"))
        assertEquals(FixtureCatalogue.VERSION, index.version)
        val cards = index.sets.associate { it.id to CatalogueFiles.parseSet(it, FixtureCatalogue.read("${it.id}.json")) }
        val all = cards.values.flatten()
        val kinds = all.flatMap { it.versions }.map { it.kind }.toSet()

        assertTrue(index.sets.any { it.kind == SetKind.Subset && it.parentSetId == FixtureCatalogue.EXPEDITION }, "a subset")
        assertTrue(index.sets.any { it.kind == SetKind.Promo }, "a promo set")
        assertTrue(index.sets.any { it.kind == SetKind.McDonalds }, "a McDonald's set")
        assertTrue(kinds.containsAll(listOf("normal", "holo", "reverse", "1st-edition", "shadowless", "holo-cosmos")), "kinds: $kinds")
        assertTrue(all.any { card -> card.versions.map { it.kind } == listOf("reverse") }, "a card whose only print is a reverse")
        assertTrue(all.any { it.rarity == null }, "a card printed without a rarity")
        assertTrue(all.mapNotNull { it.versions.first().rarityGroup }.toSet().containsAll(listOf("double-rare", "illustration", "secret", "holo")), "rarity groups")
        assertTrue(all.any { it.illustratorIds.size == 2 }, "a card credited to two illustrators")
        assertTrue(all.any { it.category.code == "trainer" }, "a Trainer")
        assertEquals(3, index.illustrators.size)
    }
}
