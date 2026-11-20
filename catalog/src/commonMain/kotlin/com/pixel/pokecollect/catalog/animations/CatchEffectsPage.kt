package com.pixel.pokecollect.catalog.animations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.catcheffects.EffectClock
import com.pixel.pokecollect.designsystem.catcheffects.LocalEffectClock
import com.pixel.pokecollect.designsystem.catcheffects.rememberCatchEffectPlayer
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow
import com.pixel.pokecollect.designsystem.components.PokeCollectSegmentedControl
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class Speed(val label: String, val value: Float)

private val Speeds = listOf(Speed("1×", 1f), Speed("0.5×", 0.5f), Speed("0.25×", 0.25f), Speed("0.1×", 0.1f))

@Composable
internal fun CatchEffectsPage() {
    val clock = remember { EffectClock() }
    val caught = remember { mutableStateListOf(*Array(EffectCards.size) { false }) }
    val scope = rememberCoroutineScope()
    var speed by remember { mutableIntStateOf(0) }

    PageIntro(
        "Catch effects",
        "Ticking a card plays an effect for its type, one for each of the 18. They're the apps' own effects: the " +
            "same Kotlin, and the same shader source, which Skia runs as SkSL here and on iOS, and Android " +
            "compiles as AGSL. Tap a card to play it.",
    )
    Section("Playback", "Play every card at once, or slow every effect down.") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PokeCollectButton("Play all", { scope.launch { replayAll(caught) } }, size = ButtonSize.Large)
                PokeCollectButton(
                    "Untick all",
                    { caught.indices.forEach { caught[it] = false } },
                    size = ButtonSize.Large,
                    style = ButtonStyle.Secondary,
                )
            }
            PokeCollectSegmentedControl(Speeds.map { it.label }, speed, {
                speed = it
                clock.speed = Speeds[it].value
            })
        }
    }
    Section(
        "The 18 types",
        "The first card in dex order for each type. A Normal card with a second type plays that type: Pidgey plays " +
            "flying.",
    ) {
        CompositionLocalProvider(LocalEffectClock provides clock) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 760.dp) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    EffectCards.indices.chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { i ->
                                val card = EffectCards[i]
                                PokeCollectCardRow(
                                    name = card.name,
                                    number = card.number,
                                    generation = card.generation,
                                    types = card.types,
                                    caught = caught[i],
                                    onCaughtChange = { caught[i] = it },
                                    modifier = Modifier.weight(1f),
                                    motion = rememberCatchEffectPlayer(card.number, caught[i], card.types[0], card.types.getOrNull(1)),
                                )
                            }
                            // An odd last card keeps its column's width.
                            repeat(columns - row.size) { Row(Modifier.weight(1f)) {} }
                        }
                    }
                }
            }
        }
    }
}

/** Unticks every card, waits for each player to see it (or the tick isn't a change), then ticks them all. */
private suspend fun replayAll(caught: SnapshotStateList<Boolean>) {
    for (i in caught.indices) caught[i] = false
    delay(100)
    for (i in caught.indices) caught[i] = true
}
