package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes

/**
 * One version of a card that the person can tick: Normal, Holo, Reverse, Poké Ball, Master Ball…
 * [label] is shown as given.
 *
 * Ticked, it's green with a tick and stays sunk into its shadow, like a pressed key; not yet, the
 * surface colour with a dashed ring (the Missing mark) in the label's colour, raised. The mark keeps its room either way,
 * so ticking never moves the chips beside it. A screen reader hears a checkbox named by [label].
 *
 * 32 dp tall, denser than the 40 dp small controls because a set's card row holds up to four;
 * Compose still gives it a 48 dp touch target. Small corners, Raised.
 */
@Composable
fun PokeCollectVersionChip(
    label: String,
    ticked: Boolean,
    onTickedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fill = versionChipFill(ticked, PokeColors.Surface)
    val content = pressableContentColor(fill, enabled = true)
    Row(
        modifier
            .pressableBox(
                fill,
                PokeShapes.Small,
                PokeElevation.Raised,
                enabled = true,
                onClick = { onTickedChange(!ticked) },
                role = Role.Checkbox,
                down = ticked,
                toggled = ticked,
            )
            .height(32.dp)
            .padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(MarkSize), contentAlignment = Alignment.Center) {
            if (ticked) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(MarkSize), tint = content)
            } else {
                // The label's colour, as an icon would be: an ink ring all but disappears on the dark surface.
                DashedRing(content)
            }
        }
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 18.sp), color = content, maxLines = 1)
    }
}

/** Green once ticked (the tick box's colour), the [surface] until then. */
internal fun versionChipFill(ticked: Boolean, surface: Color): Color = if (ticked) PokeColors.Tertiary else surface

private val MarkSize = 16.dp

/** The Missing mark: a dashed circle, like a card not caught yet. */
@Composable
private fun DashedRing(color: Color) {
    Box(
        Modifier.size(12.dp).drawBehind {
            val stroke = PokeElevation.Flat.border.toPx()
            drawCircle(
                color = color,
                radius = size.minDimension / 2 - stroke / 2,
                style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 2.dp.toPx()))),
            )
        },
    )
}
