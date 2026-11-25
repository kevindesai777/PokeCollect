package com.pixel.pokecollect.catalogue

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bundled catalogue reads, and agrees with itself. */
class CatalogueFilesTest {

    private val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))

    @Test
    fun everySetFileReadsAndMatchesTheIndex() {
        // parseSet checks each file's cards and versions against its line in the index.
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        val versions = cards.flatMap { it.versions }

        assertEquals(index.sets.sumOf { it.cardCount }, cards.size)
        assertEquals(cards.size, cards.map { it.id }.toSet().size, "card IDs are unique")
        assertEquals(versions.size, versions.map { it.id }.toSet().size, "version IDs are unique")
        for (set in index.sets) {
            val kinds = versions.filter { it.setId == set.id }.groupingBy { it.kind }.eachCount()
            assertEquals(set.totals, kinds, "${set.id}'s totals by kind")
        }
    }

    @Test
    fun subsetsHaveATrackableParent() {
        val byId = index.sets.associateBy { it.id }
        for (subset in index.sets.filter { it.kind == SetKind.Subset }) {
            assertTrue(byId[subset.parentSetId]?.isTrackable == true, "${subset.id}'s parent ${subset.parentSetId}")
        }
        assertTrue(index.sets.filter { it.kind != SetKind.Subset }.all { it.parentSetId == null })
    }

    @Test
    fun searchIgnoresCaseAccentsAndPunctuation() {
        assertEquals(listOf("pokemon", "go"), searchWords("Pokémon GO"))
        assertEquals(listOf("champions", "path"), searchWords("Champion's Path"))
        assertEquals(listOf("brs", "tg"), searchWords("BRS:TG"))
        assertEquals(listOf("sword", "shield"), searchWords("Sword & Shield"))
    }
}
