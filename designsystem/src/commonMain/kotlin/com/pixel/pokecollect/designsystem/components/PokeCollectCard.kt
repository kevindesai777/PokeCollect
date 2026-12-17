package com.pixel.pokecollect.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedRole
import com.pixel.pokecollect.designsystem.motion.sharedPart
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

/** How big a [PokeCollectCard] is. */
enum class CardSize {
    /**
     * One of a list: Medium corners, Raised, 16 × 12 dp inside, whatever the style. Each name
     * heard on Ask.
     */
    Small,

    /** A block on its own: Large corners, and the style's elevation and room inside. */
    Large,
}

/**
 * A box of content, full width. Its children stack 12 dp apart.
 *
 * Text and icons inside take the card's colours without being told: `LocalContentColor` for text,
 * [LocalMutedContentColor] for secondary text. With [onClick] the card is tappable and sinks into
 * its shadow like a button.
 *
 * With [sharedKey], the card is one end of a box that opens into another screen's card with the same
 * key (a challenge's card on home into its screen's progress card): the box lifts off, flies and
 * lands, its old content fading while the new card wipes in from the finger. Going back plays it
 * backwards: the new card shrinks into that spot.
 */
@Composable
fun PokeCollectCard(
    modifier: Modifier = Modifier,
    style: CardStyle = CardStyle.Plain,
    size: CardSize = CardSize.Large,
    onClick: (() -> Unit)? = null,
    sharedKey: SharedKey? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill = style.fill
    val small = size == CardSize.Small
    val shape = if (small) PokeShapes.Medium else PokeShapes.Large
    val elevation = if (small) PokeElevation.Raised else style.elevation
    val padding = if (small) PaddingValues(horizontal = 16.dp, vertical = 12.dp) else style.padding
    // A card you tap to open remembers where it was pressed: the card it opens into wipes in from there.
    val part = sharedPart(sharedKey, SharedRole.Box, recordsTap = onClick != null)
    val box = modifier.then(part.modifier).fillMaxWidth().let {
        if (onClick != null) {
            it.pressableBox(fill, shape, elevation, enabled = true, onClick)
        } else {
            it.brutal(fill, shape, elevation)
        }
    }
    CompositionLocalProvider(
        LocalContentColor provides contentColorOn(fill),
        LocalMutedContentColor provides mutedColorOn(fill),
    ) {
        // The box and what's inside are two layouts, so a shared card's content can fade while its box stays.
        Box(box, propagateMinConstraints = true) {
            Column(
                Modifier.padding(padding).then(part.content),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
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

/**
 * A [PokeCollectSection] that folds away: options most people leave alone. Closed, it's its title and a
 * [summary] of what's inside (what the options are set to), so nothing set in there is hidden; tapping the
 * header opens it, and the summary stays. The header is a heading and a button for screen readers, and says
 * whether it's open.
 */
@Composable
fun PokeCollectSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    PokeCollectCard(modifier) {
        // One child, so a closed section doesn't keep the card's 12 dp gap for content that isn't there.
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (expanded) "Close" else "Open",
                        onClick = { onExpandedChange(!expanded) },
                    )
                    .semantics(mergeDescendants = true) {
                        heading()
                        stateDescription = if (expanded) "Open" else "Closed"
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
                }
                Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null)
            }
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            }
        }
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

/** A Large card's room inside: High cards get more at the sides. */
private val CardStyle.padding: PaddingValues
    get() = if (this == CardStyle.Feature) PaddingValues(horizontal = 20.dp, vertical = 16.dp) else PaddingValues(16.dp)
