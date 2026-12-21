package com.pixel.pokecollect.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.mutedColorOn
import com.pixel.pokecollect.designsystem.theme.inside

/** How big a [PokeCollectCheckbox] is. */
enum class CheckboxSize {
    /** 22 dp, a 16 dp tick: a mark beside text (Have, in the Show menu). */
    Small,

    /** 30 dp, a 22 dp tick: on a card row. */
    Medium,
}

/**
 * A tick box: green with a black tick when [checked], the surface colour when not. Flat, Tick
 * corners. Not [enabled], it's the page colour with a muted tick, like a disabled button: a row of
 * Tick in bulk that's all ticked already.
 *
 * With [onCheckedChange] it toggles itself and keeps a 48 dp touch target. Pass null when it sits
 * in a row that toggles: the row is then the touch target and a screen reader hears one checkbox
 * (make the row `toggleable` with `Role.Checkbox`, and pass the row's enabled here too).
 */
@Composable
fun PokeCollectCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    size: CheckboxSize = CheckboxSize.Medium,
    enabled: Boolean = true,
) {
    val fill = when {
        !enabled -> PokeColors.Background
        checked -> PokeColors.Tertiary
        else -> PokeColors.Surface
    }
    val (box, tick) = when (size) {
        CheckboxSize.Small -> 22.dp to 16.dp
        CheckboxSize.Medium -> 30.dp to 22.dp
    }
    Box(
        modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        // No ripple: it would fill the 48 dp touch target, a square around the box.
                        .toggleable(checked, enabled = enabled, interactionSource = null, indication = null, role = Role.Checkbox, onValueChange = onCheckedChange)
                } else {
                    Modifier
                },
            )
            .size(box)
            .brutal(fill, PokeShapes.Tick, PokeElevation.Flat),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(tick), tint = if (enabled) contentColorOn(fill) else mutedColorOn(fill))
        }
    }
}

/**
 * An on/off switch: a pill with a knob, yellow when on, the knob black when off. Raised.
 *
 * With [onCheckedChange] it toggles itself and keeps a 48 dp touch target. Pass null when the
 * whole row toggles (`toggleable` with `Role.Switch`): a screen reader then hears one switch with
 * the row's text as its name.
 */
@Composable
fun PokeCollectSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val knobX by animateDpAsState(if (checked) TrackWidth - KnobSize - KnobInset else KnobInset, label = "knob")
    Box(
        modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        // No ripple: it would fill the 48 dp touch target, a square around the pill.
                        .toggleable(checked, interactionSource = null, indication = null, role = Role.Switch, onValueChange = onCheckedChange)
                } else {
                    Modifier
                },
            )
            .size(TrackWidth, TrackHeight)
            .brutal(if (checked) PokeColors.Primary else PokeColors.Surface, PokeShapes.Pill, PokeElevation.Raised),
    ) {
        Box(
            Modifier
                .offset(x = knobX, y = (TrackHeight - KnobSize) / 2)
                .size(KnobSize)
                .background(if (checked) PokeColors.Surface else PokeColors.Ink, PokeShapes.Pill)
                .border(PokeElevation.Flat.border, PokeColors.Ink, PokeShapes.Pill),
        )
    }
}

private val TrackWidth = 52.dp
private val TrackHeight = 30.dp
private val KnobSize = 20.dp
private val KnobInset = 5.dp

/**
 * One choice out of a few, side by side in one box: System / Light / Dark. The chosen one is
 * yellow. Full width, 48 dp tall, Small corners, Raised; a screen reader hears radio buttons.
 */
@Composable
fun PokeCollectSegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val elevation = PokeElevation.Raised
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .brutal(PokeColors.Surface, PokeShapes.Small, elevation)
            .padding(elevation.border)
            .clip(PokeShapes.Small.inside(elevation.border))
            .selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            if (i > 0) Divider(elevation.border)
            val isSelected = i == selected
            val fill = if (isSelected) PokeColors.Primary else PokeColors.Surface
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(fill)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(option, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), color = contentColorOn(fill), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Divider(width: Dp) {
    Box(Modifier.width(width).fillMaxHeight().background(PokeColors.Ink))
}
