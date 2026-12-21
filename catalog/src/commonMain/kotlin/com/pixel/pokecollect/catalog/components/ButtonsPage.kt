package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.FieldAction
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.components.TextFieldStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.spec
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pixel.pokecollect.designsystem.components.PokeCollectSuggestionChip

@Composable
internal fun ButtonsPage() {
    PageIntro(
        "Buttons",
        "A text button with an optional icon. A screen picks a size and a style, and places it; the button " +
            "draws the rest. There is no colour, shape or text-style parameter to reach for.",
    )
    Section("Sizes", "Height, text, icon, corners and elevation all follow the size. Width is the screen's.") {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ButtonSize.entries.forEach { size ->
                Specimen(size.name, size.specLine, size.use) {
                    // The same height for every size, so the labels line up.
                    Box(Modifier.height(64.dp), contentAlignment = Alignment.CenterStart) {
                        PokeCollectButton("Mark 3 caught", {}, size = size, icon = Icons.Default.Check)
                    }
                }
            }
        }
    }
    Section("Styles") {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Specimen("Primary", "PokeColors.Primary", "The action the screen is about.") {
                PokeCollectButton("Say your cards", {}, size = ButtonSize.Large, icon = Icons.Default.Mic)
            }
            Specimen("Secondary", "PokeColors.Surface", "An alternative next to a primary button.") {
                PokeCollectButton("Add a card by name", {}, size = ButtonSize.Large, style = ButtonStyle.Secondary)
            }
            Specimen("Danger", "PokeColors.Error", "Something that can't be undone, once asked: a dialog's Start fresh.") {
                PokeCollectButton("Start fresh", {}, size = ButtonSize.Large, style = ButtonStyle.Danger)
            }
        }
    }
    Section("States", "Press and hold any button on this page: it sinks into its shadow.") {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Specimen("Enabled", null, null) {
                PokeCollectButton("Mark 3 caught", {}, size = ButtonSize.Large, icon = Icons.Default.Check)
            }
            Specimen("Disabled", null, "The page colour, flat, with muted text, in either style. Taps do nothing.") {
                PokeCollectButton("Nothing to add", {}, size = ButtonSize.Large, icon = Icons.Default.Check, enabled = false)
            }
        }
    }
    Section(
        "Suggestion chip",
        "PokeCollectSuggestionChip holds the person's words, not an action's name: Ask's example questions, and " +
            "the other close names under an unsure heard card. Surface, Small corners, Raised, 40 dp tall; it " +
            "sinks when pressed, and a screen reader hears a button. Tap one.",
    ) {
        var picked by remember { mutableStateOf<String?>(null) }
        Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Which Gen 3 cards am I still missing?", "How many fire types do I have?", "Show me the water cards from Gen 1")
                    .forEach { s -> PokeCollectSuggestionChip(s, { picked = s }) }
            }
            PokeCollectCard(style = CardStyle.Caution) {
                Text("Not sure", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Or:", style = MaterialTheme.typography.labelLarge)
                    listOf("Espeon", "Umbreon").forEach { name -> PokeCollectSuggestionChip(name, { picked = name }) }
                }
            }
            Text(
                picked?.let { "Picked: $it" } ?: "Nothing picked yet",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
    Section("In the app") {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Specimen("Start your collection", "Large · 240 dp wide", "The empty collection: the voice flow first, typing second.") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PokeCollectButton("Say your cards", {}, Modifier.width(240.dp), ButtonSize.Large, icon = Icons.Default.Mic)
                    PokeCollectButton("Add a card by name", {}, Modifier.width(240.dp), ButtonSize.Large, ButtonStyle.Secondary)
                }
            }
            Specimen("Mark caught", "Large · full width", "Under the cards heard by voice. Nothing is written until it's tapped.") {
                PokeCollectButton(
                    "Mark 3 caught",
                    {},
                    Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                    ButtonSize.Large,
                    icon = Icons.Default.Check,
                )
            }
            Specimen(
                "In a field or a card",
                "Small",
                "Ask in the search field; Try again on the model card.",
            ) {
                Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    PokeCollectTextField(
                        "",
                        {},
                        "Find a card or ask",
                        style = TextFieldStyle.Search,
                        actions = listOf(FieldAction.Button("Ask") {}),
                    )
                    PokeCollectCard(style = CardStyle.Terminal) {
                        Text(
                            "The model download failed. Try again.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = monoFontFamily()),
                        )
                        PokeCollectButton("Try again", {}, size = ButtonSize.Small)
                    }
                }
            }
        }
    }
}

@Composable
private fun Specimen(title: String, spec: String?, use: String?, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Column(Modifier.widthIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (spec != null) {
                Text(
                    spec,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                    color = PokeColors.OnSurfaceVariant,
                )
            }
            if (use != null) {
                Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
            }
        }
    }
}

private val ButtonSize.specLine: String
    get() = spec.let {
        "${it.height.value.toInt()} dp · ${it.fontSize.value.toInt()} sp · icon ${it.iconSize.value.toInt()} · " +
            "${it.corner} corners · ${it.elevation.name}"
    }

private val ButtonSize.use: String
    get() = when (this) {
        ButtonSize.Small -> "Inside a field or a card: a set's Tick in bulk."
        ButtonSize.Medium -> "Not used by a screen yet."
        ButtonSize.Large -> "A screen's main action."
    }
