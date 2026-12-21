package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.IconButtonStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.PokeCollectIconTile
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectSection
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun CardsPage() {
    PageIntro(
        "Cards and sections",
        "A card is a box of content, full width. Its children stack 12 dp apart. Text inside takes the card's " +
            "colours, so a screen never sets a colour on a card's text.",
    )
    Section(
        "Styles",
        "The style picks the fill, the elevation and the room inside. The text below each title is " +
            "LocalMutedContentColor: grey on black, white on blue.",
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            CardStyle.entries.forEach { style ->
                Specimen(style.name, style.spec, style.use) {
                    PokeCollectCard(style = style) {
                        Text("Title", style = MaterialTheme.typography.titleSmall)
                        Text(style.sample, style = MaterialTheme.typography.bodyMedium, color = LocalMutedContentColor.current)
                    }
                }
            }
        }
    }
    Section(
        "Sizes",
        "Large, the default, is a block on its own: Large corners and the style's elevation. Small is one of a " +
            "list, with Medium corners and Raised whatever the style.",
    ) {
        Specimen(
            "Small",
            "Medium corners · Raised · 16 × 12 dp",
            "Each name heard on Ask: Plain when sure, Caution when it needs a check. A set's Tick in bulk card and the note after it.",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PokeCollectCard(size = CardSize.Small) {
                    Text("Pikachu", style = MaterialTheme.typography.titleSmall)
                    Text("heard \"pikachu\"", style = MaterialTheme.typography.bodyMedium, color = LocalMutedContentColor.current)
                }
                PokeCollectCard(style = CardStyle.Caution, size = CardSize.Small) {
                    Text("Not sure", style = MaterialTheme.typography.titleSmall)
                    Text("heard \"nido\"", style = MaterialTheme.typography.bodyMedium, color = LocalMutedContentColor.current)
                }
            }
        }
    }
    Section(
        "Section",
        "PokeCollectSection is a Plain card with a title. The title is a heading, so a screen reader can jump " +
            "from section to section.",
    ) {
        Specimen("PokeCollectSection", "titleMedium · Plain", "About's groups, and each licence text.") {
            PokeCollectSection("Motion") {
                Text("Catch animations: an effect for the card's type when you catch it.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        var open by remember { mutableStateOf(false) }
        Specimen(
            "Folding",
            "title · summary · expanded",
            "Options most people leave alone: a set's rarity switches. Closed, the summary says what they're set to. Tap the header.",
        ) {
            PokeCollectSection("Set includes", "Left out: Secret rares", expanded = open, onExpandedChange = { open = it }) {
                Text("Illustration rares · 33 cards", style = MaterialTheme.typography.bodyMedium)
                Text("Secret rares · 2 cards", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Section("Tappable", "With onClick, a card sinks into its shadow like a button. Tap this one.") {
        var raw by remember { mutableStateOf(false) }
        Specimen("onClick", "Terminal", "Tapping the model card shows what the model actually wrote.") {
            PokeCollectCard(style = CardStyle.Terminal, onClick = { raw = !raw }) {
                Text(
                    if (raw) "MODEL OUTPUT" else "UNDERSTOOD AS",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalMutedContentColor.current,
                )
                Text(
                    if (raw) """{"intent":"list","gen":"3","caught":"missing"}""" else "generation = 3 · caught = missing",
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily()),
                )
            }
        }
    }
    Section(
        "Icon tile",
        "PokeCollectIconTile: one icon on a tilted pink tile, the picture at the top of an empty screen. It's " +
            "decorative, so screen readers skip it; the text under it says what it means.",
    ) {
        Specimen("PokeCollectIconTile", "Highlight · High · 92 dp · −4°", "The empty collection.") {
            PokeCollectIconTile(Icons.Outlined.Style, Modifier.padding(8.dp))
        }
    }
    Section("In the app") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PokeCollectCard(style = CardStyle.Feature) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                        Text("397", style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                        Text(" / 1,025 caught", style = MaterialTheme.typography.titleSmall, modifier = Modifier.alignByBaseline())
                    }
                    PokeCollectTag("38%", style = TagStyle.Accent)
                }
                PokeCollectProgressBar(397f / 1025)
            }
            PokeCollectCard(style = CardStyle.Terminal) {
                Text("UNDERSTOOD AS", style = MaterialTheme.typography.labelMedium, color = LocalMutedContentColor.current)
                Text(
                    buildAnnotatedString {
                        append("generation = ")
                        withStyle(SpanStyle(color = PokeColors.Primary, fontWeight = FontWeight.Bold)) { append("3") }
                        append(" ·\ncaught = ")
                        withStyle(SpanStyle(color = PokeColors.Primary, fontWeight = FontWeight.Bold)) { append("missing") }
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily()),
                )
            }
            PokeCollectCard(style = CardStyle.Caution) {
                Text("COULD NOT UNDERSTAND", style = MaterialTheme.typography.labelMedium, color = LocalMutedContentColor.current)
                Text(
                    "Try naming a generation, a type, or whether you have it.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = monoFontFamily()),
                )
            }
            // A set's screen under 5% ticked: the bulk tick card, under the progress.
            PokeCollectCard(size = CardSize.Small) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Already collecting this set?",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                    )
                    PokeCollectIconButton(Icons.Outlined.Close, "Close", {}, size = IconButtonSize.Small, style = IconButtonStyle.Plain)
                }
                Text(
                    "Tick what you have in a few taps, then untick what you're missing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalMutedContentColor.current,
                )
                PokeCollectButton("Tick in bulk", {}, size = ButtonSize.Small, icon = Icons.Outlined.DoneAll)
            }
            // And after a bulk tick, the note in its place until the person leaves the screen.
            PokeCollectCard(size = CardSize.Small) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Untick any you don't have", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "To see what's left to find, switch All cards to Missing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalMutedContentColor.current,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        Text(
            spec,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
            color = PokeColors.OnSurfaceVariant,
        )
        Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}

private val CardStyle.spec: String
    get() = when (this) {
        CardStyle.Plain -> "PokeColors.Surface · Lifted · 16 dp"
        CardStyle.Feature -> "PokeColors.Secondary · High · 20 × 16 dp"
        CardStyle.Terminal -> "PokeColors.Ink · Lifted · 16 dp"
        CardStyle.Caution -> "PokeColors.Caution · Lifted · 16 dp"
    }

private val CardStyle.use: String
    get() = when (this) {
        CardStyle.Plain -> "A block of content: About's sections, a licence."
        CardStyle.Feature -> "The one card the screen is about: the progress card."
        CardStyle.Terminal -> "What the model heard and understood."
        CardStyle.Caution -> "Something went wrong: the model couldn't understand."
    }

private val CardStyle.sample: String
    get() = when (this) {
        CardStyle.Plain -> "Secondary text on the surface."
        CardStyle.Feature -> "Secondary text on blue stays white."
        CardStyle.Terminal -> "Secondary text on black."
        CardStyle.Caution -> "Secondary text on orange."
    }
