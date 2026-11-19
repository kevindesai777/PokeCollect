package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes

/**
 * Something the person can pick instead of typing or saying it: Ask's example questions, and the
 * other close names under an unsure heard card ("Or: Espeon"). Tapping it does it straight away.
 *
 * Surface, Small corners, Raised, and it sinks when pressed, like a button; a screen reader hears
 * a button named by [text]. It's 40 dp tall, like the other small controls, and grows when the
 * text wraps. Not a small button: it holds the person's words, in body text, not an action's name.
 */
@Composable
fun PokeCollectSuggestionChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .pressableBox(PokeColors.Surface, PokeShapes.Small, PokeElevation.Raised, enabled = true, onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = pressableContentColor(PokeColors.Surface, enabled = true),
        )
    }
}
