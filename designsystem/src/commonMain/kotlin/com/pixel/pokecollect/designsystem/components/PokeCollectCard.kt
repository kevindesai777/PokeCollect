package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.mutedColorOn

/** What a [PokeCollectCard] holds. The style sets the fill, the elevation and the room inside. */
enum class CardStyle {
    /** The surface colour: a block of content. About's sections, a licence. */
    Plain,

    /** Blue and High: the one card the screen is about. The progress card. */
    Feature,

    /** Black with light text: what the model heard and understood. */
    Terminal,

    /** Orange: something went wrong. The model card when it couldn't understand. */
    Caution,
}

/**
 * A box of content, full width. Its children stack 12 dp apart.
 *
 * Text and icons inside take the card's colours without being told: `LocalContentColor` for text,
 * [LocalMutedContentColor] for secondary text. With [onClick] the card is tappable and sinks into
 * its shadow like a button.
 */
@Composable
fun PokeCollectCard(
    modifier: Modifier = Modifier,
    style: CardStyle = CardStyle.Plain,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill = style.fill
    val elevation = style.elevation
    val box = modifier.fillMaxWidth().let {
        if (onClick != null) {
            it.pressableBox(fill, PokeShapes.Large, elevation, enabled = true, onClick)
        } else {
            it.brutal(fill, PokeShapes.Large, elevation)
        }
    }
    CompositionLocalProvider(
        LocalContentColor provides contentColorOn(fill),
        LocalMutedContentColor provides mutedColorOn(fill),
    ) {
        Column(box.padding(style.padding), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/**
 * A [PokeCollectCard] with a title: one group on a page of settings or credits. The title is a
 * heading for screen readers, so they can jump from section to section.
 */
@Composable
fun PokeCollectSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    PokeCollectCard(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        content()
    }
}

private val CardStyle.fill: Color
    @Composable get() = when (this) {
        CardStyle.Plain -> PokeColors.Surface
        CardStyle.Feature -> PokeColors.Secondary
        CardStyle.Terminal -> PokeColors.Ink
        CardStyle.Caution -> PokeColors.Caution
    }

private val CardStyle.elevation: PokeElevation
    get() = if (this == CardStyle.Feature) PokeElevation.High else PokeElevation.Lifted

/** High cards get more room at the sides. */
private val CardStyle.padding: PaddingValues
    get() = if (this == CardStyle.Feature) PaddingValues(horizontal = 20.dp, vertical = 16.dp) else PaddingValues(16.dp)
