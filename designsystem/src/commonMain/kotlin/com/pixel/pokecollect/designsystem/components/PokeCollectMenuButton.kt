package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.contentColorOn
import com.pixel.pokecollect.designsystem.theme.mutedColorOn

/**
 * One action in a [PokeCollectMenuButton]'s menu: a verb, not a choice (choices are
 * [PokeCollectMenuChip]'s). [icon] goes before the text; a menu gives all its actions one or none.
 * A disabled action stays in the menu, muted, so the menu doesn't change shape.
 */
class MenuAction(
    val text: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    /** A line above this action: the start of another group (Level and switches after the two about home). */
    val startsGroup: Boolean = false,
)

/**
 * A button at the end of a title bar (the screen passes ⋯), and the menu of [actions] it opens under itself, lined up
 * with its end. Choosing one closes the menu, then runs it. The button is a Small Secondary
 * [PokeCollectIconButton] that sinks while its menu is open; the panel is the menu chip's.
 */
@Composable
fun PokeCollectMenuButton(
    icon: ImageVector,
    contentDescription: String,
    actions: List<MenuAction>,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        val fill = if (open) PokeColors.Primary else PokeColors.Surface
        Box(
            Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .pressableBox(fill, PokeShapes.Small, PokeElevation.Raised, enabled = true, { open = true }, Role.DropdownList, down = open),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, Modifier.size(20.dp), tint = contentColorOn(fill))
        }
        MenuPopup(open, onDismiss = { open = false }, alignEnd = true) {
            Column(Modifier.fillMaxWidth()) {
                actions.forEach { action ->
                    if (action.startsGroup) {
                        Box(Modifier.fillMaxWidth().height(PokeElevation.Flat.border).background(PokeColors.Ink))
                    }
                    ActionRow(action) {
                        open = false
                        action.onClick()
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(action: MenuAction, onClick: () -> Unit) {
    val fill = PokeColors.Surface
    val content = if (action.enabled) contentColorOn(fill) else mutedColorOn(fill)
    Row(
        Modifier
            .fillMaxWidth()
            .widthIn(min = 236.dp)
            .height(52.dp)
            .clickable(enabled = action.enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (action.icon != null) Icon(action.icon, contentDescription = null, Modifier.size(22.dp), tint = content)
        Text(action.text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp), color = content)
    }
}
