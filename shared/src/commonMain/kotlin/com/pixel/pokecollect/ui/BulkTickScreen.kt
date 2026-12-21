package com.pixel.pokecollect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCheckbox
import com.pixel.pokecollect.designsystem.components.PokeCollectSection
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors

/**
 * Tick in bulk (Kevin, 2026-12-18 and 12-21; mockup in the private docs/research/bulk-tick/): "What do you already
 * have?", built like the level step. A box per kind of thing, a check box per piece with its count, none chosen to
 * begin with; a piece all ticked already shows done. The button stays at the bottom with the total (decision 4):
 * with up to 17 rows it would be off screen at the end of the list.
 */
@Composable
fun BulkTickScreen(
    state: BulkTickUiState,
    onToggle: (key: String) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    val ready = state as? BulkTickUiState.Ready
    Column(Modifier.fillMaxSize().background(PokeColors.Background).safeDrawingPadding()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ScreenTitle(ready?.title ?: "", onBack = onBack) }
            if (ready == null) return@LazyColumn
            item {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("What do you already have?", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Choose what you have all or nearly all of. Next, you'll untick the few you're missing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PokeColors.OnSurfaceVariant,
                    )
                }
            }
            if (ready.cards.isNotEmpty()) {
                item(key = "cards") { RowsSection("Cards", ready.cardsNote, ready.cards, onToggle) }
            }
            if (ready.versions.isNotEmpty()) {
                item(key = "versions") { RowsSection("Versions", "One kind on every card that has it.", ready.versions, onToggle) }
            }
        }
        if (ready != null) {
            PokeCollectButton(
                ready.button,
                onConfirm,
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                ButtonSize.Large,
                icon = Icons.Outlined.DoneAll,
                enabled = ready.adding > 0,
            )
        }
    }
}

/** A titled box of check box rows, with a line saying what its rows tick. */
@Composable
private fun RowsSection(title: String, note: String, rows: List<BulkRowUi>, onToggle: (String) -> Unit) {
    PokeCollectSection(title) {
        Text(note, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
        rows.forEach { row -> CheckRow(row, onToggle = { onToggle(row.key) }) }
    }
}

/** A check box row: the whole row toggles (one node for screen readers). Done, it shows ticked and can't change. */
@Composable
private fun CheckRow(row: BulkRowUi, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(row.chosen || row.done, enabled = !row.done, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                row.label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = if (row.done) LocalMutedContentColor.current else LocalContentColor.current,
            )
            Text(row.count, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
        }
        PokeCollectCheckbox(row.chosen || row.done, onCheckedChange = null, enabled = !row.done)
    }
}
