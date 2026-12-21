package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CardCategory
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.SetKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The rows of the bulk tick screen and what they add (Kevin, 2026-12-18 and 12-21): rows from each set's own data,
 * "Versions" for every kind beside the cards' own prints, and never an untick.
 */
class BulkTickTest {

    private fun set(id: String, kind: SetKind = SetKind.Main, parent: String? = null) = CardSet(
        id = id, eraId = "sv", serie = "sv", name = if (parent == null) "Test Set" else "Test Set Trainer Gallery", code = null,
        kind = kind, parentSetId = parent, releaseDate = "2024-01-01", printedTotal = 100, cardCount = 0, masterCount = 0,
        aliases = emptyList(), totals = emptyMap(),
    )

    private val main = set("t1")
    private val gallery = set("t1tg", SetKind.Subset, parent = "t1")

    private fun card(number: String, rarity: String?, vararg kinds: String, setId: String = "t1", group: String? = null): CatalogueCard {
        val id = "$setId-$number"
        return CatalogueCard(
            id = id, setId = setId, fromSetId = null, number = number, sortKey = number.filter(Char::isDigit).toIntOrNull() ?: 0,
            printedNumber = null, name = "Card $number", suffix = null, rarity = rarity, category = CardCategory.Pokemon,
            types = listOf("grass"), subtype = null, dexIds = emptyList(), illustrator = null,
            versions = kinds.map { CatalogueVersion("$id:$it", id, setId, it, rarityGroup = group) },
        )
    }

    private val cards = listOf(
        card("1", "Common", "normal", "reverse-pokeball", "reverse-energy"),
        card("2", "Common", "normal", "reverse-energy"),
        card("3", "Uncommon", "normal", "reverse"),
        card("4", "Holo Rare", "holo", "reverse"),
        card("5", "ACE SPEC Rare", "normal"),
        card("6", "Illustration Rare", "holo", group = "illustration"),
        card("7", "Secret Rare", "holo", group = "secret"),
        card("TG1", "Trainer Gallery Rare Holo", "holo", setId = "t1tg"),
    )

    private fun pieces(ticks: Set<String> = emptySet(), level: ChallengeLevel = ChallengeLevel.Master, off: Set<String> = emptySet()) =
        bulkPieces(main, listOf(gallery), cards, ticks, level, switchedOffAt(level, off))

    @Test
    fun theRowsComeFromTheSetsOwnRaritiesThenItsGroupsAndSubsets() {
        assertEquals(
            listOf(
                "rarity:Common", "rarity:Uncommon", "rarity:Holo Rare", "rarity:ACE SPEC Rare", "group:illustration", "group:secret",
                "subset:t1tg", "kind:reverse", "kind:reverse-pokeball", "kind:reverse-energy",
            ),
            pieces().map { it.key },
        )
        val commons = pieces().first()
        assertEquals(BulkBox.Cards, commons.box)
        assertEquals(2, commons.cards)
        assertEquals(listOf("t1-1:normal", "t1-2:normal"), commons.versions.map { it.id }, "each card's own print")
    }

    @Test
    fun onlyWhatTheChallengeCountsIsOffered() {
        val keys = pieces(off = setOf("rarity:secret", "t1tg", "reverse-pokeball")).map { it.key }
        assertFalse("group:secret" in keys)
        assertFalse("subset:t1tg" in keys)
        assertFalse("kind:reverse-pokeball" in keys)
        assertTrue("kind:reverse-energy" in keys)
    }

    @Test
    fun theSetLevelHasNoVersions() {
        val pieces = pieces(level = ChallengeLevel.Set)
        assertTrue(pieces.none { it.box == BulkBox.Versions })
        assertEquals(7, pieces.size)
    }

    @Test
    fun aVersionsRowTicksOneKindOnEveryCardThatHasItBesideItsOwnPrint() {
        val energy = pieces().single { it.key == "kind:reverse-energy" }
        assertEquals(BulkBox.Versions, energy.box)
        assertEquals(listOf("t1-1:reverse-energy", "t1-2:reverse-energy"), energy.versions.map { it.id })
        assertEquals(2, energy.cards)
    }

    /** Southern Islands, the Wizards, Nintendo and BW promos: a reverse that is a card's only print is the card. */
    @Test
    fun aReverseThatIsACardsOnlyPrintIsInCards() {
        val onlyReverse = listOf(card("1", "Rare", "reverse"), card("2", "Rare", "normal", "reverse"))
        val pieces = bulkPieces(main, emptyList(), onlyReverse, emptySet(), ChallengeLevel.Master, emptySet())
        assertEquals(listOf("t1-1:reverse", "t1-2:normal"), pieces.single { it.box == BulkBox.Cards }.versions.map { it.id })
        assertEquals(listOf("t1-2:reverse"), pieces.single { it.box == BulkBox.Versions }.versions.map { it.id })
    }

