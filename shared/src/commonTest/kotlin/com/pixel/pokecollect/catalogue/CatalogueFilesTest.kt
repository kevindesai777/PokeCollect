package com.pixel.pokecollect.catalogue

import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.RarityGroups
import com.pixel.pokecollect.data.rarityGroupOf
import com.pixel.pokecollect.data.rarityGroups
import com.pixel.pokecollect.data.rarityRank
import com.pixel.pokecollect.data.raritySwitch
import com.pixel.pokecollect.data.setProgress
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

    /** Each language the index lists (none is fine): its names fit these sets, or the whole catalogue wouldn't load. */
    @Test
    fun everyLanguagesNamesFitTheCatalogue() {
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        for (language in index.languages) {
            val names = CatalogueLanguages.parseNames(language, catalogueFileText(CatalogueLanguages.fileName(language)), index.sets, cards)
            assertTrue(names.sets.isNotEmpty(), "${language.label} has no sets")
        }
    }

    @Test
    fun everyRarityHasARank() {
        // The set screen's rarity orders put a rarity they don't know last, so a new one needs a place.
        val unranked = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
            .mapNotNull { it.rarity }.toSet().filter { rarityRank(it) == rarityRank(null) }
        assertEquals(emptyList(), unranked)
    }

    @Test
    fun everyRarityGroupIsOneTheAppKnows() {
        // "Set includes" lists a set's groups in RarityGroups' order, each with its own label.
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        assertEquals(RarityGroups.toSet(), cards.flatMap { it.versions }.mapNotNull { it.rarityGroup }.toSet())
        assertTrue(cards.all { card -> card.versions.map { it.rarityGroup }.toSet().size == 1 }, "a card's versions share its group")
        val subsets = index.sets.filter { it.kind == SetKind.Subset }.map { it.id }.toSet()
        assertTrue(cards.filter { it.setId in subsets }.all { it.versions.first().rarityGroup == null }, "a subset is one switch already")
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
    fun heartGoldSoulSilversLetteredAndWordNumbers() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))

        assertEquals("1/123", cards("hgss1").first().printedNumber)
        assertEquals("HGSS01", cards("hgssp").first().printedNumber)
        // The Alph Lithographs: after the numbered cards, printed as a word, one holo each, a secret rare.
        val lithographs = listOf("hgss1" to "ONE", "hgss2" to "TWO", "hgss3" to "THREE", "hgss4" to "FOUR").map { (setId, word) ->
            cards(setId).last().also { assertEquals(word, it.number) }
        }
        assertTrue(lithographs.all { it.printedNumber == it.number && it.rarity == "Secret Rare" })
        assertTrue(lithographs.all { card -> card.versions.map { it.kind } == listOf("holo") })
        // Call of Legends: SL1-SL11 after 95, printed as they are.
        val legends = cards("col1")
        assertEquals(listOf("95") + (1..11).map { "SL$it" }, legends.takeLast(12).map { it.number })
        assertEquals("SL1", legends.single { it.number == "SL1" }.printedNumber)
    }

    @Test
    fun xyPrintsFromTheEvidence() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun versions(setId: String, number: String) = cards(setId).single { it.number == number }.versions.map { it.id }

        // A non-holo rare and a holo rare, each with its reverse; an EX, holo only; XY's basic Energy, no reverse.
        assertEquals(listOf("xy1-85:normal", "xy1-85:reverse"), versions("xy1", "85"))
        assertEquals(listOf("xy1-86:holo", "xy1-86:reverse"), versions("xy1", "86"))
        assertEquals("Holo Rare", cards("xy1").single { it.number == "86" }.rarity)
        assertEquals(listOf("xy1-1:holo"), versions("xy1", "1"))
        assertEquals(listOf("xy1-132:normal"), versions("xy1", "132"))
        // Vivillon's two wing patterns, Meadow and High Plains.
        assertEquals(
            listOf("xy1-17:holo", "xy1-17:holo+high-plains", "xy1-17:reverse", "xy1-17:reverse+high-plains"),
            versions("xy1", "17"),
        )
        // Evolutions' secret rares are non-holo; Phantom Forces' Team Flare Hyper Gear has no reverse.
        assertEquals(listOf("xy12-109:normal"), versions("xy12", "109"))
        assertEquals(listOf("xy4-97:holo"), versions("xy4", "97"))
        // Yellow A alternates aren't pack prints.
        assertTrue(cards("xy2").none { it.number == "88a" })
        assertTrue(cards("xyp").none { it.number.endsWith("a") })
    }

    @Test
    fun sunAndMoonPrintsFromTheEvidence() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun versions(setId: String, number: String) = cards(setId).single { it.number == number }.versions.map { it.id }

        // Rainbow and gold secret rares (Bulbapedia's Rare Rainbow and Rare Secret); Cosmic Eclipse's full-art Pokemon.
        assertEquals(listOf("sm2-146:holo-rainbow"), versions("sm2", "146"))
        assertEquals(listOf("sm2-161:holo-gold"), versions("sm2", "161"))
        assertEquals(listOf("sm12-237:holo"), versions("sm12", "237"))
        // Sun & Moon's 2017 basic Energies: in every pack, with a reverse, printed without a number.
        val energy = cards("sm1").single { it.number == "164" }
        assertEquals(listOf("sm1-164:normal", "sm1-164:reverse"), energy.versions.map { it.id })
        assertEquals(null, energy.printedNumber)
        // Burning Shadows: Raichu is a holo rare; Charmander's Water Web holo is a collection's.
        assertEquals(listOf("sm3-41:holo", "sm3-41:reverse"), versions("sm3", "41"))
        assertEquals("Holo Rare", cards("sm3").single { it.number == "41" }.rarity)
        assertEquals(listOf("sm3-18:normal", "sm3-18:reverse"), versions("sm3", "18"))
        // Yellow A alternates aren't pack prints.
        assertTrue(cards("sm4").none { it.number == "63a" })
    }

    @Test
    fun exReversesAreOnePerCardWhateverTcgdexCallsThem() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun card(setId: String, number: String) = cards(setId).single { it.number == number }
        fun versions(setId: String, number: String) = card(setId, number).versions.map { it.id }

        // Hidden Legends' Energy-pattern reverses and Team Rocket Returns' to Power Keepers' logo-stamped ones are the
        // set's reverse, however TCGdex keys them.
        assertEquals(listOf("ex5-49:normal", "ex5-49:reverse"), versions("ex5", "49"))
        assertEquals(listOf("ex5-1:holo", "ex5-1:reverse"), versions("ex5", "1"))
        assertEquals(listOf("ex7-15:normal", "ex7-15:reverse"), versions("ex7", "15"))
        assertEquals(listOf("ex11-1:holo", "ex11-1:reverse"), versions("ex11", "1"))
        assertEquals(listOf("ex11-19:normal", "ex11-19:reverse"), versions("ex11", "19"))
        // Theme deck prints stay out: Team Rocket Returns 1's non-holo, Holon Phantoms 21's holo.
        assertEquals(listOf("ex7-1:holo", "ex7-1:reverse"), versions("ex7", "1"))
        assertEquals(listOf("ex13-21:normal", "ex13-21:reverse"), versions("ex13", "21"))
        // Bulbapedia's rarities: Pokémon-ex, Gold Stars (one spelling) and secret rares.
        assertEquals("Holo Rare ex", card("ex7", "96").rarity)
        assertEquals("Groudon ☆", card("ex11", "111").name)
        assertEquals("Holo Rare Star", card("ex11", "111").rarity)
        assertEquals("Secret Rare", card("ex7", "110").rarity)
        assertEquals("Holo Rare", card("ex13", "7").rarity, "Holon Phantoms' Flygon δ is a holo rare")
    }

    @Test
    fun baseEraCardsHaveTheirEditions() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun versions(setId: String, number: String) = cards(setId).single { it.number == number }.versions.map { it.id.substringAfter(':') to it.kind }

        // Base Set: Unlimited, Shadowless and 1st Edition; Machamp came only in the starter set, one print.
        assertEquals(listOf("holo" to "holo", "holo+shadowless" to "shadowless", "holo+1st-edition" to "1st-edition"), versions("base1", "4"))
        assertEquals(listOf("holo" to "holo"), versions("base1", "8"))
        // Jungle's Rhydon is a non-holo in both editions (TCGdex has a reverse); Base Set 2 has no 1st Edition.
        assertEquals(listOf("normal" to "normal", "normal+1st-edition" to "1st-edition"), versions("base2", "45"))
        assertTrue(cards("base4").all { card -> card.versions.size == 1 })
        // Wizards promos: the First Movie stamp is the print.
        assertEquals(listOf("normal+1st-movie" to "normal"), versions("basep", "2"))
    }

    @Test
    fun gymCardsComeInUnlimitedAnd1stEdition() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun kinds(setId: String, number: String) = cards(setId).single { it.number == number }.versions.map { it.kind }

        for (setId in listOf("gym1", "gym2")) {
            val set = index.sets.single { it.id == setId }
            assertEquals("gym", set.eraId)
            assertEquals(264, set.masterCount)
            assertTrue(cards(setId).all { card -> card.versions.map { it.kind }.last() == "1st-edition" && card.versions.size == 2 })
        }
        // Gym Heroes' holos are 1-19, Gym Challenge's 1-20.
        assertEquals(listOf("holo", "1st-edition"), kinds("gym1", "19"))
        assertEquals(listOf("normal", "1st-edition"), kinds("gym1", "20"))
        assertEquals(listOf("holo", "1st-edition"), kinds("gym2", "20"))
        // Giovanni's Nidoran: TCGdex lists its 1st Edition without the stamp.
        assertEquals(listOf("normal", "1st-edition"), kinds("gym2", "75"))
        assertEquals("75/132", cards("gym2").single { it.number == "75" }.printedNumber)
    }

    @Test
    fun neoCardsComeInUnlimitedAnd1stEditionAndSouthernIslandsIsOnePrintEach() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun card(setId: String, number: String) = cards(setId).single { it.number == number }

        for ((setId, master) in listOf("neo1" to 222, "neo2" to 150, "neo3" to 132, "neo4" to 226)) {
            val set = index.sets.single { it.id == setId }
            assertEquals("neo", set.eraId)
            assertEquals(master, set.masterCount)
            assertTrue(cards(setId).all { card -> card.versions.map { it.kind }.last() == "1st-edition" && card.versions.size == 2 })
        }
        // Holo rares say so (TCGdex: Rare); the Shining Pokémon are Bulbapedia's Shining Holo, numbered past the set.
        assertEquals("Holo Rare", card("neo2", "17").rarity)
        assertEquals("Rare", card("neo2", "18").rarity)
        assertEquals(listOf("holo", "1st-edition"), card("neo4", "107").versions.map { it.kind })
        assertEquals("Holo Rare Shining", card("neo4", "107").rarity)
        assertEquals("107/105", card("neo4", "107").printedNumber)
        assertEquals("66/64", card("neo3", "66").printedNumber)
        // Southern Islands: 18 cards, six of them reverse holos (the foil is outside the art), no rarity symbols.
        val southernIslands = index.sets.single { it.id == "si1" }
        assertEquals("neo", southernIslands.eraId)
        assertEquals(18, southernIslands.masterCount)
        assertEquals(listOf("reverse"), card("si1", "1").versions.map { it.kind })
        assertEquals(listOf("normal"), card("si1", "2").versions.map { it.kind })
        assertEquals(null, card("si1", "1").rarity)
        assertEquals("1/18", card("si1", "1").printedNumber)
    }

    @Test
    fun legendaryCollectionHasAReverseForEveryCard() {
        val set = index.sets.single { it.id == "lc" }
        val cards = CatalogueFiles.parseSet(set, catalogueFileText("lc.json"))
        fun kinds(number: String) = cards.single { it.number == number }.versions.map { it.kind }

        assertEquals("lc", set.eraId)
        assertEquals(220, set.masterCount)
        // Charizard's non-holo is the Lava theme deck's; Exeggcute's misprint stays out.
        assertEquals(listOf("holo", "reverse"), kinds("3"))
        assertEquals(listOf("normal", "reverse"), kinds("75"))
        assertEquals("1/110", cards.single { it.number == "1" }.printedNumber)
    }

    @Test
    fun eCardPrintsFromTheEvidence() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun card(setId: String, number: String) = cards(setId).single { it.number == number }

        // Expedition's basic Energies have no reverse (TCG Collector, TCGplayer, PriceCharting); its holo rares do.
        assertEquals(listOf("normal"), card("ecard1", "160").versions.map { it.kind })
        assertEquals(listOf("holo", "reverse"), card("ecard1", "1").versions.map { it.kind })
        // Aquapolis's a/b cards are two pack cards each; the H holos print their own total and have no reverse.
        assertEquals("50a/147", card("ecard2", "50a").printedNumber)
        assertEquals(listOf("normal", "reverse"), card("ecard2", "50b").versions.map { it.kind })
        assertEquals("H1/H32", card("ecard2", "H01").printedNumber)
        assertEquals(listOf("holo"), card("ecard3", "H01").versions.map { it.kind })
        // Skyridge's secret rares: holo and reverse, Bulbapedia's Rare Holo.
        assertEquals(listOf("holo", "reverse"), card("ecard3", "146").versions.map { it.kind })
        assertEquals("Holo Rare", card("ecard3", "146").rarity)
    }

    @Test
    fun popPacksHadOnlyNonHolos() {
        // Every POP Series holo came in a blister, value pack, tin or collection (Bulbapedia).
        for (n in 1..9) {
            val set = index.sets.single { it.id == "pop$n" }
            val cards = CatalogueFiles.parseSet(set, catalogueFileText("pop$n.json"))
            assertEquals("pop", set.eraId)
            assertEquals(17, cards.size)
            assertTrue(cards.all { card -> card.versions.map { it.kind } == listOf("normal") }, "pop$n")
        }
        val pop5 = CatalogueFiles.parseSet(index.sets.single { it.id == "pop5" }, catalogueFileText("pop5.json"))
        assertEquals("Umbreon ☆", pop5.single { it.number == "17" }.name)
        assertEquals("Rare", pop5.single { it.number == "17" }.rarity, "POP's Gold Stars are non-holo")
    }

    @Test
    fun nintendoPromosAreExPromosWithTheirCosmosHolos() {
        val set = index.sets.single { it.id == "np" }
        val cards = CatalogueFiles.parseSet(set, catalogueFileText("np.json"))
        fun versions(number: String) = cards.single { it.number == number }.versions.map { it.id.substringAfter(':') }

        assertEquals("ex", set.eraId)
        assertEquals(40, cards.size)
        assertEquals("001", cards.single { it.number == "1" }.printedNumber)
        assertEquals(listOf("normal", "holo-cosmos"), versions("16"))
        assertEquals(listOf("holo-cosmos"), versions("12"), "every holo Nintendo promo is Cosmos")
        assertEquals(listOf("reverse"), versions("3"))
        assertEquals(listOf("normal+winner"), versions("4"), "a promo that only came stamped keeps its stamp")
        assertEquals(listOf("normal+worlds-2006"), versions("36"))
    }

    @Test
    fun unseenForcesUnownAreASubset() {
        val unown = index.sets.single { it.id == "exu" }
        val cards = CatalogueFiles.parseSet(unown, catalogueFileText("exu.json"))

        assertEquals("ex10", unown.parentSetId)
        assertEquals(28, cards.size)
        assertEquals(listOf("A/28", "Z/28", "!/28", "?/28"), listOf(0, 25, 26, 27).map { cards.sortedBy { it.sortKey }[it].printedNumber })
        assertTrue(cards.all { card -> card.versions.map { it.kind } == listOf("holo") })
    }

    @Test
    fun hiddenFatesShinyVaultAndSunMoonPromos() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        val vault = cards("sma")
        assertEquals("sm115", index.sets.single { it.id == "sma" }.parentSetId)
        assertEquals("SV1/SV94", vault.first().printedNumber)
        assertEquals("sma", vault.first().fromSetId, "names its own image folder")
        assertEquals(listOf("sma-SV87:holo-gold"), vault.single { it.number == "SV87" }.versions.map { it.id })

        val promos = cards("smp")
        assertEquals(248, promos.size)
        assertEquals(listOf("smp-SM04:normal", "smp-SM04:holo-sequin"), promos.single { it.number == "SM04" }.versions.map { it.id })
        assertEquals(listOf("smp-SM06:holo-cosmos", "smp-SM06:holo-sequin"), promos.single { it.number == "SM06" }.versions.map { it.id })
        assertEquals(listOf("smp-SM10:holo"), promos.single { it.number == "SM10" }.versions.map { it.id })
    }

    @Test
    fun generationsRadiantCollectionIsASubset() {
        val rc = index.sets.single { it.id == "g1-rc" }
        assertEquals("g1", rc.parentSetId)
        val cards = CatalogueFiles.parseSet(rc, catalogueFileText("g1-rc.json"))
        assertEquals((1..32).map { "RC$it" }, cards.map { it.number })
        assertEquals("RC1/RC32", cards.first().printedNumber)
        assertEquals("g1", cards.first().fromSetId)
        assertEquals(13, cards.count { card -> card.versions.single().kind == "normal" })
        assertEquals(19, cards.count { card -> card.versions.single().kind == "holo" })
    }

    @Test
    fun xyPromosAndMcDonalds() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        val promos = cards("xyp")
        assertEquals(211, promos.size)
        assertEquals("XY01", promos.first().printedNumber)
        assertEquals(listOf("xyp-XY05:holo-cosmos"), promos.single { it.number == "XY05" }.versions.map { it.id })
        assertEquals(listOf("xyp-XY27:normal"), promos.single { it.number == "XY27" }.versions.map { it.id })
        // McDonald's 2014's stamp is on every card: it isn't part of the version.
        val mcdonalds = cards("2014xy")
        assertEquals("1/12", mcdonalds.first().printedNumber)
        assertEquals(listOf("2014xy-1:holo"), mcdonalds.first().versions.map { it.id })
    }

    @Test
    fun heartGoldSoulSilverFixes() {
        fun cards(setId: String) = CatalogueFiles.parseSet(index.sets.single { it.id == setId }, catalogueFileText("$setId.json"))
        fun versions(setId: String, number: String) = cards(setId).single { it.number == number }.versions.map { it.id }

        // Arcanine: holo from packs, its non-holo from the Ember Spark theme deck (Bulbapedia).
        assertEquals(listOf("hgss1-1:holo", "hgss1-1:reverse"), versions("hgss1", "1"))
        // Pokémon Circulator and Ruins of Alph: the pack reverses TCGdex is missing.
        assertEquals(listOf("hgss2-81:normal", "hgss2-81:reverse"), versions("hgss2", "81"))
        assertEquals(listOf("hgss3-76:normal", "hgss3-76:reverse"), versions("hgss3", "76"))
        // Primes and LEGENDs: one holo, no reverse.
        val triumphant = cards("hgss4")
        assertEquals(listOf("hgss4-96:holo"), versions("hgss4", "96"))
        assertEquals("Holo Rare Prime", triumphant.single { it.number == "96" }.rarity)
        assertEquals("Holo Rare LEGEND", triumphant.single { it.number == "99" }.rarity)
        // Call of Legends' misspelled Phanpy is an error print: only the corrected card counts.
        assertEquals(listOf("col1-66:normal", "col1-66:reverse"), versions("col1", "66"))
        // Latias and Latios promos: a cosmos and a cracked ice print each.
        assertEquals(listOf("hgssp-HGSS10:holo-cosmos", "hgssp-HGSS10:holo-cracked-ice"), versions("hgssp", "HGSS10").sorted())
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
        assertEquals(listOf("holo"), versions("BW40"), "a prerelease-only promo is plain holo")
        assertEquals(listOf("holo-mirror"), versions("BW100"))
    }

    @Test
    fun illustratorsCarryOurCorrections() {
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        fun illustrator(id: String) = cards.single { it.id == id }.illustrator

        // scripts/catalogue/corrections.jsonl: a credit TCGdex leaves blank, one it misspells, one it gets wrong.
        assertEquals("sowsow", illustrator("swshp-SWSH153"))
        assertEquals("Sumiyoshi Kizuki", illustrator("ecard1-119"))
        assertEquals("sui", illustrator("swsh8-118"))
    }

    @Test
    fun everyCreditedCardIsListedUnderAnIllustratorTheIndexHas() {
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        val ids = index.illustrators.map { it.id }

        assertEquals(ids.size, ids.toSet().size, "illustrator IDs are unique")
        assertEquals(ids.size, index.illustrators.map { it.name }.toSet().size, "and so are their names")
        assertTrue(ids.all { Regex("[a-z0-9]+(-[a-z0-9]+)*").matches(it) }, "IDs are lower-case words with hyphens")
        assertEquals(emptyList(), cards.filter { (it.illustrator == null) != it.illustratorIds.isEmpty() }.map { it.id }, "a credit, and someone it names")
        assertEquals(emptyList(), cards.filter { it.illustratorIds.toSet().size != it.illustratorIds.size }.map { it.id })
        assertEquals(ids.toSet(), cards.flatMap { it.illustratorIds }.toSet(), "nobody listed has no card, and no card names a stranger")
    }

    @Test
    fun aCardIsUnderThePeopleItsOwnCreditNames() {
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        val names = index.illustrators.associate { it.id to it.name }
        // One illustrator credited under two names is listed under one (scripts/build_catalogue.py, SAME_ILLUSTRATOR).
        val listedUnder = mapOf("Imakuni?" to "Tomoaki Imakuni", "Dr.Ooyama" to "OOYAMA", "Anderson J" to "Anderson")
        // The credits that are more than a name: a director beside the illustrator, and one studio's wording.
        fun plain(credit: String) = credit.substringBefore("/Direc. ").removePrefix("Illus. & Direc. ").let { listedUnder[it] ?: it }

        // 30th Celebration's 009 to 016 once took the illustrator of the energies with the same numbers.
        val wrong = cards.filter { card ->
            val people = card.illustratorIds.map { names.getValue(it) }
            val credit = card.illustrator
            when {
                credit == null -> people.isNotEmpty()
                people.size == 1 -> people.single() != plain(credit)
                // A joint credit: its names in the credit's order, with only the separator between them.
                else -> credit.split(" + ", "/") != people
            }
        }
        assertEquals(emptyList(), wrong.map { "${it.id}: ${it.illustrator} -> ${it.illustratorIds}" })
        assertEquals(listOf("miki-kudo"), cards.single { it.id == "30th-009" }.illustratorIds)
        assertEquals(listOf("yoshirotten"), cards.single { it.id == "mee-009" }.illustratorIds)
    }

    @Test
    fun anIllustratorCreditedUnderTwoNamesIsOneIllustrator() {
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        val ids = index.illustrators.map { it.id }

        // Kevin, 2026-12-16. The card keeps the name it prints; the list has one entry for the person.
        assertEquals(listOf("tomoaki-imakuni"), cards.filter { it.illustrator == "Imakuni?" }.flatMap { it.illustratorIds }.distinct())
        assertEquals(listOf("ooyama"), cards.filter { it.illustrator == "Dr.Ooyama" }.flatMap { it.illustratorIds }.distinct())
        assertEquals(listOf("anderson"), cards.filter { it.illustrator == "Anderson J" }.flatMap { it.illustratorIds }.distinct())
        assertEquals(emptyList(), ids.filter { it in setOf("imakuni", "dr-ooyama", "anderson-j") })
        assertEquals(emptyList(), index.illustrators.map { it.name }.filter { it in setOf("Imakuni?", "Dr.Ooyama", "Anderson J") })
        // Two people, whatever their names suggest: each has their own entry.
        assertTrue(ids.containsAll(listOf("nagano", "tsuyoshi-nagano", "iwamoto05", "daisuke-iwamoto")))
    }

    @Test
    fun aJointlyCreditedCardIsUnderEachArtistAndThereIsNoJointEntry() {
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        fun card(id: String) = cards.single { it.id == id }
        fun under(illustratorId: String) = cards.filter { illustratorId in it.illustratorIds }

        // Kevin, 2026-12-16: the same card under Shinji and under Sachiko, never a "Shinji Higuchi + Sachiko Eba" entry.
        val names = index.illustrators.map { it.name }.toSet()
        assertEquals(emptyList(), names.filter { '+' in it || '/' in it || '&' in it })
        // Nor two names run together, as TCGdex had Cosmic Eclipse's Cynthia & Caitlin (the build stops on any other).
        assertTrue("Ken Sugimori Yusuke Ohmura" !in names)
        assertEquals(listOf("ken-sugimori", "yusuke-ohmura"), card("sm12-189").illustratorIds)
        assertEquals("Ken Sugimori/Yusuke Ohmura", card("sm12-189").illustrator, "as the card prints it")
        assertEquals(listOf("shinji-higuchi", "sachiko-eba"), card("hgss2-90").illustratorIds)
        assertEquals("Shinji Higuchi + Sachiko Eba", card("hgss2-90").illustrator, "the card page keeps the credit as printed")
        // HeartGold & SoulSilver's LEGEND halves (a reprint can add to them, so not their number).
        assertTrue(under("sachiko-eba").map { it.id }.containsAll(listOf("hgss2-90", "hgss2-91", "hgss3-87", "hgss4-102")))
        assertTrue(under("noriko-takaya").map { it.id }.containsAll(listOf("hgss2-92", "hgss2-93", "hgss4-99", "hgss4-100")))
        assertTrue(under("shinji-higuchi").containsAll(under("sachiko-eba") + under("noriko-takaya")), "his own, and all he shares")
        assertTrue(under("shinji-higuchi").any { it.illustrator == "Shinji Higuchi" })
        // A director isn't an illustrator; a studio is one entry.
        assertEquals(listOf("kent-kanetsuna"), card("hgss3-7").illustratorIds)
        assertEquals(listOf("the-pokemon-company-art-team"), card("bwp-BW87").illustratorIds)
        assertEquals("Illus. & Direc. The Pokémon Company Art Team", card("bwp-BW87").illustrator)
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

    // ---- People who tracked a set before rarity groups ("Set includes", 2026-12-16) --------------------

    private fun challengeVersions(set: CardSet): List<CatalogueVersion> =
        (listOf(set) + index.sets.filter { it.parentSetId == set.id })
            .flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }.flatMap { it.versions }

    @Test
    fun aSetTrackedBeforeRarityGroupsCountsWhatItDid() {
        // Nothing switched off: every trackable set is still its cards and its versions, subsets included.
        for (set in index.sets.filter { it.isTrackable }) {
            val all = listOf(set) + index.sets.filter { it.parentSetId == set.id }
            val versions = challengeVersions(set)
            assertEquals(all.sumOf { it.cardCount }, setProgress(versions, emptySet(), ChallengeLevel.Set, emptySet()).total, "${set.id} at the Set level")
            assertEquals(all.sumOf { it.masterCount }, setProgress(versions, emptySet(), ChallengeLevel.Master, emptySet()).total, "${set.id} at Master")
        }
    }

    @Test
    fun theSwitchesPeopleAlreadyHaveCountAsTheyDid() {
        // A stored switch from before is a version kind ("reverse-masterball", the old "reverse") or a subset's ID.
        // Each still leaves out exactly the versions of that kind or subset, whatever group their cards are in.
        for (set in index.sets.filter { it.isTrackable }) {
            val versions = challengeVersions(set)
            val oldSwitches = versions.map { it.kind }.toSet() + versions.map { it.setId }.toSet() - set.id
            for (switch in oldSwitches) {
                val expected = versions.filter { it.kind != switch && it.setId != switch }
                val progress = setProgress(versions, emptySet(), ChallengeLevel.Master, setOf(switch))
                assertEquals(expected.size, progress.total, "${set.id} without $switch")
                assertEquals(expected.map { it.cardId }.toSet().size, progress.cards, "${set.id} without $switch, cards")
            }
        }
    }

    @Test
    fun everyRarityGroupOffStillLeavesASet() {
        // No set is only chase cards: with every "Set includes" switch off there are still cards to collect.
        for (set in index.sets.filter { it.isTrackable }) {
            val versions = challengeVersions(set)
            val groups = rarityGroups(versions)
            val off = groups.map { raritySwitch(it.first) }.toSet()
            val left = setProgress(versions, emptySet(), ChallengeLevel.Set, off)
            assertTrue(left.total > 0, "${set.id} has no regular cards")
            val own = versions.filter { it.setId == set.id }.map { it.cardId }.toSet().size
            val subsets = versions.filter { it.setId != set.id }.map { it.cardId }.toSet().size
            assertEquals(own - groups.sumOf { it.second } + subsets, left.total, "${set.id}: each card is in one group at most")
        }
    }

    @Test
    fun sunAndMoonsAndSwordAndShieldsSplitGroupsAreWhereTheirNumbersPutThem() {
        // SPLIT_GROUPS (catalogue build 30, Kevin, 2026-12-18): cards moved out of "full-art" and "secret" by hand.
        val sets = index.sets.filter { it.kind == SetKind.Main || it.kind == SetKind.Special }
        val cards = sets.flatMap { set -> CatalogueFiles.parseSet(set, catalogueFileText("${set.id}.json")).map { set to it } }
        fun group(card: CatalogueCard) = card.versions.first().rarityGroup
        fun of(group: String) = cards.filter { group(it.second) == group }

        assertEquals(listOf(66, 15, 12, 309), listOf("alt-art", "alt-art-secret", "character", "rainbow").map { of(it).size })
        val split = setOf("alt-art", "alt-art-secret", "character", "rainbow")
        assertEquals(setOf("sm", "swsh"), cards.filter { group(it.second) in split }.map { it.first.eraId }.toSet())
        assertEquals(setOf("sm9", "sm10", "sm11", "sm12"), of("alt-art").map { it.first.id }.filter { it.startsWith("sm") }.toSet())
        assertEquals(setOf("swsh5", "swsh6", "swsh7", "swsh8"), of("alt-art-secret").map { it.first.id }.toSet())
        assertEquals(setOf("sm12"), of("character").map { it.first.id }.toSet())
        assertEquals(30, of("rainbow").map { it.first.id }.toSet().size)
        // 184 stay "secret": the 181 gold cards and three of their own.
        assertEquals(184, of("secret").count { it.first.eraId in setOf("sm", "swsh") })

        // An alternate-art full art is numbered inside its set; the other three groups are past its number.
        assertTrue(of("alt-art").all { (set, card) -> card.number.toInt() <= set.printedTotal })
        assertTrue((split - "alt-art").flatMap { of(it) }.all { (set, card) -> card.number.toInt() > set.printedTotal })
        // So with every group past the number off, a set is the cards it numbers. Only Sun & Moon's nine
        // unnumbered Energies sit past it without a group.
        val pastTheNumber = setOf("character", "rainbow", "alt-art-secret", "secret")
        val left = cards.filter { (set, card) ->
            set.eraId in setOf("sm", "swsh") && group(card) !in pastTheNumber && (card.number.toIntOrNull() ?: 0) > set.printedTotal
        }
        assertEquals((164..172).map { "sm1-$it" }, left.map { it.second.id })
        // And none of those groups takes a numbered card with it, but Celebrations' gold Mew, 25 of its 25.
        val inside = cards.filter { (set, card) ->
            set.eraId in setOf("sm", "swsh") && group(card) in pastTheNumber && (card.number.toIntOrNull() ?: 0) <= set.printedTotal
        }
        assertEquals(listOf("cel25-25"), inside.map { it.second.id })
    }

    @Test
    fun rarityGroupIdsNeverChange() {
        // Stored in people's switches as "rarity:<id>" once a release has them. Add to this list; never rename or remove.
        assertEquals(
            listOf(
                "holo", "pokemon-ex", "lv-x", "prime", "legend", "pokemon-ex-caps", "break", "pokemon-gx", "pokemon-v",
                "double-rare", "shining", "gold-star", "shiny", "shiny-ex", "pikachu", "illustration", "full-art", "alt-art",
                "mega-attack", "special-illustration", "futuristic", "character", "rainbow", "alt-art-secret", "secret",
            ),
            RarityGroups,
        )
        assertEquals("rarity:special-illustration", raritySwitch("special-illustration"))
        assertEquals("special-illustration", rarityGroupOf("rarity:special-illustration"))
        // What was stored before: none of these is a rarity switch.
        for (old in listOf("reverse", "reverse-masterball", "1st-edition", "shadowless", "swsh9tg", "30th-rgb")) assertEquals(null, rarityGroupOf(old))
    }
}
