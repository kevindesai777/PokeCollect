package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal

/** What a [PokeCollectTextField] is for. It sets the icon, the lines, the keyboard and how big the buttons are. */
enum class TextFieldStyle {
    /**
     * One line, a search icon, and a clear button once there's text. No autocorrect: it would
     * "fix" card names. Results follow the typing, so the keyboard's action key only closes the
     * keyboard. Small buttons.
     */
    Search,

    /** Grows with the text; the keyboard's action key sends. Medium buttons. */
    Message,
}

/**
 * A button at the end of a [PokeCollectTextField]. Only these fit, and the field sets their size,
 * so every button in a field lines up with the field's edges.
 */
sealed interface FieldAction {
    /** A small yellow text button: Ask in the search field. */
    class Button(val text: String, val onClick: () -> Unit) : FieldAction

    /** An icon button: the mic and send in the question field. */
    class Icon(
        val icon: ImageVector,
        val contentDescription: String,
        val onClick: () -> Unit,
        val style: IconButtonStyle = IconButtonStyle.Secondary,
        val enabled: Boolean = true,
    ) : FieldAction
}

/**
 * A text field in a Lifted box, with its buttons inside at the end.
 *
 * The buttons' shadows sit 4 dp inside the field's border at the right and the bottom, so a field
 * with small buttons is 60 dp tall and one with medium buttons 68 dp. While [enabled] is false
 * the text can't be edited; the field looks the same, and its buttons say what's going on.
 */
@Composable
fun PokeCollectTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    style: TextFieldStyle = TextFieldStyle.Message,
    enabled: Boolean = true,
    actions: List<FieldAction> = emptyList(),
    onSubmit: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val search = style == TextFieldStyle.Search
    val controls = if (search) IconButtonSize.Small else IconButtonSize.Medium
    // A control is drawn inside a 48 dp touch target; small ones leave 4 dp around their box.
    val slack = (48.dp - controls.spec.first) / 2
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = controls.spec.first + ControlInset * 2)
            .brutal(PokeColors.Surface, PokeShapes.Medium, PokeElevation.Lifted)
            .padding(PaddingValues(start = 16.dp, end = ControlInset, top = ControlInset - slack, bottom = ControlInset - slack)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (search) Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(24.dp))
        val textStyle = MaterialTheme.typography.bodyLarge
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            textStyle = textStyle.copy(color = PokeColors.OnSurface),
            cursorBrush = SolidColor(PokeColors.OnSurface),
            singleLine = search,
            keyboardOptions = if (search) {
                KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search)
            } else {
                KeyboardOptions(imeAction = ImeAction.Send)
            },
            keyboardActions = KeyboardActions(
                onSearch = {
                    focus.clearFocus()
                    onSubmit()
                },
                onSend = { onSubmit() },
            ),
            modifier = Modifier.weight(1f),
            // Compose has no hint text for screen readers. Drawn here, the placeholder is a node
            // inside the field's, not a separate text beside it.
            decorationBox = { field ->
                Box(Modifier.fillMaxWidth()) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = textStyle, color = PokeColors.OnSurfaceVariant, maxLines = if (search) 1 else Int.MAX_VALUE)
                    }
                    field()
                }
            },
        )
        if (search && value.isNotEmpty()) {
            PokeCollectIconButton(Icons.Default.Close, "Clear search", { onValueChange("") }, size = IconButtonSize.Small, style = IconButtonStyle.Plain)
        }
        actions.forEach { action ->
            when (action) {
                is FieldAction.Button -> PokeCollectButton(action.text, action.onClick, size = ButtonSize.Small)
                is FieldAction.Icon -> PokeCollectIconButton(
                    action.icon,
                    action.contentDescription,
                    action.onClick,
                    size = controls,
                    style = action.style,
                    enabled = action.enabled,
                )
            }
        }
    }
}

/** From the field's edge to a control's box: the border, 4 dp of air, and the control's shadow. */
private val ControlInset: Dp = PokeElevation.Lifted.border + 4.dp + PokeElevation.Raised.offset
