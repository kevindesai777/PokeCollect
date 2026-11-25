package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.mutedColorOn

/**
 * The box every tappable component draws, so they all press and disable the same way:
 * - pressed, it sinks into its shadow (the shadow goes and the box moves by its offset);
 * - [down], it stays sunk: a chosen chip, a menu chip that isn't on its default;
 * - disabled, it takes the page colour and is flat.
 *
 * With [selected] it's one of a set (radio button semantics) instead of a plain button; with
 * [toggled] it's on or off (a checkbox, a switch), and [onClick] flips it.
 * [fill] is the enabled fill; use [pressableContentColor] for what's drawn on it.
 */
@Composable
internal fun Modifier.pressableBox(
    fill: Color,
    shape: Shape,
    elevation: PokeElevation,
    enabled: Boolean,
    onClick: () -> Unit,
    role: Role = Role.Button,
    down: Boolean = false,
    selected: Boolean? = null,
    toggled: Boolean? = null,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk = (pressed || down) && enabled
    val shadow = if (sunk || !enabled) 0.dp else elevation.offset
    return this
        .offset { if (sunk) elevation.offset.roundToPx().let { IntOffset(it, it) } else IntOffset.Zero }
        .brutal(if (enabled) fill else PokeColors.Background, shape, border = elevation.border, offset = shadow)
        .then(
            if (selected != null) {
                Modifier.selectable(
                    selected = selected,
                    interactionSource = interaction,
                    indication = null, // sinking is the feedback
                    enabled = enabled,
                    role = role,
                    onClick = onClick,
                )
            } else if (toggled != null) {
                Modifier.toggleable(
                    value = toggled,
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = role,
                    onValueChange = { onClick() },
                )
            } else {
                Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = role,
                    onClick = onClick,
                )
            },
        )
}

/** Text and icon colour on a [pressableBox] with this [fill]: muted when disabled. */
@Composable
internal fun pressableContentColor(fill: Color, enabled: Boolean): Color =
    if (enabled) contentColorOn(fill) else mutedColorOn(PokeColors.Background)
