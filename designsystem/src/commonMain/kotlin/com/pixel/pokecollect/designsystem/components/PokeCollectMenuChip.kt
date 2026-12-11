package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.inside
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.designsystem.theme.mutedColorOn

/** A symbol before a [MenuChoice]'s text. */
enum class ChoiceMark {
    /** The checkbox's green tick: Have. */
    Tick,

    /** A dashed circle, like a card not caught yet: Missing. */
    DashedCircle,
}

/** How a [PokeCollectMenuChip]'s menu lays out its choices. */
enum class MenuLayout {
    /** One per line, with a line between them. */
    List,

    /** Chips, two to a line: many short choices (the generations). */
    Grid,
}

/**
 * One choice in a [PokeCollectMenuChip]'s menu. [count] is shown at the end in mono ("151",
 * "12/151"); [description] is what a screen reader says instead of [text] when [text] doesn't read
 * well aloud ("1–9").
 */
class MenuChoice(
    val text: String,
    val selected: Boolean,
    val onSelect: () -> Unit,
    val count: String? = null,
    val description: String? = null,
    val mark: ChoiceMark? = null,
)

/**
 * A chip that shows a value and opens a menu of [choices] under it. Choosing one closes the menu.
 *
 * The first choice is the default. When another is chosen, the chip turns yellow and sinks into its
 * shadow, so a changed view stands out. [description] is what a screen reader says for the chip
 * ("Order: name, A to Z").
 *
 * Placement only: [menuWidth] sets the menu panel's width (unset, it fits the choices), and
 * [alignEnd] lines the menu up with the chip's end, for a chip at the end of its row.
 *
 * The menu is [MenuPopup]. (`DropdownMenuPopup`, made for custom menus, is experimental on iOS in
 * Material 3 1.12.0-alpha03.)
 */
@Composable
fun PokeCollectMenuChip(
    label: String,
    description: String,
    choices: List<MenuChoice>,
    modifier: Modifier = Modifier,
    layout: MenuLayout = MenuLayout.List,
    menuWidth: Dp = Dp.Unspecified,
    alignEnd: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    val changed = choices.firstOrNull()?.selected == false
    val fill = if (changed) PokeColors.Primary else PokeColors.Surface
    val onFill = contentColorOn(fill)
    val choose: (MenuChoice) -> Unit = {
        it.onSelect()
        open = false
    }
    Box(modifier) {
        Row(
            Modifier
                .pressableBox(fill, PokeShapes.Small, PokeElevation.Raised, enabled = true, { open = true }, Role.DropdownList, down = changed)
                .semantics { contentDescription = description }
                .height(40.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), color = onFill, maxLines = 1)
            Icon(
                if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = onFill,
                modifier = Modifier.size(22.dp),
            )
        }
        MenuPopup(open, onDismiss = { open = false }, alignEnd = alignEnd, menuWidth = menuWidth) {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                when (layout) {
                    MenuLayout.List -> ChoiceList(choices, choose)
                    MenuLayout.Grid -> ChoiceGrid(choices, choose)
                }
            }
        }
    }
}

/**
 * The menu panel under a chip or a button: Material 3's `DropdownMenu` places it (under its anchor,
 * above when there's no room), closes it on a tap outside or Back, and moves screen reader focus into
 * it. Its own panel would clip our offset shadow, so that panel is made invisible and the one drawn is
 * ours, with room for its shadow. [menuWidth] unset, the panel fits its content; [alignEnd] lines it up
 * with the anchor's end.
 */
@Composable
internal fun MenuPopup(
    expanded: Boolean,
    onDismiss: () -> Unit,
    alignEnd: Boolean,
    menuWidth: Dp = Dp.Unspecified,
    content: @Composable () -> Unit,
) {
    // Its content column already has 8 dp above it, so no offset is needed to clear the anchor.
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(if (alignEnd) Panel.offset else 0.dp, 0.dp),
        shape = RectangleShape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        // The popup is a window sized to its content: leave room in it for the panel's shadow.
        Box(
            Modifier
                .then(if (menuWidth.isSpecified) Modifier.width(menuWidth + Panel.offset) else Modifier)
                .padding(end = Panel.offset, bottom = Panel.offset),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .brutal(PokeColors.Surface, PokeShapes.Large, Panel)
                    .padding(Panel.border)
                    .clip(PokeShapes.Large.inside(Panel.border)),
            ) {
                content()
            }
        }
    }
}

/** Menus sit on top of everything. */
internal val Panel = PokeElevation.High

@Composable
private fun ChoiceList(choices: List<MenuChoice>, choose: (MenuChoice) -> Unit) {
    // A mark on any choice keeps room for one on all, so the text lines up.
    val marks = choices.any { it.mark != null }
    choices.forEachIndexed { i, choice ->
        if (i > 0) Box(Modifier.fillMaxWidth().height(PokeElevation.Flat.border).background(PokeColors.Ink))
        val fill = if (choice.selected) PokeColors.Primary else PokeColors.Surface
        Row(
            Modifier
                .fillMaxWidth()
                .widthIn(min = 220.dp)
                .height(52.dp)
                .background(fill)
                .selectable(selected = choice.selected, role = Role.RadioButton) { choose(choice) }
                .then(
                    if (choice.description != null) {
                        Modifier.semantics(mergeDescendants = true) { contentDescription = choice.description }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (marks) Mark(choice.mark)
            Text(
                choice.text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp),
                color = contentColorOn(fill),
                modifier = Modifier.weight(1f),
            )
            if (choice.count != null) {
                Text(
                    choice.count,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily(), fontSize = 14.sp),
                    color = mutedColorOn(fill),
                )
            }
        }
    }
}

@Composable
private fun Mark(mark: ChoiceMark?) {
    when (mark) {
        null -> Spacer(Modifier.size(MarkSize))
        ChoiceMark.Tick -> PokeCollectCheckbox(checked = true, onCheckedChange = null, size = CheckboxSize.Small)
        ChoiceMark.DashedCircle -> Box(
            Modifier.size(MarkSize).drawBehind {
                val stroke = PokeElevation.Flat.border.toPx()
                drawCircle(
                    color = PokeColors.Ink,
                    radius = size.minDimension / 2 - stroke / 2,
                    style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                )
            },
        )
    }
}

private val MarkSize = 22.dp

/** Plain rows, not a lazy grid: the menu sizes itself from its content, which lazy layouts can't report. */
@Composable
private fun ChoiceGrid(choices: List<MenuChoice>, choose: (MenuChoice) -> Unit) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        choices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { choice ->
                    val fill = if (choice.selected) PokeColors.Primary else PokeColors.Surface
                    Row(
                        Modifier
                            .weight(1f)
                            .pressableBox(
                                fill,
                                PokeShapes.Small,
                                PokeElevation.Raised,
                                enabled = true,
                                { choose(choice) },
                                Role.RadioButton,
                                down = choice.selected,
                                selected = choice.selected,
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            choice.text,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                            color = contentColorOn(fill),
                            modifier = Modifier.weight(1f),
                        )
                        if (choice.count != null) {
                            Text(
                                choice.count,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                                color = mutedColorOn(fill),
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
