package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes

/** How big a [PokeCollectButton] is: its height, text, icon, corners and elevation all follow. */
enum class ButtonSize {
    /** 40 dp: a button inside a field or a card. */
    Small,

    /** 48 dp. */
    Medium,

    /** 56 dp: the main action of a screen. */
    Large,
}

/** What a [PokeCollectButton] is for. */
enum class ButtonStyle {
    /** Yellow: the action the screen is about. */
    Primary,

    /** The surface colour: an alternative next to a primary button. */
    Secondary,

    /** Red: an action that can't be undone, after the person has been asked (a dialog's Start fresh). */
    Danger,
}

/**
 * A text button, with an optional leading icon.
 *
 * Screens choose which button (size and style) and where it goes; the button decides how it looks.
 * [modifier] places it (width, alignment, outer padding) and never changes its fill, border, shape
 * or height. Without a width the button is as wide as its text.
 *
 * - Pressed, it sinks into its shadow.
 * - Disabled, it takes the page colour, loses its shadow, mutes its text and ignores taps.
 * - Small buttons still get a 48 dp touch target.
 */
@Composable
fun PokeCollectButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Medium,
    style: ButtonStyle = ButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val fill = style.fill
    val content = pressableContentColor(fill, enabled)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(size.height)
            .pressableBox(fill, size.shape, size.elevation, enabled, onClick)
            .padding(horizontal = size.padding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size.iconSize), tint = content)
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = size.fontSize),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val ButtonStyle.fill: Color
    @Composable get() = when (this) {
        ButtonStyle.Primary -> PokeColors.Primary
        ButtonStyle.Secondary -> PokeColors.Surface
        ButtonStyle.Danger -> PokeColors.Error
    }

private val ButtonSize.height: Dp
    get() = when (this) {
        ButtonSize.Small -> 40.dp
        ButtonSize.Medium -> 48.dp
        ButtonSize.Large -> 56.dp
    }

private val ButtonSize.fontSize: TextUnit
    get() = when (this) {
        ButtonSize.Small -> 16.sp
        ButtonSize.Medium -> 17.sp
        ButtonSize.Large -> 18.sp
    }

private val ButtonSize.iconSize: Dp
    get() = when (this) {
        ButtonSize.Small -> 18.dp
        ButtonSize.Medium -> 20.dp
        ButtonSize.Large -> 24.dp
    }

private val ButtonSize.padding: Dp
    get() = when (this) {
        ButtonSize.Small -> 12.dp
        ButtonSize.Medium -> 16.dp
        ButtonSize.Large -> 20.dp
    }

private val ButtonSize.shape: Shape
    get() = when (this) {
        ButtonSize.Small -> PokeShapes.Small
        ButtonSize.Medium, ButtonSize.Large -> PokeShapes.Medium
    }

private val ButtonSize.elevation: PokeElevation
    get() = when (this) {
        ButtonSize.Small, ButtonSize.Medium -> PokeElevation.Raised
        ButtonSize.Large -> PokeElevation.Lifted
    }

/** The specs the catalogue prints next to each size; the same values the button draws with. */
data class ButtonSpec(val height: Dp, val fontSize: TextUnit, val iconSize: Dp, val elevation: PokeElevation, val corner: String)

val ButtonSize.spec: ButtonSpec
    get() = ButtonSpec(height, fontSize, iconSize, elevation, if (shape == PokeShapes.Small) "Small" else "Medium")
