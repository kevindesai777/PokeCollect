package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes

/** How big a [PokeCollectIconButton] is: the box and its icon. */
enum class IconButtonSize {
    /** 40 dp box, 20 dp icon: top bars, and Plain buttons inside a field or a card. */
    Small,

    /** 48 dp box, 24 dp icon: buttons inside a field. */
    Medium,

    /** 56 dp box, 28 dp icon. */
    Large,
}

/** What a [PokeCollectIconButton] is for. */
enum class IconButtonStyle {
    /** Yellow: the action the field or screen is about (send). */
    Primary,

    /** The surface colour: everything else (back, about, the mic). */
    Secondary,

    /** Red: stops something that's running (the mic while it listens). */
    Stop,

    /** No box: a small action inside a field (clear). Its feedback is a ripple; there's no shadow to sink into. */
    Plain,
}

/**
 * A square button with one icon. [contentDescription] is required: it's all a screen reader has.
 *
 * Screens choose the size and style; the button draws the box, the icon and its states. Pressed, it
 * sinks into its shadow; disabled, it's flat, takes the page colour and mutes its icon. Every size
 * keeps a 48 dp touch target.
 */
@Composable
fun PokeCollectIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: IconButtonSize = IconButtonSize.Medium,
    style: IconButtonStyle = IconButtonStyle.Secondary,
    enabled: Boolean = true,
) {
    val box = modifier.minimumInteractiveComponentSize().size(size.box)
    if (style == IconButtonStyle.Plain) {
        Box(
            box.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = size.box / 2),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
            contentAlignment = Alignment.Center,
        ) {
            val tint = if (enabled) PokeColors.OnSurface else PokeColors.OnSurfaceVariant
            Icon(icon, contentDescription, Modifier.size(size.icon), tint = tint)
        }
    } else {
        val fill = style.fill
        Box(
            box.pressableBox(fill, PokeShapes.Small, PokeElevation.Raised, enabled, onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, Modifier.size(size.icon), tint = pressableContentColor(fill, enabled))
        }
    }
}

/**
 * The floating mic button: the app's one way in to voice. Its own component, not a big icon button:
 * its shape, size and elevation are its own, and there's only one of it.
 */
@Composable
fun PokeCollectFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fill = PokeColors.Primary
    Box(
        modifier.size(76.dp).pressableBox(fill, PokeShapes.Fab, PokeElevation.High, enabled = true, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(38.dp), tint = pressableContentColor(fill, enabled = true))
    }
}

private val IconButtonStyle.fill: Color
    @Composable get() = when (this) {
        IconButtonStyle.Primary -> PokeColors.Primary
        IconButtonStyle.Secondary -> PokeColors.Surface
        IconButtonStyle.Stop -> PokeColors.Error
        IconButtonStyle.Plain -> Color.Transparent
    }

private val IconButtonSize.box: Dp
    get() = when (this) {
        IconButtonSize.Small -> 40.dp
        IconButtonSize.Medium -> 48.dp
        IconButtonSize.Large -> 56.dp
    }

private val IconButtonSize.icon: Dp
    get() = when (this) {
        IconButtonSize.Small -> 20.dp
        IconButtonSize.Medium -> 24.dp
        IconButtonSize.Large -> 28.dp
    }

/** For the catalogue: the box and icon sizes, from the same values the button draws with. */
val IconButtonSize.spec: Pair<Dp, Dp> get() = box to icon
