package com.pixel.pokecollect.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.pixel.pokecollect.data.PokemonWithCollection
import com.pixel.pokecollect.designsystem.catcheffects.rememberCatchEffectPlayer
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow

/**
 * One card in a list, as the design system's card row. Ticking it plays the catch effect for its
 * type (the design system's catcheffects), if that's on: the effect player is the row's motion.
 */
@Composable
internal fun PokemonRow(entry: PokemonWithCollection, onCaughtChange: (Boolean) -> Unit) {
    val p = entry.pokemon
    val sprite by rememberSprite(p.id)
    PokeCollectCardRow(
        name = p.name,
        number = p.id,
        generation = p.generation,
        types = listOfNotNull(p.type1, p.type2),
        caught = entry.caught,
        onCaughtChange = onCaughtChange,
        sprite = sprite,
        motion = rememberCatchEffectPlayer(p.id, entry.caught, p.type1, p.type2),
    )
}
