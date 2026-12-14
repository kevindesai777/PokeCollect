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
        assertEquals("1/12", firstPrinted("2011bw"))
        assertEquals("1/12", firstPrinted("2012bw"))
    }

    @Test
    fun blackAndWhiteNumbersAsPrinted() {
        // No zero padding before Sword & Shield; the Radiant Collection and the promos print their own numbers.
        fun printed(setId: String) =
            CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json")).map { it.printedNumber }

        assertEquals("1/114", printed("bw1").first())
        assertEquals("115/114", printed("bw1").last(), "the secret Pikachu")
        assertEquals("RC1/RC25", printed("rc").first())
        assertEquals("BW01", printed("bwp").first())
    }

    @Test
    fun diamondAndPearlNumbersAndStormfrontsShinies() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))

        assertEquals("1/130", cards("dp1").first().printedNumber)
        assertEquals("DP01", cards("dpp").first().printedNumber)
        // SH1-SH3 after the numbered cards and the 101-103 secret rares, printed as they are, Rare Holo (not LV.X).
        val stormfront = cards("dp7")
        assertEquals(listOf("101", "102", "103", "SH1", "SH2", "SH3"), stormfront.takeLast(6).map { it.number })
        assertEquals(listOf("SH1", "SH2", "SH3"), stormfront.takeLast(3).map { it.printedNumber })
        assertEquals(setOf("Holo Rare"), stormfront.takeLast(3).map { it.rarity }.toSet())
    }

    @Test
    fun diamondAndPearlThemeDeckNonHolosAreLeftOut() {
        // Secret Wonders 1 Ampharos: holo from packs, its non-holo only in the Powerhouse theme deck (Bulbapedia).
        val ampharos = CatalogueFiles.parseSet(index.sets.single { it.id == "dp3" }, catalogueFileText("dp3.json")).first()
        assertEquals(listOf("dp3-1:holo", "dp3-1:reverse"), ampharos.versions.map { it.id })
    }

    @Test
    fun platinumsLetteredCardsAreOneHoloEach() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))

        // Arceus: the numbered cards, then AR1-AR9, then SH10-SH12, each printed as it is.
        val arceus = cards("pl4")
        assertEquals(listOf("99") + (1..9).map { "AR$it" } + (10..12).map { "SH$it" }, arceus.takeLast(13).map { it.number })
        assertEquals("AR1", arceus.single { it.number == "AR1" }.printedNumber)
        // The shinies and Rising Rivals' Rotom cards: one holo each, not TCGdex's reverse (older-eras.md, section 9).
        val lettered = listOf("pl1", "pl2", "pl3", "pl4").flatMap { cards(it) }.filter { it.number.first().isLetter() }
        assertEquals(24, lettered.size)
        assertTrue(lettered.all { card -> card.versions.map { it.kind } == listOf("holo") && card.rarity == "Holo Rare" })
        // Supreme Victors 15 Arcanine G: its pack reverse, not TCGdex's League foil.
        assertEquals(listOf("pl3-15:normal", "pl3-15:reverse"), cards("pl3").single { it.number == "15" }.versions.map { it.id })
    }

    @Test
    fun theRadiantCollectionIsOneHoloEach() {
        // Moved out of Legendary Treasures into TCGdex's own `rc` set, with the IDs TCGdex will give them; TCGdex's
        // reverses for 11 of them aren't real (older-eras.md, section 7).
        val rc = index.sets.single { it.id == "rc" }
        val cards = CatalogueFiles.parseSet(rc, catalogueFileText("rc.json"))

        assertEquals("bw11", rc.parentSetId)
        assertEquals((1..25).map { "rc-RC$it" }, cards.map { it.id })
        assertEquals(List(25) { listOf("holo") }, cards.map { card -> card.versions.map { it.kind } })
        assertTrue(cards.all { it.fromSetId == null })
    }

    @Test
    fun bwPromosKeepTheirFoilAndLeaveOutTheUnissued() {
        val bwp = index.sets.single { it.id == "bwp" }
        val cards = CatalogueFiles.parseSet(bwp, catalogueFileText("bwp.json"))
        fun versions(number: String) = cards.single { it.number == number }.versions.map { it.id.substringAfter(':') }

        assertEquals(99, cards.size)
        assertTrue(cards.none { it.number == "BW77" || it.number == "BW78" }, "Pikachu and Raichu were never issued in English")
        assertEquals(listOf("holo-tinsel"), versions("BW01"))
        assertEquals(listOf("holo-cosmos", "holo-cracked-ice"), versions("BW13"))
        assertEquals(listOf("normal", "holo-cosmos"), versions("BW33"))
        assertEquals(listOf("reverse"), versions("BW39"))
        assertEquals(listOf("holo+pre-release"), versions("BW40"))
        assertEquals(listOf("holo-mirror"), versions("BW100"))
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
