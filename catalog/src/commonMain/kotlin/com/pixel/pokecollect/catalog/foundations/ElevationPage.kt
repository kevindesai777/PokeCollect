package com.pixel.pokecollect.catalog.foundations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun ElevationPage() {
    PageIntro(
        "Elevation",
        "No blur, no grey: a box stands off the page by a solid ink shadow, offset down and right, and an ink " +
            "border. Four levels replace the 25 or so border and shadow pairs the screens set by hand.",
    )
    Section("Levels") {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            PokeElevation.entries.forEach { level ->
                Column(Modifier.width(180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.width(172.dp).height(96.dp).brutal(PokeColors.Surface, PokeShapes.Medium, level),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(level.name, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "border ${level.border.value.toInt()} · shadow ${level.offset.value.toInt()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                        color = PokeColors.OnSurfaceVariant,
                    )
                    Text(level.use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
                }
            }
        }
    }
    Section(
        "Pressed",
        "Chosen chips and pressed buttons sink into their shadow: the shadow goes and the box moves by its offset. " +
            "Press and hold these.",
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PressSpecimen("Raised", PokeElevation.Raised)
            PressSpecimen("Lifted", PokeElevation.Lifted)
            PressSpecimen("High", PokeElevation.High)
        }
    }
}

@Composable
private fun PressSpecimen(label: String, level: PokeElevation) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill = PokeColors.Primary
    Box(
        Modifier
            .padding(end = level.offset, bottom = level.offset) // room for the shadow either way
            .then(if (pressed) Modifier.offset(level.offset, level.offset) else Modifier)
            .width(140.dp)
            .height(56.dp)
            .brutal(fill, PokeShapes.Medium, border = level.border, offset = if (pressed) 0.dp else level.offset)
            .clickable(interactionSource = interaction, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = contentColorOn(fill))
    }
}

private val PokeElevation.use: String
    get() = when (this) {
        PokeElevation.Flat -> "Tags, the tick box, the progress bar"
        PokeElevation.Raised -> "Chips, icon buttons, small buttons, rows"
        PokeElevation.Lifted -> "Text fields, large buttons, cards and sections"
        PokeElevation.High -> "The progress card, the mic button, menus"
    }
