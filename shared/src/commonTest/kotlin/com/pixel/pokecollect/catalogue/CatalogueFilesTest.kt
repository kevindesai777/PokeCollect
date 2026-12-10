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
    fun aCardFiledUnderAnotherSetKeepsItsTcgdexId() {
        // MEE 009-016 come out of 30th Celebration's packs, so they count there (plan.md, rule 3).
        val celebration = CatalogueFiles.parseSet(index.sets.single { it.id == "30th" }, catalogueFileText("30th.json"))
        val energy = celebration.single { it.id == "mee-009" }

        assertEquals("30th", energy.setId)
        assertEquals("mee", energy.fromSetId)
        assertEquals("009", energy.number)
        assertEquals(listOf(CatalogueVersion("mee-009:holo", "mee-009", "30th", "holo")), energy.versions)
        assertEquals(8, celebration.count { it.fromSetId != null })
        assertEquals(158, celebration.count { it.fromSetId == null }, "the RGB Mews are a subset of their own")
    }

    @Test
    fun energiesCountEveryFinishFromPacks() {
        // Cosmos from 151's packs, tinsel from Black Bolt's and White Flare's (plan.md, rule 6).
        val sve = index.sets.single { it.id == "sve" }
        val versions = CatalogueFiles.parseSet(sve, catalogueFileText("sve.json")).flatMap { it.versions }.map { it.id }

        assertEquals(56, sve.masterCount)
        assertTrue("sve-001:reverse-cosmos" in versions)
        assertTrue("sve-017:reverse-tinsel" in versions)
        assertTrue(versions.none { "cracked-ice" in it }, "cracked ice energies are a box exclusive")
    }

    @Test
    fun mcDonalds2022HasSixHolos() {
        // TCGdex lists all 15 as holo; only six came in holo (plan.md, rule 7).
        val set = index.sets.single { it.id == "2022swsh" }
        val cards = CatalogueFiles.parseSet(set, catalogueFileText("2022swsh.json"))

        assertEquals(
            listOf("Rowlet", "Gossifleur", "Growlithe", "Victini", "Pikachu", "Smeargle"),
            cards.filter { it.versions.single().kind == "holo" }.map { it.name },
        )
        assertEquals(15, set.masterCount)
    }

    @Test
    fun trainerGalleryCardsHaveNoReverse() {
        // TCGdex gave Brilliant Stars' TG24 and TG26 a reverse; no gallery card has one (plan.md, "TCGdex data
        // that looks wrong").
        for (id in listOf("swsh9tg", "swsh10tg", "swsh11tg", "swsh12tg")) {
            val versions = CatalogueFiles.parseSet(index.sets.single { it.id == id }, catalogueFileText("$id.json")).flatMap { it.versions }
            assertEquals(setOf("holo"), versions.map { it.kind }.toSet(), id)
        }
    }

    @Test
    fun mcDonaldsNumbersAsPrinted() {
        // Plain until 2022, three digits from 2023 (plan.md, rule 8).
        fun firstPrinted(setId: String) =
            CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json")).first().printedNumber

        assertEquals("1/25", firstPrinted("2021swsh"))
        assertEquals("1/15", firstPrinted("2022swsh"))
        assertEquals("001/015", firstPrinted("2023sv"))
        assertEquals("001/015", firstPrinted("2024sv"))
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
