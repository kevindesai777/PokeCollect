package com.pixel.pokecollect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectCheckbox
import com.pixel.pokecollect.designsystem.components.PokeCollectSwitch
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors

/**
 * Set or Master, each with its count, and "Customise" for the switches (plan.md section 8). Before
 * tracking a set, and later from its screen. Switches change what's counted, never the ticks.
 */
@Composable
fun LevelScreen(
    state: LevelUiState,
    onLevelChange: (ChallengeLevel) -> Unit,
    onSwitchChange: (key: String, on: Boolean) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    val ready = state as? LevelUiState.Ready
    // Open from the start when something is already switched off, so it isn't hidden.
    var customising by rememberSaveable(ready != null) { mutableStateOf(ready?.switches?.any { !it.on } == true) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PokeColors.Background).safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle(ready?.set?.name ?: "", onBack = onBack) }
        if (ready == null) return@LazyColumn
        item {
            Text("How do you want to collect it?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
        }
        item {
            LevelChoice(
                "Set",
                "One of each card, any version.",
                count = "${ready.setTotal} cards",
                chosen = ready.level == ChallengeLevel.Set,
                onClick = { onLevelChange(ChallengeLevel.Set) },
            )
        }
        item {
            LevelChoice(
                "Master",
                "Every version from packs: each card, its reverse holo and every pattern.",
                count = "${ready.masterTotal} versions",
                chosen = ready.level == ChallengeLevel.Master,
                onClick = { onLevelChange(ChallengeLevel.Master) },
            )
        }
        if (ready.ownPrintTicks > 0) {
            item { OwnPrintNote(ready.ownPrintTicks) }
        }
        if (ready.switches.isNotEmpty()) {
            item {
                PokeCollectButton(
                    "Customise",
                    { customising = !customising },
                    Modifier.fillMaxWidth(),
                    ButtonSize.Medium,
                    ButtonStyle.Secondary,
                    icon = if (customising) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                )
            }
            if (customising) {
                item {
                    Text(
                        "Switch off what you don't collect. Your ticks stay; they just aren't counted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokeColors.OnSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                items(ready.switches, key = { it.key }) { option ->
                    PokeCollectCard(size = CardSize.Small) {
                        SwitchRow(option, onChange = { onSwitchChange(option.key, it) })
                    }
                }
            }
        }
        item {
            PokeCollectButton(
                if (ready.tracked) "Save" else "Start tracking",
                onConfirm,
                Modifier.fillMaxWidth().padding(top = 8.dp),
                ButtonSize.Large,
            )
        }
    }
}

/** A level as a card: one node for screen readers, the chosen one ticked and highlighted. */
@Composable
private fun LevelChoice(title: String, description: String, count: String, chosen: Boolean, onClick: () -> Unit) {
    PokeCollectCard(
        modifier = Modifier.semantics(mergeDescendants = true) { selected = chosen },
        style = if (chosen) CardStyle.Feature else CardStyle.Plain,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(description, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
                Text(count, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            }
            PokeCollectCheckbox(chosen, onCheckedChange = null)
        }
    }
}

/**
 * Moving from Set to Master: the Set level's tick recorded each card's own print, and the app
 * can't know which of them are really reverses (Kevin, 2026-12-03).
 */
@Composable
private fun OwnPrintNote(cards: Int) {
    PokeCollectCard(style = CardStyle.Caution, size = CardSize.Small) {
        Text(
            (if (cards == 1) "1 card is" else "$cards cards are") +
                " ticked as their regular print. If any of yours are reverses, change them on the set's page.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** A switch row: the whole row toggles (one node for screen readers). */
@Composable
private fun SwitchRow(option: SwitchOption, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(option.on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(option.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
            Text(option.count, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
        }
        PokeCollectSwitch(option.on, onCheckedChange = null)
    }
}
