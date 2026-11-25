package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.pixel.pokecollect.designsystem.components.PokeCollectVersionChip
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

/** What a card's versions look like, by the kind of card. */
private class VersionSet(val kind: String, val labels: List<String>, val ticked: List<Boolean>)

private val versionSets = listOf(
    VersionSet("A common or uncommon", listOf("Normal", "Reverse"), listOf(true, false)),
    VersionSet("A holo rare", listOf("Holo", "Reverse"), listOf(false, true)),
    VersionSet("An ex or an illustration rare: one version", listOf("Holo"), listOf(true)),
    VersionSet("A set with ball reverses (151, Prismatic Evolutions)", listOf("Normal", "Reverse", "Poké Ball", "Master Ball"), listOf(true, true, false, false)),
)

@Composable
internal fun VersionChipsPage() {
    PageIntro(
        "Version chips",
        "One chip per version of a card: Normal, Holo, Reverse, Poké Ball, Master Ball. Tapping one ticks that " +
            "version, the fast reverse-holo entry collectors ask for. The label is shown as given; a screen " +
            "reader hears a checkbox named by it.",
    )
    Section(
        "States",
        "Through pressableBox(), like every tappable box: it sinks when pressed. Ticked, it's green with a tick " +
            "and stays sunk, like a pressed key; not yet, the surface colour with a dashed ring (the Missing " +
            "mark). Tap these.",
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            itemVerticalAlignment = Alignment.Top,
        ) {
            var off by remember { mutableStateOf(false) }
            Specimen("Not ticked", "Surface · Raised · dashed ring", "The version isn't in the collection yet.") {
                PokeCollectVersionChip("Reverse", off, { off = it })
            }
            var on by remember { mutableStateOf(true) }
            Specimen("Ticked", "Tertiary · sunk · tick", "Green, like a ticked box: the person has this one.") {
                PokeCollectVersionChip("Reverse", on, { on = it })
            }
        }
    }
    Section(
        "Size",
        "32 dp tall, 14 sp labels, Small corners: denser than the 40 dp small controls, because a card row holds " +
            "up to four. Compose still gives each a 48 dp touch target. The mark keeps its 16 dp either way, so " +
            "ticking one never moves the chips beside it.",
    ) {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            versionSets.forEach { set ->
                val ticked = remember { mutableStateListOf(*set.ticked.toTypedArray()) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(set.kind, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        set.labels.forEachIndexed { i, label ->
                            PokeCollectVersionChip(label, ticked[i], { ticked[i] = it })
                        }
                    }
                }
            }
            Text(
                "PokeCollectVersionChip(label, ticked, onTickedChange)",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        Text(spec, style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()), color = PokeColors.OnSurfaceVariant)
        Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}
