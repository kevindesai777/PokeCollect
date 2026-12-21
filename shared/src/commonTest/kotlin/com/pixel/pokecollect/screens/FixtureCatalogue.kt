package com.pixel.pokecollect.screens

import com.pixel.pokecollect.catalogue.CatalogueSource
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * A small catalogue for the screens' tests, in the bundled catalogue's file format. **Invented**: the sets, numbers,
 * rarities, prints and illustrators are made up, never taken from the real catalogue, which is private (Kevin,
 * 2026-12-21). The cards carry real species names and dex numbers, which are facts and already public in pokemon.json.
 *
 * It has what the screens need to show: a main set with regular rarities, rarity groups past its number and a subset;
 * a vintage set with 1st Edition and Shadowless prints; a promo set where a reverse is a card's only print; a set with
 * no rarities (McDonald's); three illustrators, one card credited to two of them. [FixtureCatalogueTest] checks that
 * it still parses and still has each of those.
 *
 * Its counts are worked out from the cards, so a card added here can't leave the index wrong.
 */
object FixtureCatalogue : CatalogueSource {

    const val VERSION = "fixture.1"

    /** The main set most tests track. */
    const val EXPEDITION = "fx1"
    const val EXPEDITION_NAME = "Fixture Expedition"
    const val GALLERY = "fx1g"
    const val CLASSIC = "fx2"
    const val PROMOS = "fxp"
    const val MCDONALDS = "fxm"

    private class Card(
        val number: String,
        val name: String,
        val rarity: String?,
        val versions: List<String>,
        val dex: Int? = null,
        val type: String? = null,
        val group: String? = null,
        val suffix: String? = null,
        val category: String = "pokemon",
        val illustrators: List<String> = listOf("ada-fixture"),
    )

    private class FixtureSet(
        val id: String,
        val era: String,
        val name: String,
        val code: String?,
        val kind: String,
        val released: String,
        val printedTotal: Int,
        val cards: List<Card>,
        val parent: String? = null,
    )

    private val illustrators = mapOf(
        "ada-fixture" to "Ada Fixture",
        "ben-fixture" to "Ben Fixture",
        "cy-sample" to "Cy Sample",
    )

    private val eras = listOf(
        Triple("fixture-vintage", "Vintage Fixtures", 1),
        Triple("fixture-modern", "Modern Fixtures", 2),
    )

    private val sets = listOf(
        FixtureSet(
            EXPEDITION, "fixture-modern", EXPEDITION_NAME, "FXE", "main", "2026-03-06", printedTotal = 10,
            cards = listOf(
                Card("001", "Bulbasaur", "Common", listOf("normal", "reverse"), 1, "grass"),
                Card("002", "Ivysaur", "Uncommon", listOf("normal", "reverse"), 2, "grass"),
                Card("003", "Charmander", "Common", listOf("normal", "reverse"), 4, "fire", illustrators = listOf("ben-fixture")),
                Card("004", "Charmeleon", "Uncommon", listOf("normal", "reverse"), 5, "fire", illustrators = listOf("ben-fixture")),
                Card("005", "Squirtle", "Common", listOf("normal", "reverse"), 7, "water", illustrators = listOf("cy-sample")),
                Card("006", "Pikachu", "Common", listOf("normal", "reverse"), 25, "lightning", illustrators = listOf("cy-sample")),
                Card("007", "Eevee", "Rare", listOf("holo", "reverse"), 133, "colorless"),
                Card("008", "Snorlax ex", "Double Rare", listOf("holo"), 143, "colorless", group = "double-rare", suffix = "ex", illustrators = listOf("ben-fixture")),
                Card("009", "Field Notes", "Common", listOf("normal", "reverse"), category = "trainer", illustrators = emptyList()),
                Card("010", "Trail Map", "Uncommon", listOf("normal", "reverse"), category = "trainer", illustrators = emptyList()),
                Card("011", "Mew", "Illustration Rare", listOf("holo"), 151, "psychic", group = "illustration", illustrators = listOf("cy-sample")),
                Card("012", "Pikachu", "Hyper Rare", listOf("holo"), 25, "lightning", group = "secret", illustrators = listOf("ada-fixture", "ben-fixture")),
            ),
        ),
        FixtureSet(
            GALLERY, "fixture-modern", "Fixture Expedition Gallery", "FXE:G", "subset", "2026-03-06", printedTotal = 3,
            parent = EXPEDITION,
            cards = listOf(
                Card("FG01", "Bulbasaur", "Rare", listOf("holo"), 1, "grass", illustrators = listOf("ben-fixture")),
                Card("FG02", "Charmander", "Rare", listOf("holo"), 4, "fire", illustrators = listOf("cy-sample")),
                Card("FG03", "Squirtle", "Rare", listOf("holo"), 7, "water"),
            ),
        ),
        FixtureSet(
            CLASSIC, "fixture-vintage", "Fixture Classic", "FXC", "main", "1999-06-16", printedTotal = 4,
            cards = listOf(
                Card("1", "Gyarados", "Rare", listOf("1st-edition", "shadowless", "holo"), 130, "water", group = "holo"),
                Card("2", "Pidgey", "Common", listOf("1st-edition", "shadowless", "normal"), 16, "colorless"),
                Card("3", "Rattata", "Common", listOf("1st-edition", "shadowless", "normal"), 19, "colorless", illustrators = listOf("ben-fixture")),
                Card("4", "Abra", "Uncommon", listOf("1st-edition", "shadowless", "normal"), 63, "psychic", illustrators = listOf("cy-sample")),
            ),
        ),
        FixtureSet(
            PROMOS, "fixture-modern", "Fixture Promos", null, "promo", "2026-01-23", printedTotal = 3,
            cards = listOf(
                Card("FP01", "Meowth", "Promo", listOf("reverse"), 52, "colorless"),
                Card("FP02", "Psyduck", "Promo", listOf("holo"), 54, "water", illustrators = listOf("ben-fixture")),
                Card("FP03", "Jigglypuff", "Promo", listOf("holo", "holo-cosmos"), 39, "colorless", illustrators = listOf("cy-sample")),
            ),
        ),
        FixtureSet(
            MCDONALDS, "fixture-modern", "Fixture McDonald's", null, "mcdonalds", "2025-08-12", printedTotal = 3,
            cards = listOf(
                Card("1", "Chikorita", null, listOf("normal"), 152, "grass"),
                Card("2", "Cyndaquil", null, listOf("normal"), 155, "fire"),
                Card("3", "Totodile", null, listOf("normal"), 158, "water"),
            ),
        ),
    )

    private val files: Map<String, String> by lazy {
        sets.associate { "${it.id}.json" to setFile(it).toString() } + ("index.json" to index().toString())
    }

    override suspend fun read(name: String): String = files[name] ?: error("The fixture catalogue has no $name")

    private fun index(): JsonObject = buildJsonObject {
        put("version", VERSION)
        putJsonArray("eras") {
            for ((id, name, order) in eras) add(buildJsonObject { put("id", id); put("name", name); put("order", order) })
        }
        putJsonArray("sets") {
            for (set in sets) {
                add(
                    buildJsonObject {
                        put("id", set.id)
                        put("era", set.era)
                        put("serie", "fixture")
                        put("name", set.name)
                        set.code?.let { put("code", it) }
                        put("kind", set.kind)
                        set.parent?.let { put("parent", it) }
                        put("released", set.released)
                        put("printedTotal", set.printedTotal)
                        put("cards", set.cards.size)
                        putJsonObject("versions") {
                            set.cards.flatMap { it.versions }.groupingBy { it }.eachCount().forEach { (kind, n) -> put(kind, n) }
                        }
                        put("master", set.cards.sumOf { it.versions.size })
                    },
                )
            }
        }
        putJsonArray("illustrators") {
            for ((id, name) in illustrators) add(buildJsonObject { put("id", id); put("name", name) })
        }
    }

    private fun setFile(set: FixtureSet): JsonObject = buildJsonObject {
        put("set", set.id)
        putJsonArray("cards") {
            set.cards.forEachIndexed { i, card ->
                add(
                    buildJsonObject {
                        put("number", card.number)
                        put("sort", i + 1)
                        put("printed", "${card.number}/${set.printedTotal.toString().padStart(card.number.length, '0')}")
                        put("name", card.name)
                        card.suffix?.let { put("suffix", it) }
                        card.rarity?.let { put("rarity", it) }
                        card.group?.let { put("group", it) }
                        put("category", card.category)
                        putJsonArray("types") { card.type?.let { add(it) } }
                        putJsonArray("dex") { card.dex?.let { add(it) } }
                        if (card.illustrators.isNotEmpty()) {
                            put("illustrator", card.illustrators.joinToString(" & ") { illustrators.getValue(it) })
                            putJsonArray("illustrators") { card.illustrators.forEach { add(it) } }
                        }
                        putJsonObject("versions") { card.versions.forEach { put(it, it) } }
                    },
                )
            }
        }
    }
}
