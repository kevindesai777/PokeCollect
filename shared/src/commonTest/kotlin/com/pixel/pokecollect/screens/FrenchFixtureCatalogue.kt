package com.pixel.pokecollect.screens

import com.pixel.pokecollect.catalogue.CatalogueSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * [FixtureCatalogue] with its expedition and gallery printed in French too, and nothing else: the vintage set, the
 * promos and McDonald's stay English only. Invented like it, but for the species' French names, which are facts.
 */
object FrenchFixtureCatalogue : CatalogueSource {

    const val EXPEDITION_NAME = "Expédition Témoin"

    val names: Map<String, Pair<String, Map<String, String>>> = mapOf(
        FixtureCatalogue.EXPEDITION to (
            EXPEDITION_NAME to mapOf(
                "001" to "Bulbizarre", "002" to "Herbizarre", "003" to "Salamèche", "004" to "Reptincel", "005" to "Carapuce",
                "006" to "Pikachu", "007" to "Évoli", "008" to "Ronflex-ex", "009" to "Notes de Terrain", "010" to "Carte des Sentiers",
                "011" to "Mew", "012" to "Pikachu",
            )
        ),
        FixtureCatalogue.GALLERY to (
            "$EXPEDITION_NAME Galerie" to mapOf("FG01" to "Bulbizarre", "FG02" to "Salamèche", "FG03" to "Carapuce")
        ),
    )

    override suspend fun read(name: String): String = when (name) {
        "index.json" -> JsonObject(
            Json.parseToJsonElement(FixtureCatalogue.read(name)).let { it as JsonObject } +
                ("languages" to JsonArray(listOf(JsonPrimitive("fr")))),
        ).toString()
        "names-fr.json" -> namesFile(names)
        else -> FixtureCatalogue.read(name)
    }

    fun namesFile(names: Map<String, Pair<String, Map<String, String>>>, language: String = "fr"): String = buildJsonObject {
        put("language", language)
        putJsonObject("sets") {
            for ((setId, set) in names) {
                putJsonObject(setId) {
                    put("name", set.first)
                    putJsonObject("cards") { for ((number, name) in set.second) put("$setId-$number", name) }
                }
            }
        }
    }.toString()
}
