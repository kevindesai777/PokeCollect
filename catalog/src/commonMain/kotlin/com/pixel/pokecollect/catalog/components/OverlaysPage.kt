package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.MenuAction
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectDialog
import com.pixel.pokecollect.designsystem.components.PokeCollectMenuButton
import com.pixel.pokecollect.designsystem.components.PokeCollectSnackbar
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun OverlaysPage() {
    PageIntro(
        "Menus, dialogs and messages",
        "What opens over a screen: a challenge's ⋯ menu, the question before something that can't be undone, " +
            "and the message with an Undo after something that can. Each draws its own panel; screens pass words.",
    )
    var last by remember { mutableStateOf<String?>(null) }
    Section(
        "Menu button",
        "PokeCollectMenuButton: a Small icon button that opens a menu of actions under itself, lined up with its " +
            "end. The panel is the menu chip's (Large corners, High). A disabled action stays, muted. startsGroup " +
            "draws a line above an action. Tap it.",
    ) {
        Row(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Perfect Order", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            PokeCollectMenuButton(
                Icons.Default.MoreHoriz,
                "More",
                listOf(
                    MenuAction("Remove from home", { last = "Remove from home" }, Icons.Outlined.Home),
                    MenuAction("Start fresh", { last = "Start fresh" }, Icons.Outlined.RestartAlt),
                    MenuAction("Tick in bulk", { last = "Tick in bulk" }, Icons.Outlined.DoneAll, startsGroup = true),
                    MenuAction("Level and switches", { last = "Level and switches" }, Icons.Outlined.Tune),
                ),
            )
        }
    }
    Section(
        "Dialog",
        "PokeCollectDialog: the question before something that can't be undone. A Large card at High elevation, " +
            "24 dp inside, at most 420 dp wide and 24 dp from the screen's edges; the orange warning tile, then a " +
            "Secondary Cancel and a Danger confirm. A tap outside or Back is Cancel.",
    ) {
        var open by remember { mutableStateOf(false) }
        PokeCollectButton("Show the dialog", { open = true }, size = ButtonSize.Medium, style = ButtonStyle.Secondary)
        if (open) {
            PokeCollectDialog(
                title = "Start Perfect Order fresh?",
                text = "This clears your progress: 88 of 124 cards. This can't be undone.",
                confirmText = "Start fresh",
                onConfirm = {
                    last = "Start fresh"
                    open = false
                },
                onDismiss = {
                    last = "Cancel"
                    open = false
                },
            )
        }
    }
    Section(
        "Snackbar",
        "PokeCollectSnackbar: what just happened, with one action that takes it back. Ink in both themes, Medium " +
            "corners, Lifted. The screen places it at the bottom and takes it away after a few seconds: after " +
            "Remove from home, and after a bulk tick.",
    ) {
        Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PokeCollectSnackbar("Perfect Order removed from home. Your progress stays.", "Undo", { last = "Undo" })
            PokeCollectSnackbar("Ticked 558 versions", "Undo", { last = "Undo" })
        }
    }
    Text(
        last?.let { "Last: $it" } ?: "Nothing tapped yet",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
        color = PokeColors.OnSurfaceVariant,
    )
}
