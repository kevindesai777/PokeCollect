package com.pixel.pokecollect.catalog.foundations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.designsystem.theme.typeFill
import com.pixel.pokecollect.designsystem.theme.typeFillNames

/**
 * What a swatch is for. A fill shows the text the app puts on it ([contentColorOn]); a text
 * colour is shown on the background it's written on.
 */
private sealed interface Use {
    data object Fill : Use
    data class Text(val on: Color) : Use
}

private class Swatch(val name: String, val color: Color, val use: Use = Use.Fill, val note: String? = null)

@Composable
internal fun ColorsPage() {
    PageIntro(
        "Colours",
        "Ink stays black in both themes and the saturated fills never change. Only the page, the surfaces " +
            "and the text on them follow light and dark. Each swatch shows the text colour the app puts on it.",
    )
    Section("Fills", "The same in both themes.") {
        SwatchGrid(
            listOf(
                Swatch("Primary", PokeColors.Primary, note = "Chosen, the main action"),
                Swatch("Secondary", PokeColors.Secondary, note = "The progress card"),
                Swatch("Tertiary", PokeColors.Tertiary, note = "Caught, on-device"),
                Swatch("Error", PokeColors.Error, note = "Listening"),
                Swatch("Caution", PokeColors.Caution, note = "Check this card"),
                Swatch("Highlight", PokeColors.Highlight, note = "The empty state"),
                Swatch("Ink", PokeColors.Ink, note = "Borders, shadows, the model card"),
                Swatch("Silver", PokeColors.Silver, note = "Steel's catch effect"),
                Swatch("SilverLight", PokeColors.SilverLight),
                Swatch("SilverDark", PokeColors.SilverDark),
            ),
        )
    }
    Section("Page and text", "These follow the theme: switch Light / Dark at the top.") {
        SwatchGrid(
            listOf(
                Swatch("Background", PokeColors.Background, note = "The page"),
                Swatch("Surface", PokeColors.Surface, note = "Cards, rows, fields"),
                Swatch("OnSurface", PokeColors.OnSurface, Use.Text(PokeColors.Surface), "Text"),
                Swatch("OnSurfaceVariant", PokeColors.OnSurfaceVariant, Use.Text(PokeColors.Surface), "Secondary text"),
                Swatch("InkVariant", PokeColors.InkVariant, Use.Text(PokeColors.Primary), "Secondary text on fills"),
            ),
        )
    }
    Section("Type fills", "One per Pokémon type, light enough for black text on every one.") {
        SwatchGrid(typeFillNames.map { Swatch(it.replaceFirstChar(Char::uppercase), typeFill(it)) })
    }
}

@Composable
private fun SwatchGrid(swatches: List<Swatch>) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        swatches.forEach { SwatchCard(it) }
    }
}

@Composable
private fun SwatchCard(swatch: Swatch) {
    val (text, background) = when (val use = swatch.use) {
        Use.Fill -> contentColorOn(swatch.color) to swatch.color
        is Use.Text -> swatch.color to use.on
    }
    Column(Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(84.dp)
                .padding(bottom = 6.dp)
                .brutal(background, PokeShapes.Medium, PokeElevation.Raised),
            contentAlignment = Alignment.Center,
        ) {
            Text("Aa", style = MaterialTheme.typography.titleMedium, color = text)
        }
        Text(swatch.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        Text(hex(swatch.color), style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()), color = PokeColors.OnSurfaceVariant)
        swatch.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant) }
    }
}

internal fun hex(color: Color): String =
    "#" + (color.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()
