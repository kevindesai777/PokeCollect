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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.PokeCollectCardImage
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.designsystem.theme.typeFillNames

/** A card for the binder: its number and the design system's type name (null: a Trainer). */
private class BinderCard(val number: String, val type: String?, val have: Boolean)

private val binder = listOf(
    BinderCard("001/165", "grass", true),
    BinderCard("002/165", "grass", false),
    BinderCard("003/165", "grass", false),
    BinderCard("004/165", "fire", true),
    BinderCard("005/165", "fire", true),
    BinderCard("006/165", "fire", false),
    BinderCard("007/165", "water", false),
    BinderCard("158/165", null, true),
    BinderCard("TG05/TG30", "electric", false),
)

@Composable
internal fun CardImagePage() {
    PageIntro(
        "Card image",
        "A card's picture at a card's shape (63 × 88 mm), or a placeholder when there's none: the type's colour " +
            "and the card's number. The app loads the image and passes it in; the design system never fetches " +
            "anything. The catalogue shows placeholders only, never card art.",
    )
    Section(
        "Sizes",
        "The size sets the corners, the elevation and how big the number may grow. A Thumbnail has its own size; " +
            "a Tile and a Large image are as wide as the screen places them, and the height follows.",
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            itemVerticalAlignment = Alignment.Top,
        ) {
            Specimen("Thumbnail", "56 × 78 dp · Tag · Flat", "In a set's card row, as wide as the Dex row's circle.") {
                PokeCollectCardImage("025/165", "electric", size = CardImageSize.Thumbnail)
            }
            Specimen("Tile", "118 dp wide here · Small · Raised", "One pocket of the binder page, three to a line on a phone.") {
                PokeCollectCardImage("025/165", "electric", Modifier.width(118.dp), size = CardImageSize.Tile)
            }
            Specimen("Large", "290 dp wide here · Large · Lifted", "The card page: about 70% of a Pixel 8's width.") {
                PokeCollectCardImage("025/165", "electric", Modifier.width(290.dp), size = CardImageSize.Large)
            }
        }
    }
    Section(
        "Missing",
        "A card the person doesn't have yet is dimmed: its art, or the placeholder's colour, fades toward the " +
            "surface to 30%. The number turns the theme's text colour, so it still clears 4.5:1 in both themes.",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("fire", "water", "psychic", null).forEach { type ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PokeCollectCardImage("004/165", type, size = CardImageSize.Thumbnail)
                    PokeCollectCardImage("004/165", type, size = CardImageSize.Thumbnail, missing = true)
                    Caption(type ?: "no type")
                }
            }
        }
    }
    Section(
        "Every type",
        "The type's name picks the colour, as on a type tag. A card without a type (a Trainer, an Energy) gets " +
            "Normal's. The app maps the card game's names first (Lightning → electric, Darkness → dark, Metal → " +
            "steel, Colorless → normal).",
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (typeFillNames + null).forEachIndexed { i, type ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PokeCollectCardImage((i + 1).toString().padStart(3, '0'), type, size = CardImageSize.Thumbnail)
                    Caption(type ?: "none")
                }
            }
        }
    }
    Section(
        "Long numbers",
        "The number shrinks to fit one line, down to 7 sp: a Thumbnail starts at 13 sp, a Tile at 20, a Large " +
            "image at 40.",
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            listOf("7", "063", "063/088", "TG05/TG30", "SWSH001").forEach { number ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PokeCollectCardImage(number, "dragon", size = CardImageSize.Thumbnail)
                    PokeCollectCardImage(number, "dragon", Modifier.width(96.dp), size = CardImageSize.Tile)
                }
            }
        }
    }
    Section(
        "Binder page",
        "Tiles three to a line, as the binder page lays them out. With onClick a tile is a button and sinks when " +
            "pressed; in the app it opens the card. Here a tap switches it between have and missing.",
    ) {
        val have = remember { mutableStateListOf(*binder.map { it.have }.toTypedArray()) }
        Column(Modifier.widthIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            binder.chunked(3).forEachIndexed { line, cards ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards.forEachIndexed { j, card ->
                        val i = line * 3 + j
                        Box(Modifier.weight(1f)) {
                            PokeCollectCardImage(
                                card.number,
                                card.type,
                                // Room for the Raised shadow inside the cell.
                                Modifier.padding(end = 3.dp, bottom = 3.dp),
                                size = CardImageSize.Tile,
                                missing = !have[i],
                                contentDescription = "Card ${card.number}" + if (have[i]) "" else ", missing",
                                onClick = { have[i] = !have[i] },
                            )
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
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 290.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        Text(spec, style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()), color = PokeColors.OnSurfaceVariant)
        Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}
