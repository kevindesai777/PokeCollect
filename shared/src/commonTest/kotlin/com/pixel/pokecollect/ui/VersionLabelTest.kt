package com.pixel.pokecollect.ui

import com.pixel.pokecollect.catalogue.CatalogueFiles
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.catalogueFileText
import kotlin.test.Test
import kotlin.test.assertEquals

/** Two versions of the same kind on one card get the foil or stamp in their ID as their label. */
class VersionLabelTest {

    private fun version(key: String, kind: String, card: String = "bwp-BW13") = CatalogueVersion("$card:$key", card, card.substringBefore('-'), kind)

    private fun labels(vararg versions: CatalogueVersion): List<Pair<String, String>> =
        versions.toList().let { all -> all.map { versionLabel(it, all).let { label -> label.short to label.long } } }

    @Test
    fun oneVersionPerKindKeepsTheKindsLabels() {
        assertEquals(
            listOf("Normal" to "Normal", "Reverse" to "Reverse holo"),
            labels(version("normal", "normal", "bw1-1"), version("reverse", "reverse", "bw1-1")),
        )
        // A promo whose only print is Cosmos: nothing to tell apart.
        assertEquals(listOf("Holo" to "Holo"), labels(version("holo-cosmos", "holo", "bwp-BW09")))
        // A holo whose ID says otherwise: it shipped as a non-holo, and the ID stays for the ticks on it.
        assertEquals(listOf("Holo" to "Holo"), labels(version("normal", "holo", "30th-001")))
    }

    @Test
    fun twoHolosAreToldApartByTheirFoil() {
        assertEquals(
            listOf("Cosmos" to "Cosmos holo", "Cracked" to "Cracked Ice holo"),
            labels(version("holo-cosmos", "holo"), version("holo-cracked-ice", "holo")),
        )
        assertEquals(
            listOf("Cosmos" to "Cosmos holo", "Tinsel" to "Tinsel holo"),
            labels(version("holo-cosmos", "holo", "bwp-BW80"), version("holo-tinsel", "holo", "bwp-BW80")),
        )
    }

    @Test
    fun thePlainOneStaysHolo() {
        assertEquals(
            listOf("Holo" to "Holo", "Cosmos" to "Cosmos holo"),
            labels(version("holo", "holo", "svp-012"), version("holo-cosmos", "holo", "svp-012")),
        )
    }

    @Test
    fun aSecondArtworkIsNamed() {
        // XY 17 Vivillon: Meadow (the plain print) and High Plains, each holo and reverse.
        assertEquals(
            listOf("Holo" to "Holo", "Plains" to "High Plains holo", "Reverse" to "Reverse holo",
                "Plains" to "High Plains reverse holo"),
            labels(version("holo", "holo", "xy1-17"), version("holo+high-plains", "holo", "xy1-17"),
                version("reverse", "reverse", "xy1-17"), version("reverse+high-plains", "reverse", "xy1-17")),
        )
    }

    @Test
    fun stampsWhenThatIsAllThatDiffers() {
        assertEquals(
            listOf("Asia" to "Asia 2023–24", "Rewards" to "Player Rewards"),
            labels(
                version("normal+asia-2023-24", "normal", "svp-101"),
                version("normal+player-rewards-program", "normal", "svp-101"),
            ),
        )
        // A finish the list doesn't name still reads: its words, the first on the sleeve.
        assertEquals(
            listOf("Holo" to "Holo", "Sheen" to "Sheen Glow holo"),
            labels(version("holo", "holo", "x-1"), version("holo-sheen-glow", "holo", "x-1")),
        )
    }

    @Test
    fun everyCardInTheCatalogueGetsDistinctLabels() {
        // Every card with two versions of a kind: 29 on 2026-12-13 (SV and SWSH promos with a Cosmos print, BW13,
        // BW25, BW34, BW80, SVP 101, HGSS10-11 Latias and Latios, Cosmos and Cracked Ice, XY 17 Vivillon's two
        // wing patterns, and seven SM promos with a Sequin print beside their holo).
        val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        val twins = cards.filter { card -> card.versions.groupBy { it.kind }.any { it.value.size > 1 } }
        for (card in twins) {
            val shown = card.versions.map { versionLabel(it, card.versions) }
            // A sleeve is its foil pattern and its word: Vivillon's two "Plains" sleeves are a holo and a reverse.
            assertEquals(shown.size, shown.map { it.foil to it.short }.toSet().size, "${card.id}'s sleeves: ${shown.map { it.short }}")
            assertEquals(shown.size, shown.map { it.long }.toSet().size, "${card.id}'s rows: ${shown.map { it.long }}")
        }
        assertEquals(29, twins.size)
    }
}
