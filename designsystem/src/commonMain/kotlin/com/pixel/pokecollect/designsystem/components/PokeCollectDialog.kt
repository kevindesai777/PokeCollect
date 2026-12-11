package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn

/**
 * The question before something that can't be undone (Start fresh): an orange warning tile, [title],
 * [text], then [dismissText] and a red (Danger) [confirmText] side by side. A tap outside or Back is
 * the same as [dismissText]. It's the app's only kind of dialog; a question with no risk would add a
 * style here.
 *
 * The panel is a Large card at High elevation with 24 dp inside it, at most 420 dp wide and 24 dp
 * from the screen's edges, so its shadow always shows. Confirming runs [onConfirm]; the screen
 * closes the dialog (it owns whether it's shown).
 */
@Composable
fun PokeCollectDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "Cancel",
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.padding(horizontal = 24.dp).widthIn(max = 420.dp).padding(end = Elevation.offset, bottom = Elevation.offset)) {
            val fill = PokeColors.Surface
            CompositionLocalProvider(
                LocalContentColor provides contentColorOn(fill),
                LocalMutedContentColor provides PokeColors.OnSurfaceVariant,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .brutal(fill, PokeShapes.Large, Elevation)
                        .semantics { paneTitle = title }
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        Modifier.size(48.dp).brutal(PokeColors.Caution, PokeShapes.Small, PokeElevation.Flat),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, Modifier.size(28.dp), tint = PokeColors.Ink)
                    }
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PokeCollectButton(dismissText, onDismiss, Modifier.weight(1f), ButtonSize.Medium, ButtonStyle.Secondary)
                        PokeCollectButton(
                            confirmText,
                            onConfirm,
                            Modifier.weight(1f),
                            ButtonSize.Medium,
                            ButtonStyle.Danger,
                        )
                    }
                }
            }
        }
    }
}

/** Dialogs sit on top of everything, like menus. */
private val Elevation = PokeElevation.High