    /** Base to Neo: "Cards" ticks the Unlimited print, and the editions are versions, before the reverses. */
    @Test
    fun editionsAreVersions() {
        val base = listOf(card("1", "Common", "normal", "shadowless", "1st-edition"), card("2", "Holo Rare", "holo", "1st-edition", group = "holo"))
        val pieces = bulkPieces(main, emptyList(), base, emptySet(), ChallengeLevel.Master, emptySet())
        assertEquals(listOf("rarity:Common", "group:holo", "kind:shadowless", "kind:1st-edition"), pieces.map { it.key })
        assertEquals(listOf("t1-1:normal"), pieces.first().versions.map { it.id })
        assertEquals(2, pieces.single { it.key == "kind:1st-edition" }.cards)
    }

    @Test
    fun atMasterOnlyWhatIsntTickedIsAddedAndNothingIsUnticked() {
        val ticks = setOf("t1-1:normal", "t1-1:reverse-energy")
        val pieces = pieces(ticks)
        val chosen = pieces.filter { it.key == "rarity:Common" || it.key == "kind:reverse-energy" }
        assertEquals(listOf("t1-2:normal", "t1-2:reverse-energy"), bulkAdds(chosen, cards, ticks, ChallengeLevel.Master, emptySet()).map { it.id })
        assertEquals(1, pieces.first { it.key == "rarity:Common" }.ticked)
    }

    /** At the Set level a card counts once any counted version is ticked: one with its reverse ticked counts already. */
    @Test
    fun atTheSetLevelACardThatCountsAlreadyIsntTickedAgain() {
        val ticks = setOf("t1-3:reverse")
        val pieces = pieces(ticks, ChallengeLevel.Set)
        val uncommons = pieces.single { it.key == "rarity:Uncommon" }
        assertEquals(1, uncommons.ticked)
        assertTrue(uncommons.done)
        val commons = pieces.single { it.key == "rarity:Common" }
        assertEquals(listOf("t1-1:normal", "t1-2:normal"), bulkAdds(listOf(commons, uncommons), cards, ticks, ChallengeLevel.Set, emptySet()).map { it.id })
    }

    @Test
    fun aRowAllTickedIsDone() {
        val ticks = setOf("t1-1:reverse-energy", "t1-2:reverse-energy")
        assertTrue(pieces(ticks).single { it.key == "kind:reverse-energy" }.done)
        assertFalse(pieces(ticks).single { it.key == "kind:reverse-pokeball" }.done)
    }

    /** Promos and XY Vivillon: a second print of the card's own kind is one row, not "Holos". */
    @Test
    fun secondPrintsOfACardsOwnKindAreOneRow() {
        val promos = listOf(
            CatalogueCard(
                id = "t1-13", setId = "t1", fromSetId = null, number = "13", sortKey = 13, printedNumber = null, name = "Minccino",
                suffix = null, rarity = "Promo", category = CardCategory.Pokemon, types = listOf("colorless"), subtype = null,
                dexIds = emptyList(), illustrator = null,
                versions = listOf(
                    CatalogueVersion("t1-13:holo-cosmos", "t1-13", "t1", "holo"),
                    CatalogueVersion("t1-13:holo-cracked-ice", "t1-13", "t1", "holo"),
                ),
            ),
            card("14", "Promo", "normal", "holo"),
        )
        val pieces = bulkPieces(main, emptyList(), promos, emptySet(), ChallengeLevel.Master, emptySet())
        assertEquals(listOf("rarity:Promo", "second-prints"), pieces.map { it.key })
        assertEquals(listOf("t1-13:holo-cosmos", "t1-14:normal"), pieces.first().versions.map { it.id })
        assertEquals(listOf("t1-13:holo-cracked-ice", "t1-14:holo"), pieces.last().versions.map { it.id })
        assertEquals(BulkPieceOf.SecondPrints, pieces.last().of)
    }

    /** The Set level ignores Master's switches (any edition or pattern is the card there) but keeps the rest. */
    @Test
    fun theSetLevelKeepsItsOwnSwitches() {
        val keys = pieces(level = ChallengeLevel.Set, off = setOf("rarity:secret", "t1tg", "reverse-pokeball")).map { it.key }
        assertEquals(listOf("rarity:Common", "rarity:Uncommon", "rarity:Holo Rare", "rarity:ACE SPEC Rare", "group:illustration"), keys)
    }

    @Test
    fun completeIsEverythingCountedTicked() {
        val all = cards.flatMap { it.versions }.mapTo(HashSet()) { it.id }
        assertTrue(isComplete(cards, all, ChallengeLevel.Master, emptySet()))
        assertFalse(isComplete(cards, all - "t1-1:reverse-energy", ChallengeLevel.Master, emptySet()))
        assertTrue(isComplete(cards, all - "t1-1:reverse-energy", ChallengeLevel.Set, emptySet()), "the card counts by its own print")
        assertFalse(isComplete(cards, emptySet(), ChallengeLevel.Set, emptySet()))
    }
}
