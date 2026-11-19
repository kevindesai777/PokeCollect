package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.PokeCollectTypeTag
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.designsystem.theme.typeFillNames

@Composable
internal fun TagsPage() {
    PageIntro(
        "Tags",
        "Small flat labels that say something about what they're on. They can't be tapped: a tappable label is a " +
            "chip. One size: 13 sp bold, Tag corners, Flat.",
    )
    Section("Styles", "The style says what kind of thing the tag says, and picks the fill and the text colour.") {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Specimen("Positive", "PokeColors.Tertiary", "Good news: the card is caught; the model runs on the phone.") {
                PokeCollectTag("HAVE IT", style = TagStyle.Positive)
            }
            Specimen("Info", "PokeColors.Secondary", "Where something came from: the model picked this card.") {
                PokeCollectTag("MODEL", style = TagStyle.Info)
            }
            Specimen("Accent", "PokeColors.Primary", "A number to notice: the share of the collection caught.") {
                PokeCollectTag("38%", style = TagStyle.Accent)
            }
            Specimen("With an icon", "16 dp icon", "Only the on-device badge has one.") {
                PokeCollectTag("On-device · no network", style = TagStyle.Positive, icon = Icons.Default.Memory)
            }
        }
    }
    Section(
        "Type tags",
        "PokeCollectTypeTag takes the type's name, never a colour, so a type always looks the same. Black text " +
            "clears 4.5:1 on every fill.",
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            typeFillNames.forEach { PokeCollectTypeTag(it) }
        }
    }
    Section("In the app", "The rows are sketched here until they're components.") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Sketch(PokeColors.Surface) {
                Text("Bulbasaur", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Gen 1", style = MaterialTheme.typography.labelLarge, color = PokeColors.OnSurfaceVariant)
                    PokeCollectTypeTag("grass")
                    PokeCollectTypeTag("poison")
                }
            }
            Sketch(PokeColors.Surface) {
                Text("Eevee", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "heard \"evie\"",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = monoFontFamily()),
                    )
                    PokeCollectTag("MODEL", style = TagStyle.Info)
                    PokeCollectTag("HAVE IT", style = TagStyle.Positive)
                }
            }
            PokeCollectCard(style = CardStyle.Feature) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("397 / 1,025 caught", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    PokeCollectTag("38%", style = TagStyle.Accent)
                }
            }
        }
    }
}

/** A row drawn by hand around the specimens, until rows are components. */
@Composable
private fun Sketch(fill: Color, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .brutal(fill, PokeShapes.Medium, PokeElevation.Raised)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
            spec,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
            color = PokeColors.OnSurfaceVariant,
        )
        Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}
