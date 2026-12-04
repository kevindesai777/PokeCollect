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
import com.pixel.pokecollect.designsystem.components.SleeveFoil
import com.pixel.pokecollect.designsystem.components.VersionTick
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

private class SampleCard(val name: String, val number: Int, val generation: Int, val types: List<String>)

/** A set's card: [type] is the design system's type name, null for a Trainer. */
private class SetSample(
    val name: String,
    val number: String,
    val rarity: String,
    val type: String?,
    val versions: List<Pair<String, SleeveFoil>>,
    val ticked: List<Boolean>,
)

private val BallReverses = listOf(
    "Normal" to SleeveFoil.Plain,
    "Reverse" to SleeveFoil.Reverse,
    "Poké" to SleeveFoil.PokeBall,
    "Master" to SleeveFoil.MasterBall,
)

private val setSamples = listOf(
    SetSample("Bulbasaur", "001/165", "Common", "grass", BallReverses, listOf(true, false, true, false)),
    SetSample("Charmander", "004/165", "Common", "fire", BallReverses, listOf(false, false, false, false)),
    SetSample("Mew ex", "151/165", "Double rare", "psychic", listOf("Holo" to SleeveFoil.Holo), listOf(true)),
    SetSample("Erika's Invitation", "160/165", "Uncommon", null, listOf("Normal" to SleeveFoil.Plain, "Reverse" to SleeveFoil.Reverse), listOf(false, true)),
)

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
        "One card in a challenge's list. The Dex Challenge's row is one checkbox: its dex circle, name, " +
            "generation, types and tick box. A set's row has the card's thumbnail where the circle is and a sleeve " +
            "per version, or one tick box when the set counts each card once. The app passes a sprite or an image when it has one; the catalogue never shows either.",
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
        "For a set",
        "The same row for a set's cards, with its own parameters: the thumbnail (a PokeCollectCardImage, " +
            "dimmed until a version is ticked), the name, the number as printed and the rarity in mono, then a " +
            "version sleeve for each version. The sleeves tick; a tap anywhere else opens the card page. A screen " +
            "reader hears a button named by the text, then each sleeve as a checkbox.",
    ) {
        var opened by remember { mutableStateOf<String?>(null) }
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            setSamples.forEach { card ->
                val ticked = remember { mutableStateListOf(*card.ticked.toTypedArray()) }
                PokeCollectCardRow(
                    name = card.name,
                    number = card.number,
                    rarity = card.rarity,
                    type = card.type,
                    versions = card.versions.mapIndexed { i, (label, foil) -> VersionTick(label, foil, ticked[i]) { ticked[i] = it } },
                    onClick = { opened = card.name },
                )
            }
            Text(
                opened?.let { "Opened: $it" } ?: "Tap a row outside its sleeves to open it.",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
    Section(
        "For a set, each card once",
        "A set tracked at the Set level counts a card once, whatever its version: the row has one tick box at " +
            "the end instead of the sleeves, as on the Dex row. The box ticks (48 dp touch target); a tap anywhere " +
            "else opens the card page. A screen reader hears a button named by the text, then a checkbox named by " +
            "the card.",
    ) {
        var opened by remember { mutableStateOf<String?>(null) }
        val caught = remember { mutableStateListOf(*setSamples.map { it.ticked.any { t -> t } }.toTypedArray()) }
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            setSamples.forEachIndexed { i, card ->
                PokeCollectCardRow(
                    name = card.name,
                    number = card.number,
                    rarity = card.rarity,
                    type = card.type,
                    caught = caught[i],
                    onCaughtChange = { caught[i] = it },
                    onClick = { opened = card.name },
                )
            }
            Text(
                opened?.let { "Opened: $it" } ?: "Tap a row outside its tick box to open it.",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
    Section(
        "Thumbnail and circle",
        "The thumbnail is as wide as the circle (56 dp), so both rows' text starts in the same place.",
    ) {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PokeCollectCardRow("Pikachu", 25, 1, listOf("electric"), caught = true, onCaughtChange = {})
            PokeCollectCardRow(
                name = "Pikachu",
                number = "025/165",
                rarity = "Common",
                type = "electric",
                versions = listOf(VersionTick("Normal", SleeveFoil.Plain, true) {}, VersionTick("Reverse", SleeveFoil.Reverse, false) {}),
                onClick = {},
            )
        }
    }
    Section(
        "Motion",
        "A row can take a CardRowMotion: the catch effects. The row still draws itself; the motion says, frame " +
            "by frame, where the card is, its fill, the circle's size, and what to draw behind and over the " +
            "content. Tick the first row, or a version on the second: a set's row plays on every version ticked " +
            "(ticks is how many are), and its thumbnail is what fills and pops. All 18 are under Animations.",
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
            // A set's row: the effect plays on every version ticked. The thumbnail fills at the peak
            // of the first; later ones leave it filled.
            val versions = listOf("Normal" to SleeveFoil.Plain, "Reverse" to SleeveFoil.Reverse, "Poké" to SleeveFoil.PokeBall, "Master" to SleeveFoil.MasterBall)
            val ticked = remember { mutableStateListOf(false, false, false, false) }
            PokeCollectCardRow(
                name = "Charmander",
                number = "004/165",
                rarity = "Common",
                type = "fire",
                versions = versions.mapIndexed { i, (label, foil) -> VersionTick(label, foil, ticked[i]) { ticked[i] = it } },
                onClick = {},
                motion = rememberCatchEffectPlayer("sample-004", ticked.count { it }, "fire", null),
            )
            Text(
                "PokeCollectCardRow(…, motion = rememberCatchEffectPlayer(cardId, ticks, type1, type2))",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
}
