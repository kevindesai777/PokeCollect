package com.pixel.pokecollect.images

import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueFiles
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.catalogue.catalogueFileText
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which TCGdex folder each card's image URL uses, on the real catalogue (paths checked with curl 2026-12-03). */
class TcgdexAssetsTest {

    private val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))
    private val setsById = index.sets.associateBy { it.id }
    private val subsets = index.sets.filter { it.kind == SetKind.Subset }

    /** The subsets and their parents: every set where a number could clash. */
    private val cards: Map<String, List<CatalogueCard>> =
        (subsets.map { it.id } + subsets.mapNotNull { it.parentSetId } + listOf("sv08.5", "sm3.5", "sm7.5")).distinct()
            .associateWith { id -> CatalogueFiles.parseSet(setsById.getValue(id), catalogueFileText("$id.json")) }

    private fun ownNumbers(setId: String): Set<String> =
        cards[setId].orEmpty().filter { it.fromSetId == null }.mapTo(HashSet()) { it.number }

    private fun card(setId: String, number: String, fromSetId: String? = null): CatalogueCard =
        cards.getValue(setId).single { it.number == number && it.fromSetId == fromSetId }

    private fun folder(card: CatalogueCard): CardSet? = TcgdexAssets.imageFolder(card, setsById, ::ownNumbers)

    private fun url(card: CatalogueCard, high: Boolean = false): String? =
        folder(card)?.let { TcgdexAssets.card(it, card, high) }

    @Test
    fun aCardUsesItsOwnSet() {
        assertEquals("https://assets.tcgdex.net/en/sv/sv08.5/001/low.webp", url(card("sv08.5", "001")))
        assertEquals("https://assets.tcgdex.net/en/sv/sv08.5/001/high.webp", url(card("sv08.5", "001"), high = true))
    }

    @Test
    fun aSubsetCardUsesItsParentsFolder() {
        assertEquals("https://assets.tcgdex.net/en/swsh/swsh9/TG01/low.webp", url(card("swsh9tg", "TG01")))
        assertEquals("https://assets.tcgdex.net/en/swsh/swsh12.5/GG01/low.webp", url(card("swsh12.5gg", "GG01")))
        assertEquals("https://assets.tcgdex.net/en/swsh/swsh4.5/SV001/low.webp", url(card("swsh4.5sv", "SV001")))
        // The Radiant Collection, moved out of Legendary Treasures into TCGdex's own `rc` set (checked with curl
        // 2026-12-13: bw/bw11/RC1 works).
        assertEquals("https://assets.tcgdex.net/en/bw/bw11/RC1/low.webp", url(card("rc", "RC1")))
    }

    @Test
    fun aMovedCardUsesTheSetItIsFiledFrom() {
        // Counts in 30th Celebration, but me/30th/009 is 30th's own 009, a different card.
        val energy = cards.getValue("30th").first { it.fromSetId == "mee" }
        assertEquals("mee", folder(energy)?.id)
        assertEquals("https://assets.tcgdex.net/en/${setsById.getValue("mee").serie}/mee/${energy.number}/low.webp", url(energy))
    }

    @Test
    fun aSubsetNumberedLikeItsParentKeepsItsOwnFolder() {
        // The Classic Collection's 001 is Charizard; me/30th/001 is 30th's Exeggcute.
        assertEquals("30th-c", folder(card("30th-c", "001"))?.id)
    }

    @Test
    fun hiddenFatesShinyVaultKeepsItsOwnFolder() {
        // TCGdex keeps these in sm/sma, not sm/sm115 (OWN_IMAGE_FOLDERS in the catalogue build).
        val sv1 = cards.getValue("sma").first()
        assertEquals("sma", folder(sv1)?.id)
    }

    /** Shining Legends' and Dragon Majesty's English ones are under sm35 and sm75 (checked 2026-12-30). */
    @Test
    fun twoSetsPicturesAreUnderAnotherName() {
        assertEquals("https://assets.tcgdex.net/en/sm/sm35/40/low.webp", url(card("sm3.5", "40")))
        assertEquals("https://assets.tcgdex.net/en/sm/sm75/78/high.webp", url(card("sm7.5", "78"), high = true))
        assertEquals("https://assets.tcgdex.net/en/sm/sm35/logo.webp", TcgdexAssets.logo(setsById.getValue("sm3.5")))
        // No other set's ID is one of those names.
        assertEquals(emptyList(), index.sets.filter { it.id in setOf("sm35", "sm75") })
    }

    @Test
    fun aPicturesOtherAddresses() {
        fun paths(url: String) = TcgdexAssets.addresses(url).map { it.removePrefix("https://assets.tcgdex.net/") }
        val card = card("sv08.5", "001")
        assertEquals(listOf("en/sv/sv08.5/001/low.webp", "en/sv/sv08.5/001/high.webp"), paths(url(card)!!))
        // A small one: English next, so a card with no French picture costs one 404, not two.
        assertEquals(
            listOf("fr/sv/sv08.5/001/low.webp", "en/sv/sv08.5/001/low.webp", "fr/sv/sv08.5/001/high.webp", "en/sv/sv08.5/001/high.webp"),
            paths(TcgdexAssets.card(setsById.getValue("sv08.5"), card, language = CardLanguage.French)),
        )
        // A large one: French at any size before English.
        assertEquals(
            listOf("fr/sv/sv08.5/001/high.webp", "fr/sv/sv08.5/001/low.webp", "en/sv/sv08.5/001/high.webp", "en/sv/sv08.5/001/low.webp"),
            paths(TcgdexAssets.card(setsById.getValue("sv08.5"), card, high = true, language = CardLanguage.French)),
        )
        // Last, the folder named after the ID: 25 and 46, which sm35 lacks, may turn up there.
        assertEquals(
            listOf("en/sm/sm35/25/low.webp", "en/sm/sm35/25/high.webp", "en/sm/sm3.5/25/low.webp", "en/sm/sm3.5/25/high.webp"),
            paths(url(card("sm3.5", "25"))!!),
        )
        // The French logos are in the ID's folder, the English ones in the other: French comes first in both.
        assertEquals(
            listOf("fr/sm/sm75/logo.webp", "fr/sm/sm7.5/logo.webp", "en/sm/sm75/logo.webp", "en/sm/sm7.5/logo.webp"),
            paths(TcgdexAssets.logo(setsById.getValue("sm7.5"), CardLanguage.French)),
        )
    }

    @Test
    fun whichSubsetsBorrowTheirParentsFolder() {
        val borrowing = subsets.associate { subset ->
            subset.id to cards.getValue(subset.id).count { folder(it)?.id == subset.parentSetId }
        }
        // 312 cards with art (TG, GG, SV); the Celebrations Classic Collection's CC numbers find nothing there either way.
        // The RGB Mews are a subset of our own, filed under 30th Celebration (me/30th/R). TCGdex has no Unown images in
        // either folder (ex/ex10/A, ex/exu/A): they show the placeholder.
        assertEquals(
            mapOf(
                "exu" to 28, "swsh4.5sv" to 122, "cel25cc" to 25, "swsh9tg" to 30, "swsh10tg" to 30, "swsh11tg" to 30,
                "swsh12tg" to 30, "swsh12.5gg" to 70, "30th-c" to 0, "30th-rgb" to 3, "rc" to 25, "g1-rc" to 32, "sma" to 0,
            ),
            borrowing,
        )
    }
}
