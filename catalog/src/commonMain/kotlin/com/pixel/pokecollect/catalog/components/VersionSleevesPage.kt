package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.PokeCollectCardImage
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow
import com.pixel.pokecollect.designsystem.components.PokeCollectVersionSleeve
import com.pixel.pokecollect.designsystem.components.SleeveFoil
import com.pixel.pokecollect.designsystem.components.SleeveSize
import com.pixel.pokecollect.designsystem.components.VersionTick
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

/** Each foil with the label a screen would give it, and the version kind it stands for in the catalogue data. */
private val foils = listOf(
    Triple(SleeveFoil.Plain, "Normal", "normal"),
    Triple(SleeveFoil.Holo, "Holo", "holo"),
    Triple(SleeveFoil.Reverse, "Reverse", "reverse"),
    Triple(SleeveFoil.PokeBall, "Poké", "reverse-pokeball"),
    Triple(SleeveFoil.MasterBall, "Master", "reverse-masterball"),
    Triple(SleeveFoil.Energy, "Energy", "reverse-energy"),
    Triple(SleeveFoil.DuskBall, "Dusk", "reverse-duskball"),
    Triple(SleeveFoil.LoveBall, "Love", "reverse-loveball"),
    Triple(SleeveFoil.FriendBall, "Friend", "reverse-friendball"),
    Triple(SleeveFoil.QuickBall, "Quick", "reverse-quickball"),
    Triple(SleeveFoil.TeamRocket, "Rocket", "reverse-team-rocket"),
    Triple(SleeveFoil.Ditto, "Ditto", "reverse-peelable-ditto"),
    Triple(SleeveFoil.FirstEdition, "1st Ed", "1st-edition"),
    Triple(SleeveFoil.Shadowless, "Shadowless", "shadowless"),
)

@Composable
internal fun VersionSleevesPage() {
    PageIntro(
        "Version sleeves",
        "One small card sleeve per version of a card, under its name in a set's card row. Each kind of version " +
            "has its own pattern, drawn here, never card art; the label under it says it in words. Tapping one " +
            "ticks that version: the fast reverse-holo entry collectors ask for.",
    )
    Section(
        "States",
        "Ticked: the tick box's green, the pattern in ink, an ink border, a 2 dp shadow and a check. Not yet: a " +
            "dashed outline and a faint pattern in the text colour, so both show on the dark surface. The sleeve " +
            "and its label are one checkbox; pressed, it sinks. Tap these.",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            var off by remember { mutableStateOf(false) }
            Specimen("Not ticked", "dashed · faint pattern") { PokeCollectVersionSleeve("Reverse", SleeveFoil.Reverse, off, { off = it }) }
            var on by remember { mutableStateOf(true) }
            Specimen("Ticked", "Tertiary · 2 dp shadow · check") { PokeCollectVersionSleeve("Reverse", SleeveFoil.Reverse, on, { on = it }) }
        }
    }
    Section(
        "Foils",
        "A closed list, one per version kind in the catalogue (the mono line under each). A kind the app " +
            "doesn't know draws Plain. Tap any of them.",
    ) {
        val ticked = remember { mutableStateListOf(*Array(foils.size) { it % 3 == 0 }) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            foils.forEachIndexed { i, (foil, label, kind) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PokeCollectVersionSleeve(label, foil, ticked[i], { ticked[i] = it })
                        PokeCollectVersionSleeve(label, foil, !ticked[i], { ticked[i] = !it })
                    }
                    Caption(foil.name)
                    Caption(kind)
                }
            }
        }
    }
    Section(
        "The most versions on a card",
        "Four: 211 cards in Prismatic Evolutions (Normal or Holo, Reverse, Poké Ball, Master Ball). Each sleeve " +
            "takes a 46 dp column, 6 dp apart: 202 dp. On a 360 dp phone the row's text column is 228 dp, so " +
            "they fit on one line. This row is as wide as it would be there (328 dp).",
    ) {
        val ticked = remember { mutableStateListOf(true, false, true, false) }
        val labels = listOf("Normal", "Reverse", "Poké", "Master")
        val kinds = listOf(SleeveFoil.Plain, SleeveFoil.Reverse, SleeveFoil.PokeBall, SleeveFoil.MasterBall)
        Box(Modifier.width(328.dp)) {
            PokeCollectCardRow(
                name = "Exeggcute",
                number = "001/131",
                rarity = "Common",
                type = "grass",
                versions = labels.indices.map { i -> VersionTick(labels[i], kinds[i], ticked[i]) { ticked[i] = it } },
                onClick = {},
            )
        }
    }
    Section(
        "A longer label",
        "Labels are one size, 11 sp, never shrunk, so a row's labels share a baseline. A label wider than " +
            "46 dp widens its column, with the sleeve centred over it: Shadowless takes 66 dp. Base Set's " +
            "three versions, at the same 328 dp.",
    ) {
        val ticked = remember { mutableStateListOf(true, true, false) }
        val labels = listOf("Unlim.", "Shadowless", "1st Ed")
        val kinds = listOf(SleeveFoil.Holo, SleeveFoil.Shadowless, SleeveFoil.FirstEdition)
        Box(Modifier.width(328.dp)) {
            PokeCollectCardRow(
                name = "Alakazam",
                number = "1/102",
                rarity = "Holo Rare",
                type = "psychic",
                versions = labels.indices.map { i -> VersionTick(labels[i], kinds[i], ticked[i]) { ticked[i] = it } },
                onClick = {},
            )
        }
    }
    Section(
        "Small: the binder's marks",
        "14 × 20 dp, no label and no check: green is the tick. Under a binder tile they show which versions " +
            "the person has; they don't tap (the tile opens the card). A sketch, not a component: the binder " +
            "tile is the screen's.",
    ) {
        Row(Modifier.widthIn(max = 380.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                Triple("001/131", "grass", listOf(true, false, true, false)),
                Triple("005/131", "grass", listOf(false, false, false, false)),
                Triple("028/131", "fire", listOf(true, true)),
            ).forEach { (number, type, owned) ->
                val kinds = if (owned.size == 4) listOf(SleeveFoil.Plain, SleeveFoil.Reverse, SleeveFoil.PokeBall, SleeveFoil.MasterBall) else listOf(SleeveFoil.Plain, SleeveFoil.Reverse)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PokeCollectCardImage(
                        number,
                        type,
                        Modifier.padding(end = 3.dp, bottom = 3.dp),
                        size = CardImageSize.Tile,
                        missing = owned.none { it },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        kinds.forEachIndexed { i, foil ->
                            PokeCollectVersionSleeve(foil.name, foil, owned[i], onTickedChange = null, size = SleeveSize.Small)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()), color = PokeColors.OnSurfaceVariant)
}

@Composable
private fun Specimen(title: String, spec: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        Text(spec, style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()), color = PokeColors.OnSurfaceVariant)
    }
}
