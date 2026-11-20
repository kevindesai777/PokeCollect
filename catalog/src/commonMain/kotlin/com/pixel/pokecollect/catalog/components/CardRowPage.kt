package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.catcheffects.rememberCatchEffectPlayer
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow
import com.pixel.pokecollect.designsystem.components.PokeCollectDexCircle
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

private class SampleCard(val name: String, val number: Int, val generation: Int, val types: List<String>)

private val samples = listOf(
    SampleCard("Bulbasaur", 1, 1, listOf("grass", "poison")),
    SampleCard("Charmander", 4, 1, listOf("fire")),
    SampleCard("Pikachu", 25, 1, listOf("electric")),
    SampleCard("Mr. Mime", 122, 1, listOf("psychic", "fairy")),
    SampleCard("Crabominable", 740, 7, listOf("fighting", "ice")),
    SampleCard("Pecharunt", 1025, 9, listOf("poison", "ghost")),
)

@Composable
internal fun CardRowPage() {
    PageIntro(
        "Card row",
        "One card in the collection: its dex circle, name, generation, types and tick box. The whole row is " +
            "the checkbox, so a screen reader hears one item named by the row's text. The app passes a sprite " +
            "when it has one; the catalogue never shows sprites.",
    )
    Section(
        "PokeCollectCardRow",
        "Raised, Medium corners, 16 × 12 dp inside, 12 dp between the circle, the text and the tick box. " +
            "Tap a row: caught fills the circle with the first type's colour.",
    ) {
        val caught = remember { mutableStateListOf(false, true, true, false, false, true) }
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            samples.forEachIndexed { i, card ->
                PokeCollectCardRow(
                    name = card.name,
                    number = card.number,
                    generation = card.generation,
                    types = card.types,
                    caught = caught[i],
                    onCaughtChange = { caught[i] = it },
                )
            }
        }
    }
    Section(
        "Dex circle",
        "56 dp. Caught, it's Flat and filled with the type's colour; not yet, a dashed ink outline. Four-digit " +
            "numbers drop from 14 to 12 sp. PokeCollectDexCircle is the same circle on its own, for the heard " +
            "cards until they get a row of their own.",
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            PokeCollectDexCircle(25, "electric", filled = false)
            samples.forEach { PokeCollectDexCircle(it.number, it.types.first(), filled = true) }
        }
    }
    Section(
        "Motion",
        "A row can take a CardRowMotion: the catch effects. The row still draws itself; the motion says, frame " +
            "by frame, where the card is, its fill, the circle's size, and what to draw behind and over the " +
            "content. Tick this one. All 18 are under Animations.",
    ) {
        var caught by remember { mutableStateOf(false) }
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PokeCollectCardRow(
                name = "Charmander",
                number = 4,
                generation = 1,
                types = listOf("fire"),
                caught = caught,
                onCaughtChange = { caught = it },
                motion = rememberCatchEffectPlayer(4, caught, "fire", null),
            )
            Text(
                "PokeCollectCardRow(…, motion = rememberCatchEffectPlayer(id, caught, type1, type2))",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
}
