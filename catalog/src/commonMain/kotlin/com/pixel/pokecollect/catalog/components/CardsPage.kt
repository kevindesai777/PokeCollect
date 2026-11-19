package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectSection
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun CardsPage() {
    PageIntro(
        "Cards and sections",
        "A card is a box of content, full width, with Large corners. Its children stack 12 dp apart. Text inside " +
            "takes the card's colours, so a screen never sets a colour on a card's text.",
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
        "Section",
        "PokeCollectSection is a Plain card with a title. The title is a heading, so a screen reader can jump " +
            "from section to section.",
    ) {
        Specimen("PokeCollectSection", "titleMedium · Plain", "About's groups, and each licence text.") {
            PokeCollectSection("Motion") {
                Text("Catch animations: an effect for the card's type when you catch it.", style = MaterialTheme.typography.bodyMedium)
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
    Section("In the app", "The progress bar is sketched here until it's a component.") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PokeCollectCard(style = CardStyle.Feature) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                        Text("397", style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                        Text(" / 1,025 caught", style = MaterialTheme.typography.titleSmall, modifier = Modifier.alignByBaseline())
                    }
                    PokeCollectTag("38%", style = TagStyle.Accent)
                }
                ProgressBarSketch(0.39f)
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
        }
    }
}

/** The progress bar, drawn by hand until it's a component. */
@Composable
private fun ProgressBarSketch(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            .brutal(PokeColors.Surface, PokeShapes.Pill, PokeElevation.Flat),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).brutal(PokeColors.Primary, PokeShapes.Pill, PokeElevation.Flat))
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
