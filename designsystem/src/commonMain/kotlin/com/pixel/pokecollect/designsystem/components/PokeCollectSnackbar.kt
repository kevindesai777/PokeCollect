package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn

/**
 * A short message about something that just happened, at the bottom of the screen, with one
 * action that takes it back ([actionText], "Undo"). Ink in both themes, so it stands apart from the
 * page. The screen decides when it shows and for how long; screen readers hear the message when it
 * appears.
 *
 * [modifier] places it: the screen gives it its side and bottom margins.
 */
@Composable
fun PokeCollectSnackbar(
    message: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fill = PokeColors.Ink
    Row(
        modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .brutal(fill, PokeShapes.Medium, PokeElevation.Lifted)
            .semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = contentColorOn(fill), modifier = Modifier.weight(1f))
        PokeCollectButton(actionText, onAction, size = ButtonSize.Small)
    }
}
