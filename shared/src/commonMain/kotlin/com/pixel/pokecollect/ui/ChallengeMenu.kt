package com.pixel.pokecollect.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pixel.pokecollect.designsystem.components.MenuAction
import com.pixel.pokecollect.designsystem.components.PokeCollectDialog
import com.pixel.pokecollect.designsystem.components.PokeCollectMenuButton

/**
 * A challenge's ⋯ menu (Kevin, 2026-12-10): Remove from home first, Start fresh second, then [more]
 * (a set's Level and switches). Remove from home keeps the progress, so it doesn't ask; Start fresh
 * clears it, so it asks first.
 *
 * [name] goes in the question ("Start [name] fresh?"). [progress] is what Start fresh clears ("88 of
 * 124 cards"); null when there's nothing to clear, which leaves Start fresh disabled. [note] follows
 * it ("Your sets aren't affected.").
 */
@Composable
internal fun ChallengeMenu(
    name: String,
    progress: String?,
    onRemoveFromHome: () -> Unit,
    onStartFresh: () -> Unit,
    note: String? = null,
    more: List<MenuAction> = emptyList(),
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    PokeCollectMenuButton(
        Icons.Default.MoreHoriz,
        "More",
        listOf(
            MenuAction("Remove from home", onRemoveFromHome, Icons.Outlined.Home),
            MenuAction("Start fresh", { asking = true }, Icons.Outlined.RestartAlt, enabled = progress != null),
        ) + more,
    )
    if (asking && progress != null) {
        PokeCollectDialog(
            title = "Start $name fresh?",
            text = listOfNotNull("This clears your progress: $progress.", note, "This can't be undone.").joinToString(" "),
            confirmText = "Start fresh",
            onConfirm = {
                asking = false
                onStartFresh()
            },
            onDismiss = { asking = false },
        )
    }
}
