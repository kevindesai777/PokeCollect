package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedRole
import com.pixel.pokecollect.designsystem.motion.shared
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.typeFill

/** What a [PokeCollectTag] says about the thing it's on. */
enum class TagStyle {
    /** Green: good news. "HAVE IT", "On-device · no network". */
    Positive,

    /** Blue: where something came from. "MODEL" on a card the model picked. */
    Info,

    /** Yellow: a number to notice. The percentage on the progress card. */
    Accent,
}

/**
 * A small flat label: it says something about what it's on and can't be tapped (a tappable one is
 * a chip). One size; the style says what kind of thing it says. The text is shown as given.
 *
 * With [sharedKey], the tag travels to the tag with the same key on the next screen.
 */
@Composable
fun PokeCollectTag(
    text: String,
    modifier: Modifier = Modifier,
    style: TagStyle = TagStyle.Positive,
    icon: ImageVector? = null,
    sharedKey: SharedKey? = null,
) {
    TagBox(text, style.fill, modifier.shared(sharedKey, SharedRole.Element), icon)
}

/**
 * A Pokémon type, in its type colour: takes the type's name ("fire"), never a colour. A type the
 * design system doesn't know gets Normal's fill.
 */
@Composable
fun PokeCollectTypeTag(type: String, modifier: Modifier = Modifier) {
    TagBox(type.uppercase(), typeFill(type), modifier, icon = null)
}

@Composable
private fun TagBox(text: String, fill: Color, modifier: Modifier, icon: ImageVector?) {
    val content = contentColorOn(fill)
    Row(
        modifier
            .brutal(fill, PokeShapes.Tag, PokeElevation.Flat)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = content)
        Text(text, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
    }
}

private val TagStyle.fill: Color
    get() = when (this) {
        TagStyle.Positive -> PokeColors.Tertiary
        TagStyle.Info -> PokeColors.Secondary
        TagStyle.Accent -> PokeColors.Primary
    }
