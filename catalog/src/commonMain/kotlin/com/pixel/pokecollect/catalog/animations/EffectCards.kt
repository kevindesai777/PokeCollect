package com.pixel.pokecollect.catalog.animations

/** A card that plays [type]'s catch effect. */
internal class EffectCard(val type: String, val name: String, val number: Int, val generation: Int, val types: List<String>)

/**
 * One card per type with an effect, in the design system's order (`CatchEffectTypes`): the first
 * in dex order whose effect it is. Normal with a second type plays the second, so Pidgey is the
 * flying card and Rattata the normal one. Names, numbers and types are facts; no sprites here.
 */
internal val EffectCards = listOf(
    EffectCard("normal", "Rattata", 19, 1, listOf("normal")),
    EffectCard("fire", "Charmander", 4, 1, listOf("fire")),
    EffectCard("water", "Squirtle", 7, 1, listOf("water")),
    EffectCard("electric", "Pikachu", 25, 1, listOf("electric")),
    EffectCard("grass", "Bulbasaur", 1, 1, listOf("grass", "poison")),
    EffectCard("ice", "Jynx", 124, 1, listOf("ice", "psychic")),
    EffectCard("fighting", "Mankey", 56, 1, listOf("fighting")),
    EffectCard("poison", "Ekans", 23, 1, listOf("poison")),
    EffectCard("ground", "Sandshrew", 27, 1, listOf("ground")),
    EffectCard("flying", "Pidgey", 16, 1, listOf("normal", "flying")),
    EffectCard("psychic", "Abra", 63, 1, listOf("psychic")),
    EffectCard("bug", "Caterpie", 10, 1, listOf("bug")),
    EffectCard("rock", "Geodude", 74, 1, listOf("rock", "ground")),
    EffectCard("ghost", "Gastly", 92, 1, listOf("ghost", "poison")),
    EffectCard("dragon", "Dratini", 147, 1, listOf("dragon")),
    EffectCard("dark", "Umbreon", 197, 2, listOf("dark")),
    EffectCard("steel", "Steelix", 208, 2, listOf("steel", "ground")),
    EffectCard("fairy", "Clefairy", 35, 1, listOf("fairy")),
)
